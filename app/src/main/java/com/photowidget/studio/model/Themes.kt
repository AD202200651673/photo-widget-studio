package com.photowidget.studio.model

data class NamedTheme(val name: String, val style: Style, val custom: Boolean = false)

object Themes {
    private fun c(v: Long) = v.toInt()

    val builtIn = listOf(
        NamedTheme("Minimal White", Style(borderWidth = 0.04f, borderColor = c(0xFFFFFFFF), shadow = 0.45f, corner = 0.12f)),
        NamedTheme("Pastel", Style(filter = PhotoFilter.PASTEL, borderWidth = 0.035f, borderColor = c(0xFFD9CCF5), background = c(0xFFFDF1E8), corner = 0.28f)),
        NamedTheme("Pink", Style(filter = PhotoFilter.WARM, borderWidth = 0.035f, borderColor = c(0xFFFF9EC2), glow = 0.55f, glowColor = c(0xFFFF77AA), corner = 0.3f)),
        NamedTheme("Black & White", Style(filter = PhotoFilter.NOIR, borderWidth = 0.02f, borderColor = c(0xFF111111), shadow = 0.5f, corner = 0.06f)),
        NamedTheme("Vintage", Style(filter = PhotoFilter.VINTAGE, borderWidth = 0.045f, borderColor = c(0xFFF3E6CC), shadow = 0.5f, corner = 0.08f)),
        NamedTheme("Y2K", Style(filter = PhotoFilter.VIVID, borderWidth = 0.035f, borderColor = c(0xFF9BE8FF), glow = 0.9f, glowColor = c(0xFFC44BFF), background = c(0xFF2B1B54), corner = 0.35f)),
        NamedTheme("Cute & Playful", Style(borderWidth = 0.06f, borderColor = c(0xFFFFD45C), shadow = 0.35f, background = c(0xFFFFE3EC), corner = 0.45f, gap = 0.04f)),
        NamedTheme("Transparent", Style(borderWidth = 0f, shadow = 0f, background = 0, corner = 0.2f)),
        NamedTheme("Minimalist Modern", Style(contrast = 1.08f, borderWidth = 0.008f, borderColor = c(0xFFE8E4DF), shadow = 0.25f, corner = 0.14f, gap = 0.015f)),
    )
}
