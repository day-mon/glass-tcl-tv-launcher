package me.damon.glasshome.ui.photos

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PhotoLibraryHtmlTest
{
    @Test
    fun `upload response updates htmx targets and escapes user content`()
    {
        val albumLabel = "<script>alert('album')</script>"
        val photoLabel = "<img src=x onerror=alert('photo')>"
        val manifest = JSONObject().put("version", 1).put(
            "albums",
            JSONArray().put(
                JSONObject()
                    .put("id", "landscapes")
                    .put("label", albumLabel)
                    .put(
                        "photos",
                        JSONArray().put(
                            JSONObject()
                                .put("id", "one.jpg")
                                .put("label", photoLabel)
                                .put("key", "glasshome/landscapes/one.jpg")
                        )
                    )
            )
        )

        val result = UploadResult(manifest, albumLabel, listOf("one.jpg"), emptyList())
        val html = PhotoLibraryHtml.uploaded(result)

        assertTrue("id=\"photoCount\"" in html)
        assertTrue("id=\"notice\"" in html)
        assertTrue("hx-swap-oob=\"outerHTML\"" in html)
        assertTrue("data-action=\"delete-photo\"" in html)
        assertTrue("glasshome%2Flandscapes%2Fone.jpg" in html)
        assertFalse("<script>" in html)
        assertFalse("<img src=x" in html)
        assertTrue("&lt;script&gt;" in html)
        assertTrue("&lt;img src=x" in html)

        val error = UploadNoticeHtml.failed(albumLabel)
        assertTrue("class=\"error-text\"" in error)
        assertFalse("<script>" in error)
        assertTrue("&lt;script&gt;" in error)
    }
}
