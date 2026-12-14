package me.damon.glasshome.model

/** What the home screen draws. */
data class HomeState(
    val appearance: Appearance = Appearance(),
    val entries: List<AppEntry> = emptyList(),
    val allEntries: List<AppEntry> = emptyList(),
    val hiddenPackages: Set<String> = emptySet()
)
