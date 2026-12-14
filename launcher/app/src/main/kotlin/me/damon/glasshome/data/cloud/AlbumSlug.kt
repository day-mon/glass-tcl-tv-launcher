package me.damon.glasshome.data.cloud

/** "Summer 2026" becomes "summer-2026": readable in a URL, and stable as a manifest id. */
object AlbumSlug
{
    fun of(label: String): String
    {
        val id = label.trim().lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
        if (id.isEmpty()) throw CloudErrors.albumNameRequired()
        return id
    }
}
