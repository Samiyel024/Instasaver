package com.example.network

sealed class ParsedInstagramInput {
  data class PostOrReel(
    val cleanUrl: String,
    val shortcode: String,
    val isReel: Boolean,
  ) : ParsedInstagramInput()

  data class Story(
    val cleanUrl: String,
    val username: String,
    val storyId: String?,
  ) : ParsedInstagramInput()

  data class Profile(
    val cleanUrl: String,
    val username: String,
  ) : ParsedInstagramInput()

  data class Invalid(val reason: String) : ParsedInstagramInput()
}

object InstagramUrlParser {

  private val urlRegex =
    Regex("""https?://(?:www\.|m\.)?(?:instagram\.com|instagr\.am|ddinstagram\.com|kkinstagram\.com)/[^\s]+""", RegexOption.IGNORE_CASE)

  private val postReelRegex =
    Regex("""^/(?:[^/]+/)?(p|reel|reels|tv)/([A-Za-z0-9_-]+)""", RegexOption.IGNORE_CASE)

  private val storyRegex =
    Regex("""^/stories/([A-Za-z0-9._]+)(?:/([0-9]+))?""", RegexOption.IGNORE_CASE)

  private val profileRegex =
    Regex("""^/([A-Za-z0-9._]+)/?$""")

  private val reservedPaths =
    setOf("p", "reel", "reels", "tv", "stories", "explore", "accounts", "direct", "about", "legal", "developer", "api")

  fun containsInstagramUrl(text: String?): Boolean {
    if (text.isNullOrBlank()) return false
    return urlRegex.containsMatchIn(text)
  }

  fun extractFirstUrl(text: String?): String? {
    if (text.isNullOrBlank()) return null
    return urlRegex.find(text)?.value?.trimEnd('.', ',', ')', ']', '"', '\'')
  }

  fun parse(rawInput: String): ParsedInstagramInput {
    val trimmed = rawInput.trim()
    if (trimmed.isEmpty()) {
      return ParsedInstagramInput.Invalid("Paste an Instagram link or @username to begin.")
    }

    // Direct @username or plain username input
    if (!trimmed.contains("http", ignoreCase = true) && !trimmed.contains("instagram.", ignoreCase = true) && !trimmed.contains("/")) {
      val cleanUsername = trimmed.removePrefix("@").trim()
      if (cleanUsername.matches(Regex("^[A-Za-z0-9._]{1,30}$")) && !reservedPaths.contains(cleanUsername.lowercase())) {
        return ParsedInstagramInput.Profile(
          cleanUrl = "https://www.instagram.com/$cleanUsername/",
          username = cleanUsername,
        )
      }
      return ParsedInstagramInput.Invalid("Enter a valid Instagram URL or @username.")
    }

    val matchedUrl = extractFirstUrl(trimmed)
      ?: if (trimmed.startsWith("instagram.com", ignoreCase = true) || trimmed.startsWith("www.instagram.com", ignoreCase = true)) {
        "https://$trimmed"
      } else {
        return ParsedInstagramInput.Invalid("No valid Instagram URL found in input.")
      }

    // Extract path without query params or fragments
    val normalized = matchedUrl
      .replace("ddinstagram.com", "www.instagram.com", ignoreCase = true)
      .replace("kkinstagram.com", "www.instagram.com", ignoreCase = true)
      .replace("instagr.am", "www.instagram.com", ignoreCase = true)

    val pathStart = normalized.indexOf('/', normalized.indexOf("://") + 3)
    val rawPath = if (pathStart >= 0) normalized.substring(pathStart) else "/"
    val cleanPath = rawPath.substringBefore('?').substringBefore('#')

    postReelRegex.find(cleanPath)?.let { match ->
      val segment = match.groupValues[1].lowercase()
      val shortcode = match.groupValues[2]
      val isReel = segment == "reel" || segment == "reels"
      val canonicalType = if (isReel) "reel" else "p"
      return ParsedInstagramInput.PostOrReel(
        cleanUrl = "https://www.instagram.com/$canonicalType/$shortcode/",
        shortcode = shortcode,
        isReel = isReel,
      )
    }

    storyRegex.find(cleanPath)?.let { match ->
      val username = match.groupValues[1]
      val storyId = match.groupValues.getOrNull(2)?.takeIf { it.isNotBlank() }
      if (username.equals("highlights", ignoreCase = true)) {
        return ParsedInstagramInput.Story(
          cleanUrl = "https://www.instagram.com$cleanPath",
          username = username,
          storyId = storyId,
        )
      }
      return ParsedInstagramInput.Story(
        cleanUrl = "https://www.instagram.com/stories/$username/${storyId ?: ""}",
        username = username,
        storyId = storyId,
      )
    }

    profileRegex.find(cleanPath)?.let { match ->
      val username = match.groupValues[1]
      if (!reservedPaths.contains(username.lowercase())) {
        return ParsedInstagramInput.Profile(
          cleanUrl = "https://www.instagram.com/$username/",
          username = username,
        )
      }
    }

    return ParsedInstagramInput.Invalid("Unsupported Instagram link format. Try a Reel, Post, Story, or Profile link.")
  }
}
