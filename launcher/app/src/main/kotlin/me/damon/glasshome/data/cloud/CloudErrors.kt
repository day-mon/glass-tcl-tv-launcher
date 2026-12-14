package me.damon.glasshome.data.cloud

/** The failures the phone sees when it talks to the photo manager, each with its status code. */
object CloudErrors
{
    fun albumNameRequired() = PhotoManagerError("Album name is required")

    fun albumNotFound() = PhotoManagerError("Album not found", HTTP_NOT_FOUND)

    fun photoNotFound() = PhotoManagerError("Photo not found", HTTP_NOT_FOUND)

    fun notConfigured() = PhotoManagerError("Connect Backblaze B2 first", HTTP_CONFLICT)

    fun manifestUnreadable() = PhotoManagerError("The published manifest is not valid JSON", HTTP_BAD_GATEWAY)

    fun manifestUnsupported() =
        PhotoManagerError("The published manifest has an unsupported format", HTTP_BAD_GATEWAY)
}

internal const val HTTP_NOT_FOUND = 404
internal const val HTTP_CONFLICT = 409
internal const val HTTP_BAD_GATEWAY = 502
