package com.personal.daymoney.ui.components

import androidx.compose.ui.graphics.Color

object ColorUtils {
    fun parseHexColor(hex: String?, fallback: Color = Color(0xFF64748B)): Color {
        if (hex.isNullOrBlank()) return fallback
        val cleaned = hex.trim().removePrefix("#")
        return runCatching {
            when (cleaned.length) {
                6 -> {
                    val rgb = cleaned.toLong(16)
                    Color(0xFF000000L or rgb)
                }
                8 -> {
                    val argb = cleaned.toLong(16)
                    Color(argb)
                }
                else -> fallback
            }
        }.getOrDefault(fallback)
    }
}
