package me.damon.glasshome.ui.photos

import android.net.Uri
import android.text.Html
import org.json.JSONObject

/** Hypermedia fragments returned to htmx after a successful upload. */
object PhotoLibraryHtml
{
    private const val ALBUMS = "albums"
    private const val PHOTOS = "photos"

    fun uploaded(result: UploadResult): String = buildString {
        appendMetadata(result)
        appendAlbums(result.manifest)
    }

    fun failed(message: String): String =
        "<span class=\"error-text\">${escape(message)}<br>" +
            "<small>Your selection is still here; try again.</small></span>"

    private fun StringBuilder.appendMetadata(result: UploadResult)
    {
        append("<span id=\"photoCount\" class=\"muted\" hx-swap-oob=\"outerHTML\">")
        append(result.manifest.photoCount())
        append(photoLabel(result.manifest.photoCount()))
        append("</span>")
        append("<div id=\"emptyLibrary\" class=\"empty\" hx-swap-oob=\"outerHTML\"")
        if ((result.manifest.optJSONArray(ALBUMS)?.length() ?: 0) > 0) append(" hidden")
        append(">No published photos yet. Choose an album name above and add your first photo.</div>")
        append("<div id=\"notice\" class=\"notice\" role=\"status\" aria-live=\"polite\" ")
        append("hx-swap-oob=\"outerHTML\"><span class=\"success-text\">Published ")
        append(result.count)
        append(photoLabel(result.count))
        append(" to ")
        append(escape(result.album))
        append("</span></div>")
    }

    private fun StringBuilder.appendAlbums(manifest: JSONObject)
    {
        val albums = manifest.optJSONArray(ALBUMS) ?: return
        for (index in 0 until albums.length()) appendAlbum(albums.getJSONObject(index))
    }

    private fun photoLabel(count: Int): String = if (count == 1) " photo" else " photos"

    private fun StringBuilder.appendAlbum(album: JSONObject)
    {
        val id = escape(album.optString("id"))
        val label = album.optString("label")
        val escapedLabel = escape(label)
        val photos = album.getJSONArray(PHOTOS)
        append("<article class=\"album\"><div class=\"album-header\"><div><h3>")
        append(escapedLabel)
        append("</h3><span class=\"muted\">")
        append(photos.length())
        append(photoLabel(photos.length()))
        append("</span></div><div class=\"album-actions\">")
        appendButton("Rename", "rename", id, escapedLabel)
        appendButton("Delete", "delete-album", id, escapedLabel, "danger")
        append("</div></div><div class=\"photo-grid\">")
        for (index in 0 until photos.length()) appendPhoto(id, escapedLabel, photos.getJSONObject(index))
        append("</div></article>")
    }

    private fun StringBuilder.appendPhoto(albumId: String, albumLabel: String, photo: JSONObject)
    {
        val label = photo.optString("label")
        val escapedLabel = escape(label)
        val id = escape(photo.optString("id"))
        append("<div class=\"photo\"><img src=\"/api/photo?key=")
        append(Uri.encode(photo.optString("key")))
        append("\" alt=\"")
        append(escapedLabel)
        append("\" loading=\"lazy\"><div class=\"photo-body\"><span class=\"photo-name\">")
        append(escapedLabel)
        append("</span><button type=\"button\" class=\"danger\" data-action=\"delete-photo\" data-album=\"")
        append(albumId)
        append("\" data-album-label=\"")
        append(albumLabel)
        append("\" data-photo=\"")
        append(id)
        append("\" data-photo-label=\"")
        append(escapedLabel)
        append("\">Remove</button></div></div>")
    }

    private fun StringBuilder.appendButton(
        label: String,
        action: String,
        albumId: String,
        albumLabel: String,
        className: String = ""
    )
    {
        append("<button type=\"button\"")
        if (className.isNotEmpty()) append(" class=\"$className\"")
        append(" data-action=\"$action\" data-album=\"$albumId\" data-album-label=\"$albumLabel\">$label</button>")
    }

    private fun JSONObject.photoCount(): Int
    {
        val albums = optJSONArray(ALBUMS) ?: return 0
        var count = 0
        for (index in 0 until albums.length()) count += albums.getJSONObject(index).getJSONArray(PHOTOS).length()
        return count
    }

    private fun escape(value: String): String = Html.escapeHtml(value)
}
