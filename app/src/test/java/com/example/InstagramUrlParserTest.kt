package com.example

import com.example.network.InstagramUrlParser
import com.example.network.ParsedInstagramInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InstagramUrlParserTest {

  @Test
  fun parsesReelUrlWithQueryParams() {
    val input = "Watch this reel! https://www.instagram.com/reel/C8xYz12AbCd/?igsh=MW9zabc123=="
    val parsed = InstagramUrlParser.parse(input)
    assertTrue(parsed is ParsedInstagramInput.PostOrReel)
    val reel = parsed as ParsedInstagramInput.PostOrReel
    assertTrue(reel.isReel)
    assertEquals("C8xYz12AbCd", reel.shortcode)
    assertEquals("https://www.instagram.com/reel/C8xYz12AbCd/", reel.cleanUrl)
  }

  @Test
  fun parsesPostUrlWithUsernamePrefix() {
    val input = "https://instagram.com/natgeo/p/ABC123xyz_/?utm_source=ig_web_copy_link"
    val parsed = InstagramUrlParser.parse(input)
    assertTrue(parsed is ParsedInstagramInput.PostOrReel)
    val post = parsed as ParsedInstagramInput.PostOrReel
    assertEquals(false, post.isReel)
    assertEquals("ABC123xyz_", post.shortcode)
  }

  @Test
  fun parsesStoryUrl() {
    val input = "https://www.instagram.com/stories/cristiano/3412345678901234567/"
    val parsed = InstagramUrlParser.parse(input)
    assertTrue(parsed is ParsedInstagramInput.Story)
    val story = parsed as ParsedInstagramInput.Story
    assertEquals("cristiano", story.username)
    assertEquals("3412345678901234567", story.storyId)
  }

  @Test
  fun parsesProfileUrlAndAtUsername() {
    val byUrl = InstagramUrlParser.parse("https://www.instagram.com/nasa/")
    assertTrue(byUrl is ParsedInstagramInput.Profile)
    assertEquals("nasa", (byUrl as ParsedInstagramInput.Profile).username)

    val byHandle = InstagramUrlParser.parse("@nasa")
    assertTrue(byHandle is ParsedInstagramInput.Profile)
    assertEquals("nasa", (byHandle as ParsedInstagramInput.Profile).username)
  }

  @Test
  fun rejectsEmptyInput() {
    val parsed = InstagramUrlParser.parse("   ")
    assertTrue(parsed is ParsedInstagramInput.Invalid)
  }
}
