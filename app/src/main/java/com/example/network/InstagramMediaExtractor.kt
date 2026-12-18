package com.example.network

import com.example.model.ExtractedMediaBundle
import com.example.model.MediaCategory
import com.example.model.MediaItem
import com.example.model.ProfileLookupResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLDecoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

sealed class ExtractionResult {
  data class MediaSuccess(val bundle: ExtractedMediaBundle) : ExtractionResult()
  data class ProfileSuccess(val profile: ProfileLookupResult, val bundle: ExtractedMediaBundle) : ExtractionResult()
  data class Error(val message: String) : ExtractionResult()
}

class InstagramMediaExtractor {

  private class InMemoryCookieJar : CookieJar {
    private val store = ConcurrentHashMap<String, List<Cookie>>()
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
      store[url.host] = cookies
    }
    override fun loadForRequest(url: HttpUrl): List<Cookie> {
      return store[url.host] ?: emptyList()
    }
  }

  val client: OkHttpClient = OkHttpClient.Builder()
    .cookieJar(InMemoryCookieJar())
    .followRedirects(true)
    .followSslRedirects(true)
    .connectTimeout(15, TimeUnit.SECONDS)
    .readTimeout(25, TimeUnit.SECONDS)
    .build()

  private val igAppId = "936619743392459"
  private val desktopUserAgent =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
  private val mobileUserAgent =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

  suspend fun extractFromInput(rawInput: String): ExtractionResult = withContext(Dispatchers.IO) {
    when (val parsed = InstagramUrlParser.parse(rawInput)) {
      is ParsedInstagramInput.Invalid -> ExtractionResult.Error(parsed.reason)
      is ParsedInstagramInput.PostOrReel -> extractPostOrReel(parsed)
      is ParsedInstagramInput.Profile -> extractProfileBundle(parsed.username, parsed.cleanUrl)
      is ParsedInstagramInput.Story -> extractStory(parsed)
    }
  }

  suspend fun lookupProfile(usernameRaw: String): Result<ProfileLookupResult> = withContext(Dispatchers.IO) {
    val cleanUser = usernameRaw.trim().removePrefix("@")
      .substringAfter("instagram.com/", usernameRaw.trim().removePrefix("@"))
      .substringBefore('/')
      .substringBefore('?')
      .trim()

    if (cleanUser.isBlank()) {
      return@withContext Result.failure(IllegalArgumentException("Enter a valid @username"))
    }

    val profile = fetchProfileFromWebApi(cleanUser) ?: fetchProfileFromHtml(cleanUser)
    if (profile != null) {
      Result.success(profile)
    } else {
      Result.failure(IllegalStateException("Could not load @$cleanUser. Check the username or network connection."))
    }
  }

  private fun extractPostOrReel(parsed: ParsedInstagramInput.PostOrReel): ExtractionResult {
    // Strategy 1: Public Captioned Embed endpoint (fast, no login needed)
    fetchFromEmbedCaptioned(parsed)?.let { return ExtractionResult.MediaSuccess(it) }

    // Strategy 2: Public Web GraphQL query
    fetchFromWebGraphQl(parsed)?.let { return ExtractionResult.MediaSuccess(it) }

    // Strategy 3: Direct Web Page HTML + embedded JSON / OpenGraph meta tags
    fetchFromWebHtml(parsed)?.let { return ExtractionResult.MediaSuccess(it) }

    return ExtractionResult.Error(
      "Could not fetch this ${if (parsed.isReel) "Reel" else "Post"}. Make sure the account is public and the link is active."
    )
  }

  private fun extractProfileBundle(username: String, cleanUrl: String): ExtractionResult {
    val profile = fetchProfileFromWebApi(username) ?: fetchProfileFromHtml(username)
    if (profile == null) {
      return ExtractionResult.Error("Could not find public profile @$username. Check spelling or connection.")
    }
    val hdUrl = profile.hdAvatarUrl
    val bundle = ExtractedMediaBundle(
      sourceUrl = cleanUrl,
      identifier = username,
      category = MediaCategory.PROFILE_PHOTO,
      username = profile.username,
      fullName = profile.fullName,
      avatarUrl = hdUrl,
      caption = profile.biography,
      items = listOf(
        MediaItem(
          id = "dp_${profile.username}",
          mediaUrl = hdUrl,
          thumbnailUrl = hdUrl,
          isVideo = false,
          width = 1080,
          height = 1080,
          qualityLabel = "HD Profile Photo",
        )
      ),
      note = if (profile.isPrivate) "Account is private — HD Profile Photo is available to save." else null,
    )
    return ExtractionResult.ProfileSuccess(profile, bundle)
  }

  private fun extractStory(parsed: ParsedInstagramInput.Story): ExtractionResult {
    val username = parsed.username
    val profile = fetchProfileFromWebApi(username) ?: fetchProfileFromHtml(username)

    // Attempt public story feed via user ID if available
    val userId = fetchUserIdFromProfileApi(username)
    if (userId != null) {
      val storyItems = fetchPublicStoriesForUserId(userId, parsed.storyId)
      if (storyItems.isNotEmpty()) {
        return ExtractionResult.MediaSuccess(
          ExtractedMediaBundle(
            sourceUrl = parsed.cleanUrl,
            identifier = parsed.storyId ?: username,
            category = MediaCategory.STORY,
            username = profile?.username ?: username,
            fullName = profile?.fullName.orEmpty(),
            avatarUrl = profile?.hdAvatarUrl.orEmpty(),
            caption = "Story from @$username",
            items = storyItems,
          )
        )
      }
    }

    // Attempt direct story HTML meta extraction
    fetchStoryMetaFallback(parsed)?.let { return ExtractionResult.MediaSuccess(it) }

    // Graceful fallback: If Instagram restricts anonymous story API, still offer HD Profile Photo if found
    if (profile != null && profile.hdAvatarUrl.isNotBlank()) {
      return ExtractionResult.MediaSuccess(
        ExtractedMediaBundle(
          sourceUrl = parsed.cleanUrl,
          identifier = parsed.storyId ?: username,
          category = MediaCategory.PROFILE_PHOTO,
          username = profile.username,
          fullName = profile.fullName,
          avatarUrl = profile.hdAvatarUrl,
          caption = profile.biography,
          items = listOf(
            MediaItem(
              id = "dp_${profile.username}",
              mediaUrl = profile.hdAvatarUrl,
              thumbnailUrl = profile.hdAvatarUrl,
              isVideo = false,
              qualityLabel = "HD Profile Photo",
            )
          ),
          note = "Instagram restricted anonymous access to this story (expired or session-protected). @$username's HD Profile Photo is ready below.",
        )
      )
    }

    return ExtractionResult.Error(
      "Could not fetch this Story without login — it may have expired (24h limit) or belong to a private account."
    )
  }

  private fun fetchFromEmbedCaptioned(parsed: ParsedInstagramInput.PostOrReel): ExtractedMediaBundle? {
    val embedUrl = "https://www.instagram.com/p/${parsed.shortcode}/embed/captioned/"
    val html = executeGet(embedUrl, desktopUserAgent) ?: return null

    // Look for "shortcode_media":{...} or "gql_data":{...}
    val jsonStr = extractBalancedJsonAfter(html, "\"shortcode_media\":")
      ?: extractBalancedJsonAfter(html, "\"xdt_shortcode_media\":")

    if (jsonStr != null) {
      runCatching {
        val mediaJson = JSONObject(jsonStr)
        val bundle = parseShortcodeMediaJson(mediaJson, parsed)
        if (bundle != null && bundle.items.isNotEmpty()) return bundle
      }
    }

    // Fallback: parse EmbeddedMediaImage / video src directly from embed HTML
    val videoUrl = extractRegexGroup(html, """"video_url"\s*:\s*"([^"]+)"""")?.let(::unescapeJsonUrl)
    val imageUrl = extractRegexGroup(html, """"display_url"\s*:\s*"([^"]+)"""")?.let(::unescapeJsonUrl)
      ?: extractRegexGroup(html, """class="EmbeddedMediaImage"[^>]*src="([^"]+)"""")?.let(::unescapeHtmlUrl)

    val username = extractRegexGroup(html, """class="UsernameText"[^>]*>([^<]+)<""")?.trim()
      ?: extractRegexGroup(html, """"username"\s*:\s*"([^"]+)"""")
      ?: "instagram"

    val caption = extractRegexGroup(html, """class="Caption"[^>]*>(.*?)</div>""", setOf(RegexOption.DOT_MATCHES_ALL))
      ?.replace(Regex("<[^>]+>"), " ")
      ?.replace(Regex("\\s+"), " ")
      ?.trim()
      .orEmpty()

    val mediaItems = buildList {
      if (!videoUrl.isNullOrBlank()) {
        add(
          MediaItem(
            id = "${parsed.shortcode}_0",
            mediaUrl = videoUrl,
            thumbnailUrl = imageUrl ?: videoUrl,
            isVideo = true,
            qualityLabel = "1080p HD Video",
          )
        )
      } else if (!imageUrl.isNullOrBlank()) {
        add(
          MediaItem(
            id = "${parsed.shortcode}_0",
            mediaUrl = imageUrl,
            thumbnailUrl = imageUrl,
            isVideo = false,
            qualityLabel = "Original HD",
          )
        )
      }
    }

    if (mediaItems.isEmpty()) return null

    return ExtractedMediaBundle(
      sourceUrl = parsed.cleanUrl,
      identifier = parsed.shortcode,
      category = if (videoUrl != null && parsed.isReel) MediaCategory.REEL else MediaCategory.POST,
      username = username,
      caption = caption,
      items = mediaItems,
    )
  }

  private fun fetchFromWebGraphQl(parsed: ParsedInstagramInput.PostOrReel): ExtractedMediaBundle? {
    val queryHash = "b3055c01b4b222b8a47dc12b090e4e64"
    val variables = """{"shortcode":"${parsed.shortcode}"}"""
    val encodedVars = java.net.URLEncoder.encode(variables, "UTF-8")
    val url = "https://www.instagram.com/graphql/query/?query_hash=$queryHash&variables=$encodedVars"

    val body = executeGet(
      url = url,
      userAgent = desktopUserAgent,
      extraHeaders = mapOf(
        "X-IG-App-ID" to igAppId,
        "X-Requested-With" to "XMLHttpRequest",
        "Referer" to parsed.cleanUrl,
      ),
    ) ?: return null

    return runCatching {
      val root = JSONObject(body)
      val data = root.optJSONObject("data") ?: return@runCatching null
      val media = data.optJSONObject("shortcode_media")
        ?: data.optJSONObject("xdt_shortcode_media")
        ?: return@runCatching null
      parseShortcodeMediaJson(media, parsed)
    }.getOrNull()
  }

  private fun fetchFromWebHtml(parsed: ParsedInstagramInput.PostOrReel): ExtractedMediaBundle? {
    val html = executeGet(
      url = parsed.cleanUrl,
      userAgent = mobileUserAgent,
      extraHeaders = mapOf("Accept-Language" to "en-US,en;q=0.9"),
    ) ?: return null

    // Try JSON blocks inside HTML
    val jsonStr = extractBalancedJsonAfter(html, "\"xdt_shortcode_media\":")
      ?: extractBalancedJsonAfter(html, "\"shortcode_media\":")
    if (jsonStr != null) {
      runCatching {
        val mediaJson = JSONObject(jsonStr)
        val bundle = parseShortcodeMediaJson(mediaJson, parsed)
        if (bundle != null && bundle.items.isNotEmpty()) return bundle
      }
    }

    // Try OpenGraph / Twitter meta tags
    val ogVideo = extractMetaContent(html, "og:video:secure_url")
      ?: extractMetaContent(html, "og:video")
    val ogImage = extractMetaContent(html, "og:image")
      ?: extractMetaContent(html, "twitter:image")
    val ogTitle = extractMetaContent(html, "og:title").orEmpty()
    val ogDesc = extractMetaContent(html, "og:description").orEmpty()

    val username = extractRegexGroup(ogTitle, """@([A-Za-z0-9._]+)""")
      ?: extractRegexGroup(ogDesc, """-\s*([A-Za-z0-9._]+)\s+on\s+Instagram""")
      ?: "instagram"

    val items = buildList {
      if (!ogVideo.isNullOrBlank()) {
        add(
          MediaItem(
            id = "${parsed.shortcode}_og_vid",
            mediaUrl = unescapeHtmlUrl(ogVideo),
            thumbnailUrl = ogImage?.let(::unescapeHtmlUrl) ?: unescapeHtmlUrl(ogVideo),
            isVideo = true,
            qualityLabel = "HD Video",
          )
        )
      } else if (!ogImage.isNullOrBlank()) {
        add(
          MediaItem(
            id = "${parsed.shortcode}_og_img",
            mediaUrl = unescapeHtmlUrl(ogImage),
            thumbnailUrl = unescapeHtmlUrl(ogImage),
            isVideo = false,
            qualityLabel = "HD Photo",
          )
        )
      }
    }

    if (items.isEmpty()) return null

    return ExtractedMediaBundle(
      sourceUrl = parsed.cleanUrl,
      identifier = parsed.shortcode,
      category = if (parsed.isReel || ogVideo != null) MediaCategory.REEL else MediaCategory.POST,
      username = username,
      caption = unescapeHtmlUrl(ogDesc),
      items = items,
    )
  }

  private fun parseShortcodeMediaJson(
    media: JSONObject,
    parsed: ParsedInstagramInput.PostOrReel,
  ): ExtractedMediaBundle? {
    val owner = media.optJSONObject("owner") ?: media.optJSONObject("user")
    val username = owner?.optString("username").orEmpty().ifBlank { "instagram" }
    val fullName = owner?.optString("full_name").orEmpty()
    val avatarUrl = owner?.optString("profile_pic_url").orEmpty()

    val caption = media.optJSONObject("edge_media_to_caption")
      ?.optJSONArray("edges")
      ?.optJSONObject(0)
      ?.optJSONObject("node")
      ?.optString("text")
      .orEmpty()
      .ifBlank { media.optJSONObject("caption")?.optString("text").orEmpty() }

    val items = mutableListOf<MediaItem>()

    // Check Carousel (edge_sidecar_to_children or carousel_media)
    val sidecarEdges = media.optJSONObject("edge_sidecar_to_children")?.optJSONArray("edges")
    val carouselMedia = media.optJSONArray("carousel_media")

    if (sidecarEdges != null && sidecarEdges.length() > 0) {
      for (i in 0 until sidecarEdges.length()) {
        val node = sidecarEdges.optJSONObject(i)?.optJSONObject("node") ?: continue
        extractSingleNodeItem(node, "${parsed.shortcode}_$i")?.let { items.add(it) }
      }
    } else if (carouselMedia != null && carouselMedia.length() > 0) {
      for (i in 0 until carouselMedia.length()) {
        val node = carouselMedia.optJSONObject(i) ?: continue
        extractSingleNodeItem(node, "${parsed.shortcode}_$i")?.let { items.add(it) }
      }
    } else {
      extractSingleNodeItem(media, "${parsed.shortcode}_0")?.let { items.add(it) }
    }

    if (items.isEmpty()) return null

    val category = when {
      items.size > 1 -> MediaCategory.CAROUSEL
      parsed.isReel || items.first().isVideo -> MediaCategory.REEL
      else -> MediaCategory.POST
    }

    return ExtractedMediaBundle(
      sourceUrl = parsed.cleanUrl,
      identifier = parsed.shortcode,
      category = category,
      username = username,
      fullName = fullName,
      avatarUrl = avatarUrl,
      caption = caption,
      items = items,
    )
  }

  private fun extractSingleNodeItem(node: JSONObject, id: String): MediaItem? {
    val isVideo = node.optBoolean("is_video", false) ||
      node.has("video_url") && node.optString("video_url").isNotBlank() ||
      (node.optJSONArray("video_versions")?.length() ?: 0) > 0

    // Best video URL (prefer highest resolution in video_versions, else video_url)
    var bestVideoUrl: String? = null
    var bestWidth = 0
    var bestHeight = 0

    val videoVersions = node.optJSONArray("video_versions")
    if (videoVersions != null && videoVersions.length() > 0) {
      var maxArea = -1
      for (i in 0 until videoVersions.length()) {
        val v = videoVersions.optJSONObject(i) ?: continue
        val w = v.optInt("width", 0)
        val h = v.optInt("height", 0)
        val url = v.optString("url")
        if (url.isNotBlank() && w * h >= maxArea) {
          maxArea = w * h
          bestVideoUrl = url
          bestWidth = w
          bestHeight = h
        }
      }
    }
    if (bestVideoUrl.isNullOrBlank()) {
      bestVideoUrl = node.optString("video_url").takeIf { it.isNotBlank() }
    }

    // Best image URL (prefer highest res in image_versions2.candidates or display_resources or display_url)
    var bestImageUrl: String? = null
    var imgWidth = node.optJSONObject("dimensions")?.optInt("width", 0) ?: 0
    var imgHeight = node.optJSONObject("dimensions")?.optInt("height", 0) ?: 0

    val candidates = node.optJSONObject("image_versions2")?.optJSONArray("candidates")
    if (candidates != null && candidates.length() > 0) {
      var maxArea = -1
      for (i in 0 until candidates.length()) {
        val c = candidates.optJSONObject(i) ?: continue
        val w = c.optInt("width", 0)
        val h = c.optInt("height", 0)
        val url = c.optString("url")
        if (url.isNotBlank() && w * h >= maxArea) {
          maxArea = w * h
          bestImageUrl = url
          if (!isVideo) {
            imgWidth = w
            imgHeight = h
          }
        }
      }
    }

    val displayResources = node.optJSONArray("display_resources")
    if (bestImageUrl.isNullOrBlank() && displayResources != null && displayResources.length() > 0) {
      val last = displayResources.optJSONObject(displayResources.length() - 1)
      bestImageUrl = last?.optString("src")?.takeIf { it.isNotBlank() }
      if (!isVideo && last != null) {
        imgWidth = last.optInt("config_width", imgWidth)
        imgHeight = last.optInt("config_height", imgHeight)
      }
    }

    if (bestImageUrl.isNullOrBlank()) {
      bestImageUrl = node.optString("display_url").takeIf { it.isNotBlank() }
        ?: node.optString("thumbnail_src").takeIf { it.isNotBlank() }
    }

    return if (isVideo && !bestVideoUrl.isNullOrBlank()) {
      val finalW = if (bestWidth > 0) bestWidth else imgWidth
      val finalH = if (bestHeight > 0) bestHeight else imgHeight
      MediaItem(
        id = id,
        mediaUrl = unescapeJsonUrl(bestVideoUrl),
        thumbnailUrl = bestImageUrl?.let(::unescapeJsonUrl) ?: unescapeJsonUrl(bestVideoUrl),
        isVideo = true,
        width = finalW,
        height = finalH,
        qualityLabel = if (finalW >= 1080 || finalH >= 1920) "1080p Full HD" else "HD Video",
      )
    } else if (!bestImageUrl.isNullOrBlank()) {
      MediaItem(
        id = id,
        mediaUrl = unescapeJsonUrl(bestImageUrl),
        thumbnailUrl = unescapeJsonUrl(bestImageUrl),
        isVideo = false,
        width = imgWidth,
        height = imgHeight,
        qualityLabel = if (imgWidth >= 1080) "${imgWidth}px HD" else "Original HD",
      )
    } else {
      null
    }
  }

  private fun fetchProfileFromWebApi(username: String): ProfileLookupResult? {
    val url = "https://www.instagram.com/api/v1/users/web_profile_info/?username=$username"
    val jsonText = executeGet(
      url = url,
      userAgent = desktopUserAgent,
      extraHeaders = mapOf(
        "X-IG-App-ID" to igAppId,
        "X-Requested-With" to "XMLHttpRequest",
        "Referer" to "https://www.instagram.com/$username/",
      ),
    ) ?: return null

    return runCatching {
      val root = JSONObject(jsonText)
      val user = root.optJSONObject("data")?.optJSONObject("user") ?: return@runCatching null
      val hdPic = user.optString("profile_pic_url_hd")
        .ifBlank { user.optString("profile_pic_url") }
      if (hdPic.isBlank()) return@runCatching null

      val recentBundles = mutableListOf<ExtractedMediaBundle>()
      val timelineEdges = user.optJSONObject("edge_owner_to_timeline_media")?.optJSONArray("edges")
      if (timelineEdges != null) {
        for (i in 0 until minOf(timelineEdges.length(), 12)) {
          val node = timelineEdges.optJSONObject(i)?.optJSONObject("node") ?: continue
          val shortcode = node.optString("shortcode")
          if (shortcode.isBlank()) continue
          val isVideo = node.optBoolean("is_video", false)
          val item = extractSingleNodeItem(node, "${shortcode}_0") ?: continue
          val caption = node.optJSONObject("edge_media_to_caption")
            ?.optJSONArray("edges")?.optJSONObject(0)?.optJSONObject("node")?.optString("text").orEmpty()
          recentBundles.add(
            ExtractedMediaBundle(
              sourceUrl = "https://www.instagram.com/${if (isVideo) "reel" else "p"}/$shortcode/",
              identifier = shortcode,
              category = if (isVideo) MediaCategory.REEL else MediaCategory.POST,
              username = user.optString("username", username),
              fullName = user.optString("full_name"),
              avatarUrl = unescapeJsonUrl(hdPic),
              caption = caption,
              items = listOf(item),
            )
          )
        }
      }

      ProfileLookupResult(
        username = user.optString("username", username),
        fullName = user.optString("full_name"),
        biography = user.optString("biography"),
        hdAvatarUrl = unescapeJsonUrl(hdPic),
        followersCount = user.optJSONObject("edge_followed_by")?.optLong("count", 0L) ?: 0L,
        followingCount = user.optJSONObject("edge_follow")?.optLong("count", 0L) ?: 0L,
        postsCount = user.optJSONObject("edge_owner_to_timeline_media")?.optLong("count", 0L) ?: 0L,
        isVerified = user.optBoolean("is_verified", false),
        isPrivate = user.optBoolean("is_private", false),
        recentMedia = recentBundles,
      )
    }.getOrNull()
  }

  private fun fetchProfileFromHtml(username: String): ProfileLookupResult? {
    val html = executeGet("https://www.instagram.com/$username/", desktopUserAgent) ?: return null
    val hdUrl = extractRegexGroup(html, """"profile_pic_url_hd"\s*:\s*"([^"]+)"""")?.let(::unescapeJsonUrl)
      ?: extractMetaContent(html, "og:image")?.let(::unescapeHtmlUrl)
      ?: return null

    val fullName = extractRegexGroup(html, """"full_name"\s*:\s*"([^"]*)"""")
      ?: extractMetaContent(html, "og:title")?.substringBefore("(")?.trim()
      ?: username

    val bio = extractRegexGroup(html, """"biography"\s*:\s*"([^"]*)"""")?.let(::unescapeJsonUrl).orEmpty()

    return ProfileLookupResult(
      username = username,
      fullName = fullName,
      biography = bio,
      hdAvatarUrl = hdUrl,
      followersCount = 0L,
      followingCount = 0L,
      postsCount = 0L,
      isVerified = html.contains("\"is_verified\":true"),
      isPrivate = html.contains("\"is_private\":true"),
      recentMedia = emptyList(),
    )
  }

  private fun fetchUserIdFromProfileApi(username: String): String? {
    val url = "https://www.instagram.com/api/v1/users/web_profile_info/?username=$username"
    val jsonText = executeGet(
      url = url,
      userAgent = desktopUserAgent,
      extraHeaders = mapOf("X-IG-App-ID" to igAppId),
    ) ?: return null
    return runCatching {
      JSONObject(jsonText).optJSONObject("data")?.optJSONObject("user")?.optString("id")?.takeIf { it.isNotBlank() }
    }.getOrNull()
  }

  private fun fetchPublicStoriesForUserId(userId: String, targetStoryId: String?): List<MediaItem> {
    val url = "https://www.instagram.com/api/v1/feed/reels_media/?reel_ids=$userId"
    val jsonText = executeGet(
      url = url,
      userAgent = desktopUserAgent,
      extraHeaders = mapOf(
        "X-IG-App-ID" to igAppId,
        "X-Requested-With" to "XMLHttpRequest",
      ),
    ) ?: return emptyList()

    return runCatching {
      val root = JSONObject(jsonText)
      val reels = root.optJSONObject("reels")?.optJSONObject(userId)
        ?: root.optJSONArray("reels_media")?.optJSONObject(0)
        ?: return@runCatching emptyList()
      val itemsArr = reels.optJSONArray("items") ?: JSONArray()
      val result = mutableListOf<MediaItem>()
      for (i in 0 until itemsArr.length()) {
        val node = itemsArr.optJSONObject(i) ?: continue
        val pk = node.optString("pk").ifBlank { node.optString("id").substringBefore('_') }
        if (targetStoryId != null && pk != targetStoryId) continue
        extractSingleNodeItem(node, "story_${pk.ifBlank { i.toString() }}")?.let { result.add(it) }
      }
      // If targetStoryId didn't match a specific item, return all available active items
      if (result.isEmpty() && targetStoryId != null) {
        for (i in 0 until itemsArr.length()) {
          val node = itemsArr.optJSONObject(i) ?: continue
          extractSingleNodeItem(node, "story_$i")?.let { result.add(it) }
        }
      }
      result
    }.getOrElse { emptyList() }
  }

  private fun fetchStoryMetaFallback(parsed: ParsedInstagramInput.Story): ExtractedMediaBundle? {
    val html = executeGet(parsed.cleanUrl, mobileUserAgent) ?: return null
    val ogVideo = extractMetaContent(html, "og:video:secure_url") ?: extractMetaContent(html, "og:video")
    val ogImage = extractMetaContent(html, "og:image")
    if (ogVideo.isNullOrBlank() && ogImage.isNullOrBlank()) return null

    // Ignore generic Instagram login-wall logo placeholder
    val imageClean = ogImage?.let(::unescapeHtmlUrl)
    if (ogVideo.isNullOrBlank() && imageClean?.contains("static.cdninstagram.com") == true) {
      return null
    }

    val item = if (!ogVideo.isNullOrBlank()) {
      MediaItem(
        id = "story_${parsed.storyId ?: parsed.username}",
        mediaUrl = unescapeHtmlUrl(ogVideo),
        thumbnailUrl = imageClean ?: unescapeHtmlUrl(ogVideo),
        isVideo = true,
        qualityLabel = "HD Story Video",
      )
    } else {
      MediaItem(
        id = "story_${parsed.storyId ?: parsed.username}",
        mediaUrl = imageClean!!,
        thumbnailUrl = imageClean,
        isVideo = false,
        qualityLabel = "HD Story Photo",
      )
    }

    return ExtractedMediaBundle(
      sourceUrl = parsed.cleanUrl,
      identifier = parsed.storyId ?: parsed.username,
      category = MediaCategory.STORY,
      username = parsed.username,
      items = listOf(item),
    )
  }

  private fun executeGet(
    url: String,
    userAgent: String,
    extraHeaders: Map<String, String> = emptyMap(),
  ): String? {
    val builder = Request.Builder()
      .url(url)
      .header("User-Agent", userAgent)
      .header("Accept", "text/html,application/xhtml+xml,application/xml,application/json;q=0.9,*/*;q=0.8")
      .header("Accept-Language", "en-US,en;q=0.9")

    extraHeaders.forEach { (k, v) -> builder.header(k, v) }

    return runCatching {
      client.newCall(builder.build()).execute().use { response ->
        if (!response.isSuccessful) return@use null
        response.body?.string()
      }
    }.getOrNull()
  }

  private fun extractMetaContent(html: String, propertyName: String): String? {
    val p1 = Regex("""<meta[^>]+(?:property|name)=["']${Regex.escape(propertyName)}["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    val p2 = Regex("""<meta[^>]+content=["']([^"']+)["'][^>]+(?:property|name)=["']${Regex.escape(propertyName)}["']""", RegexOption.IGNORE_CASE)
    return p1.find(html)?.groupValues?.getOrNull(1) ?: p2.find(html)?.groupValues?.getOrNull(1)
  }

  private fun extractRegexGroup(input: String, pattern: String, options: Set<RegexOption> = emptySet()): String? {
    return Regex(pattern, options).find(input)?.groupValues?.getOrNull(1)
  }

  private fun extractBalancedJsonAfter(source: String, marker: String): String? {
    val idx = source.indexOf(marker)
    if (idx < 0) return null
    val start = source.indexOf('{', idx + marker.length)
    if (start < 0) return null

    var depth = 0
    var inString = false
    var escaped = false
    for (i in start until source.length) {
      val ch = source[i]
      if (escaped) {
        escaped = false
        continue
      }
      if (ch == '\\' && inString) {
        escaped = true
        continue
      }
      if (ch == '"') {
        inString = !inString
        continue
      }
      if (!inString) {
        if (ch == '{') depth++
        else if (ch == '}') {
          depth--
          if (depth == 0) {
            return source.substring(start, i + 1)
          }
        }
      }
    }
    return null
  }

  private fun unescapeJsonUrl(raw: String): String {
    return raw
      .replace("\\u0026", "&")
      .replace("\\/", "/")
      .replace("\\\"", "\"")
      .replace("\\n", "\n")
  }

  private fun unescapeHtmlUrl(raw: String): String {
    return runCatching {
      URLDecoder.decode(
        raw.replace("&amp;", "&").replace("&#x27;", "'").replace("&quot;", "\""),
        "UTF-8"
      )
    }.getOrElse {
      raw.replace("&amp;", "&")
    }
  }
}
