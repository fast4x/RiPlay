package it.fast4x.androidyoutubeplayer.core

import it.fast4x.androidyoutubeplayer.core.player.YouTubePlayerVideoQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class YouTubePlayerVideoQualityTest {

  @Test
  fun presetIsJsNullWhenAuto() {
    assertEquals("null", YouTubePlayerVideoQuality.localStoragePresetJs(null))
  }

  @Test
  fun presetMatchesYouTubeStorageFormat() {
    // Formato verificato nel player embed: {data: "<{quality,previousQuality}>", expiration, creation}
    // con altezze in pixel (Hd: hd720 = 720).
    val preset = YouTubePlayerVideoQuality.localStoragePresetJs(height = 720, nowMillis = 1000L)

    assertEquals(
      "{\"data\":\"{\\\"quality\\\":720,\\\"previousQuality\\\":720}\"," +
        "\"expiration\":31104001000,\"creation\":1000}",
      preset
    )
  }

  @Test
  fun everyModeExposesTheYouTubeQualityHeight() {
    assertEquals(144, YouTubePlayerVideoQuality.Mode.P144.height)
    assertEquals(240, YouTubePlayerVideoQuality.Mode.P240.height)
    assertEquals(360, YouTubePlayerVideoQuality.Mode.P360.height)
    assertEquals(480, YouTubePlayerVideoQuality.Mode.P480.height)
    assertEquals(720, YouTubePlayerVideoQuality.Mode.P720.height)
    assertEquals(1080, YouTubePlayerVideoQuality.Mode.P1080.height)
    assertEquals(1440, YouTubePlayerVideoQuality.Mode.P1440.height)
    assertEquals(2160, YouTubePlayerVideoQuality.Mode.P2160.height)
    assertNull(YouTubePlayerVideoQuality.Mode.AUTO.height)
  }
}
