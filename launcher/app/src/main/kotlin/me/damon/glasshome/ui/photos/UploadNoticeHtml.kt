package me.damon.glasshome.ui.photos

import android.text.Html

/** Upload summaries with explicit published and failed filenames. */
object UploadNoticeHtml
{
    fun render(result: UploadResult): String = buildString {
        val partial = result.failures.isNotEmpty()
        append("<div id=\"notice\" class=\"notice\" role=\"status\" aria-live=\"polite\" ")
        append("hx-swap-oob=\"outerHTML\"><span class=\"")
        append(if (partial) "warning-text" else "success-text")
        append("\">Published ")
        append(result.count)
        append(photoLabel(result.count))
        append(" to ")
        append(escape(result.album))
        if (partial)
        {
            append("; ")
            append(result.failures.size)
            append(failureLabel(result.failures.size))
        }
        append("</span>")
        appendPublished(result.published)
        appendFailures(result.failures)
        append("</div>")
    }

    fun failed(result: UploadResult): String = buildString {
        append("<span class=\"error-text\">No photos published; ")
        append(result.failures.size)
        append(failureLabel(result.failures.size))
        append("</span>")
        appendFailures(result.failures)
        append("<small>Only the failed photos remain selected for retry.</small>")
    }

    fun failed(message: String): String = "<span class=\"error-text\">${escape(message)}</span>"

    private fun StringBuilder.appendPublished(files: List<String>)
    {
        if (files.isEmpty()) return
        append("<ul class=\"upload-file-list published-list\">")
        files.forEach { file -> append("<li>${escape(file)}</li>") }
        append("</ul>")
    }

    private fun StringBuilder.appendFailures(failures: List<UploadFailure>)
    {
        if (failures.isEmpty()) return
        append("<ul class=\"upload-file-list failure-list\">")
        failures.forEach { failure ->
            append("<li><strong>${escape(failure.file)}</strong>: ${escape(failure.message)}</li>")
        }
        append("</ul>")
    }

    private fun photoLabel(count: Int): String = if (count == 1) " photo" else " photos"

    private fun failureLabel(count: Int): String = if (count == 1) " failure" else " failures"

    private fun escape(value: String): String = Html.escapeHtml(value)
}
