package com.mindpulse.app.domain.model

import androidx.compose.ui.graphics.Color

enum class AvatarId(
    val displayName: String,
    val primaryColor: Color,
    val containerColor: Color
) {
    ORBIT("Orbit", Color(0xFF2563EB), Color(0xFFEFF6FF)),
    PRISM("Prism", Color(0xFF10B981), Color(0xFFECFDF5)),
    HEX("Hex", Color(0xFFF59E0B), Color(0xFFFFFBEB)),
    WAVE("Wave", Color(0xFF0D9488), Color(0xFFF0FDFA)),
    SPARK("Spark", Color(0xFF4F46E5), Color(0xFFEEF2FF)),
    LOTUS("Lotus", Color(0xFFF97316), Color(0xFFFFF7ED)),
    PULSE("Pulse", Color(0xFFEF4444), Color(0xFFFEF2F2)),
    MONOLITH("Monolith", Color(0xFF111827), Color(0xFFF1F5F9));

    companion object {
        fun fromName(name: String?): AvatarId =
            entries.firstOrNull { it.name == name } ?: PRISM
    }
}
