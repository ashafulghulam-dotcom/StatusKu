package com.example

import com.example.data.media.MediaStoreHelper
import com.example.data.model.MediaType
import com.example.data.model.SocialPlatform
import com.example.data.network.SocialMediaExtractor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class SocialMediaExtractorTest {

    private val extractor by lazy {
        val context = RuntimeEnvironment.getApplication()
        SocialMediaExtractor(MediaStoreHelper(context))
    }

    @Test
    fun parseFacebookHtml_extractsHdAndSdVideos() {
        val html = """
            <html>
              <head>
                <meta property="og:title" content="Video Lucu Kucing" />
                <meta property="og:image" content="https://scontent.xx.fbcdn.net/v/t15/thumb.jpg?a=1&amp;b=2" />
              </head>
              <body>
                <script>
                  var data = {
                    "browser_native_hd_url":"https:\/\/video.xx.fbcdn.net\/v\/t42\/hd_video.mp4?oh=abc\u0026oe=123",
                    "browser_native_sd_url":"https:\/\/video.xx.fbcdn.net\/v\/t42\/sd_video.mp4?oh=def\u0026oe=456"
                  };
                </script>
              </body>
            </html>
        """.trimIndent()

        val result = extractor.parseFacebookHtml(
            html = html,
            originalUrl = "https://www.facebook.com/watch/?v=123456",
            finalUrl = "https://www.facebook.com/watch/?v=123456"
        )

        assertTrue(result is SocialMediaExtractor.ExtractResult.Success)
        val success = result as SocialMediaExtractor.ExtractResult.Success
        assertEquals(MediaType.VIDEO, success.media.mediaType)
        assertEquals("HD", success.media.qualityLabel)
        assertEquals("https://video.xx.fbcdn.net/v/t42/hd_video.mp4?oh=abc&oe=123", success.media.mediaUrl)
        assertEquals(1, success.alternatives.size)
        assertEquals("SD", success.alternatives.first().qualityLabel)
        assertEquals("https://video.xx.fbcdn.net/v/t42/sd_video.mp4?oh=def&oe=456", success.alternatives.first().mediaUrl)
    }

    @Test
    fun parseTikWmJson_extractsNoWatermarkVideo() {
        val json = """
            {
              "code": 0,
              "data": {
                "title": "Kopi Pagi",
                "hdplay": "https://cdn.tikwm.com/video/hd.mp4",
                "play": "https://cdn.tikwm.com/video/sd.mp4",
                "hd_size": 4500000,
                "size": 2100000,
                "cover": "https://cdn.tikwm.com/video/cover.jpg"
              }
            }
        """.trimIndent()

        val result = extractor.parseTikWmJson(json, "https://vm.tiktok.com/ZM1234/")
        assertTrue(result is SocialMediaExtractor.ExtractResult.Success)
        val success = result as SocialMediaExtractor.ExtractResult.Success
        assertEquals(SocialPlatform.TIKTOK, success.media.platform)
        assertEquals(MediaType.VIDEO, success.media.mediaType)
        assertEquals("HD Tanpa Watermark", success.media.qualityLabel)
        assertEquals(1, success.alternatives.size)
    }

    @Test
    fun parseFxTwitterJson_extractsCarouselPhotos() {
        val json = """
            {
              "tweet": {
                "text": "Foto liburan",
                "media": {
                  "photos": [
                    { "url": "https://pbs.twimg.com/media/one.jpg" },
                    { "url": "https://pbs.twimg.com/media/two.jpg" }
                  ]
                }
              }
            }
        """.trimIndent()

        val result = extractor.parseFxTwitterJson(json, "https://x.com/user/status/99999")
        assertTrue(result is SocialMediaExtractor.ExtractResult.Success)
        val success = result as SocialMediaExtractor.ExtractResult.Success
        assertEquals(MediaType.PHOTO, success.media.mediaType)
        assertEquals(1, success.alternatives.size)
        assertEquals("https://pbs.twimg.com/media/two.jpg", success.alternatives.first().mediaUrl)
    }

    @Test
    fun parseInstagramEmbedHtml_extractsReelVideo() {
        val html = """
            <html>
              <head><meta property="og:title" content="Reel Keren" /></head>
              <body>
                <img class="EmbeddedMediaImage" src="https://scontent.cdninstagram.com/cover.jpg" />
                <script>{"video_url":"https:\/\/scontent.cdninstagram.com\/reel.mp4?a=1\u0026b=2"}</script>
              </body>
            </html>
        """.trimIndent()

        val result = extractor.parseInstagramEmbedHtml(
            html = html,
            originalUrl = "https://www.instagram.com/reel/ABC123/",
            finalUrl = "https://www.instagram.com/reel/ABC123/embed/captioned/"
        )
        assertTrue(result is SocialMediaExtractor.ExtractResult.Success)
        val success = result as SocialMediaExtractor.ExtractResult.Success
        assertEquals(SocialPlatform.INSTAGRAM, success.media.platform)
        assertEquals(MediaType.VIDEO, success.media.mediaType)
        assertEquals("https://scontent.cdninstagram.com/reel.mp4?a=1&b=2", success.media.mediaUrl)
    }
}
