package me.damon.glasshome.model.wallpaper

private const val MINUTE_MILLIS = 60_000L
private const val HOUR_MILLIS = 60 * MINUTE_MILLIS
private const val QUARTER_HOUR_MILLIS = 15 * MINUTE_MILLIS
private const val FOUR_HOURS_MILLIS = 4 * HOUR_MILLIS

/** How often the background moves on. */
enum class ShuffleInterval(val millis: Long)
{
    ON_RETURN(0L),
    MINUTES_15(QUARTER_HOUR_MILLIS),
    HOUR_1(HOUR_MILLIS),
    HOURS_4(FOUR_HOURS_MILLIS)
}
