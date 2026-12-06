package com.mindpulse.app.domain.model

import androidx.compose.ui.graphics.Color

enum class AvatarId(
    val displayName: String,
    val tagline: String,
    val primaryColor: Color,
    val secondaryColor: Color,
    val containerColor: Color
) {
    MOCHI(
        displayName = "Mochi",
        tagline = "Cloud Spirit",
        primaryColor = Color(0xFF10B981),
        secondaryColor = Color(0xFF6EE7B7),
        containerColor = Color(0xFFECFDF5)
    ),
    PIP(
        displayName = "Pip",
        tagline = "Sprout Fox",
        primaryColor = Color(0xFFF97316),
        secondaryColor = Color(0xFFFDBA74),
        containerColor = Color(0xFFFFF7ED)
    ),
    BOBA(
        displayName = "Boba",
        tagline = "Cozy Bear",
        primaryColor = Color(0xFF8B5CF6),
        secondaryColor = Color(0xFFC4B5FD),
        containerColor = Color(0xFFF5F3FF)
    ),
    KIBO(
        displayName = "Kibo",
        tagline = "Mini Bot",
        primaryColor = Color(0xFF2563EB),
        secondaryColor = Color(0xFF93C5FD),
        containerColor = Color(0xFFEFF6FF)
    ),
    LUMI(
        displayName = "Lumi",
        tagline = "Crystal Owl",
        primaryColor = Color(0xFF0D9488),
        secondaryColor = Color(0xFF5EEAD4),
        containerColor = Color(0xFFF0FDFA)
    ),
    NOVA(
        displayName = "Nova",
        tagline = "Star Sprite",
        primaryColor = Color(0xFFF59E0B),
        secondaryColor = Color(0xFFFDE68A),
        containerColor = Color(0xFFFFFBEB)
    ),
    ZUZU(
        displayName = "Zuzu",
        tagline = "Playful Cat",
        primaryColor = Color(0xFFE11D48),
        secondaryColor = Color(0xFFFDA4AF),
        containerColor = Color(0xFFFFF1F2)
    ),
    SORA(
        displayName = "Sora",
        tagline = "Zen Panda",
        primaryColor = Color(0xFF1E293B),
        secondaryColor = Color(0xFF94A3B8),
        containerColor = Color(0xFFF1F5F9)
    );

    companion object {
        fun fromName(name: String?): AvatarId {
            val direct = entries.firstOrNull { it.name == name }
            if (direct != null) return direct
            return when (name) {
                "ORBIT" -> NOVA
                "PRISM" -> MOCHI
                "HEX" -> KIBO
                "WAVE" -> SORA
                "SPARK" -> LUMI
                "LOTUS" -> PIP
                "PULSE" -> BOBA
                "MONOLITH" -> ZUZU
                else -> MOCHI
            }
        }
    }
}
