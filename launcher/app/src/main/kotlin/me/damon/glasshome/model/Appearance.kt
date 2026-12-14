package me.damon.glasshome.model

/** Everything the settings screen can change. */
data class Appearance(
    val layout: LayoutMode = LayoutMode.LIST,
    val material: PillMaterial = PillMaterial.GLASS,
    val icons: IconStyle = IconStyle.GLYPHS
)
