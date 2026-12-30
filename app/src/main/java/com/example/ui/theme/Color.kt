package com.example.ui.theme

import androidx.compose.ui.graphics.Color

enum class PhosphorPreset(
    val id: String,
    val label: String,
    val primary: Color,
    val bright: Color,
    val mid: Color,
    val dim: Color,
    val soft: Color,
    val hexLabel: String,
) {
    GREEN(
        id = "GREEN",
        label = "Verde Fósforo",
        primary = Color(0xFF26FF6B),
        bright = Color(0xFF75FF9E),
        mid = Color(0xFF16B84B),
        dim = Color(0x4726FF6B),
        soft = Color(0x1F26FF6B),
        hexLabel = "#26FF6B",
    ),
    AMBER(
        id = "AMBER",
        label = "Ámbar Mojave",
        primary = Color(0xFFFFB000),
        bright = Color(0xFFFFD466),
        mid = Color(0xFFB37400),
        dim = Color(0x47FFB000),
        soft = Color(0x1FFFB000),
        hexLabel = "#FFB000",
    ),
    CYAN(
        id = "CYAN",
        label = "Azul Vault",
        primary = Color(0xFF2CE8F5),
        bright = Color(0xFF8FF5FC),
        mid = Color(0xFF159AA3),
        dim = Color(0x472CE8F5),
        soft = Color(0x1F2CE8F5),
        hexLabel = "#2CE8F5",
    ),
    CRIMSON(
        id = "CRIMSON",
        label = "Rojo Carmesí",
        primary = Color(0xFFFF4D4D),
        bright = Color(0xFFFF9494),
        mid = Color(0xFFB32424),
        dim = Color(0x47FF4D4D),
        soft = Color(0x1FFF4D4D),
        hexLabel = "#FF4D4D",
    ),
    WHITE(
        id = "WHITE",
        label = "Blanco Terminal",
        primary = Color(0xFFE8FFF0),
        bright = Color(0xFFFFFFFF),
        mid = Color(0xFF9AB8A5),
        dim = Color(0x47E8FFF0),
        soft = Color(0x1FE8FFF0),
        hexLabel = "#E8FFF0",
    );

    companion object {
        fun fromId(id: String): PhosphorPreset = entries.firstOrNull { it.id == id } ?: GREEN
    }
}

val AmoledBlack = Color(0xFF000000)
val AmoledSurface = Color(0xFF050A06)
