package com.example.ui.theme

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

data class RsgThemePalette(
    val id: String,
    val nameEn: String,
    val nameBn: String,
    val description: String,
    val primary: Color,
    val secondary: Color,
    val bgDeep: Color,
    val bgPrimary: Color,
    val bgGradientEnd: Color,
    val isLightBackground: Boolean,
    val bubbleColors: List<Color>,
    val previewGradient: List<Color>,
    val isLogoWallpaper: Boolean = false,
    val surfaceCard: Color = Color(0xFF121726),
    val surfaceElevated: Color = Color(0xFF1A2136),
    val surfaceGlass: Color = Color(0xFF222B45),
    val textPrimary: Color = Color(0xFFF8FAFC),
    val textSecondary: Color = Color(0xFFCBD5E1),
    val textMuted: Color = Color(0xFF94A3B8),
    val borderSubtle: Color = Color(0xFF2A344E)
)

enum class RsgAppTheme(
    val id: String,
    val nameEn: String,
    val nameBn: String,
    val description: String,
    val palette: RsgThemePalette
) {
    BLACK_VOID(
        id = "black_void",
        nameEn = "Black Background",
        nameBn = "কালো ব্যাকগ্রাউন্ড (Black)",
        description = "পিছনের ডিপ ব্ল্যাক ব্যাকগ্রাউন্ড ও কালো কার্ডের ক্লাসিক লুক",
        palette = RsgThemePalette(
            id = "black_void",
            nameEn = "Black",
            nameBn = "কালো",
            description = "পিছনের ডিপ ব্ল্যাক ব্যাকগ্রাউন্ড",
            primary = Color(0xFFFFD700),
            secondary = Color(0xFF06B6D4),
            bgDeep = Color(0xFF07090E),
            bgPrimary = Color(0xFF0B0E17),
            bgGradientEnd = Color(0xFF090D18),
            isLightBackground = false,
            bubbleColors = listOf(
                Color(0xFFFFD700),
                Color(0xFF06B6D4),
                Color(0xFF8B5CF6),
                Color(0xFF10B981),
                Color(0xFFF43F5E),
                Color(0xFF3B82F6)
            ),
            previewGradient = listOf(Color(0xFF07090E), Color(0xFF121726), Color(0xFF000000))
        )
    ),

    WHITE_LIGHT(
        id = "white_light",
        nameEn = "White Background",
        nameBn = "সাদা ব্যাকগ্রাউন্ড (White)",
        description = "পিছনের উজ্জ্বল সাদা ব্যাকগ্রাউন্ডের উপর স্পষ্ট কালো কার্ড",
        palette = RsgThemePalette(
            id = "white_light",
            nameEn = "White",
            nameBn = "সাদা",
            description = "পিছনের উজ্জ্বল সাদা ব্যাকগ্রাউন্ড",
            primary = Color(0xFF2563EB),
            secondary = Color(0xFF0D9488),
            bgDeep = Color(0xFFFFFFFF),
            bgPrimary = Color(0xFFF1F5F9),
            bgGradientEnd = Color(0xFFE2E8F0),
            isLightBackground = true,
            bubbleColors = listOf(
                Color(0xFF93C5FD),
                Color(0xFFC4B5FD),
                Color(0xFF99F6E4),
                Color(0xFFFDE68A),
                Color(0xFFFBCFE8),
                Color(0xFFBAE6FD)
            ),
            previewGradient = listOf(Color(0xFFFFFFFF), Color(0xFFF1F5F9), Color(0xFFE2E8F0))
        )
    ),

    PURPLE_VIOLET(
        id = "purple_violet",
        nameEn = "Purple Background",
        nameBn = "বেগুনি ব্যাকগ্রাউন্ড (Purple)",
        description = "পিছনের রাজকীয় ভায়োলেট ব্যাকগ্রাউন্ডের উপর স্পষ্ট কালো কার্ড",
        palette = RsgThemePalette(
            id = "purple_violet",
            nameEn = "Purple",
            nameBn = "বেগুনি",
            description = "পিছনের রাজকীয় ভায়োলেট ব্যাকগ্রাউন্ড",
            primary = Color(0xFFC084FC),
            secondary = Color(0xFFA855F7),
            bgDeep = Color(0xFF1A0B2E),
            bgPrimary = Color(0xFF120521),
            bgGradientEnd = Color(0xFF0A0213),
            isLightBackground = false,
            bubbleColors = listOf(
                Color(0xFFC084FC),
                Color(0xFFA855F7),
                Color(0xFF8B5CF6),
                Color(0xFF9333EA),
                Color(0xFFEC4899),
                Color(0xFFD946EF)
            ),
            previewGradient = listOf(Color(0xFF7E22CE), Color(0xFF1A0B2E), Color(0xFF0A0213))
        )
    ),

    RED_CRIMSON(
        id = "red_crimson",
        nameEn = "Red Background",
        nameBn = "লাল ব্যাকগ্রাউন্ড (Red)",
        description = "পিছনের রুবি ও ক্রিমসন ব্যাকগ্রাউন্ডের উপর স্পষ্ট কালো কার্ড",
        palette = RsgThemePalette(
            id = "red_crimson",
            nameEn = "Red",
            nameBn = "লাল",
            description = "পিছনের রুবি ও ক্রিমসন ব্যাকগ্রাউন্ড",
            primary = Color(0xFFFF2A55),
            secondary = Color(0xFFFB7185),
            bgDeep = Color(0xFF28040D),
            bgPrimary = Color(0xFF1B0208),
            bgGradientEnd = Color(0xFF0D0104),
            isLightBackground = false,
            bubbleColors = listOf(
                Color(0xFFFF2A55),
                Color(0xFFFB7185),
                Color(0xFFE11D48),
                Color(0xFFBE123C),
                Color(0xFFF43F5E),
                Color(0xFFFFD700)
            ),
            previewGradient = listOf(Color(0xFFBE123C), Color(0xFF28040D), Color(0xFF0D0104))
        )
    ),

    BLUE_OCEAN(
        id = "blue_ocean",
        nameEn = "Blue Background",
        nameBn = "নীল ব্যাকগ্রাউন্ড (Blue)",
        description = "পিছনের ডিপ রয়্যাল ব্লু ব্যাকগ্রাউন্ডের উপর স্পষ্ট কালো কার্ড",
        palette = RsgThemePalette(
            id = "blue_ocean",
            nameEn = "Blue",
            nameBn = "নীল",
            description = "পিছনের ডিপ রয়্যাল ব্লু ব্যাকগ্রাউন্ড",
            primary = Color(0xFF38BDF8),
            secondary = Color(0xFF60A5FA),
            bgDeep = Color(0xFF04142B),
            bgPrimary = Color(0xFF020B18),
            bgGradientEnd = Color(0xFF01060E),
            isLightBackground = false,
            bubbleColors = listOf(
                Color(0xFF38BDF8),
                Color(0xFF2563EB),
                Color(0xFF0284C7),
                Color(0xFF06B6D4),
                Color(0xFF818CF8),
                Color(0xFF60A5FA)
            ),
            previewGradient = listOf(Color(0xFF0284C7), Color(0xFF04142B), Color(0xFF01060E))
        )
    ),

    GREEN_EMERALD(
        id = "green_emerald",
        nameEn = "Green Background",
        nameBn = "সবুজ ব্যাকগ্রাউন্ড (Green)",
        description = "পিছনের ডিপ এমারেল্ড গ্রিন ব্যাকগ্রাউন্ডের উপর স্পষ্ট কালো কার্ড",
        palette = RsgThemePalette(
            id = "green_emerald",
            nameEn = "Green",
            nameBn = "সবুজ",
            description = "পিছনের ডিপ এমারেল্ড গ্রিন ব্যাকগ্রাউন্ড",
            primary = Color(0xFF10B981),
            secondary = Color(0xFF34D399),
            bgDeep = Color(0xFF021F14),
            bgPrimary = Color(0xFF01140D),
            bgGradientEnd = Color(0xFF000A06),
            isLightBackground = false,
            bubbleColors = listOf(
                Color(0xFF10B981),
                Color(0xFF059669),
                Color(0xFF34D399),
                Color(0xFF14B8A6),
                Color(0xFF22C55E),
                Color(0xFFFFD700)
            ),
            previewGradient = listOf(Color(0xFF059669), Color(0xFF021F14), Color(0xFF000A06))
        )
    ),

    RSG_LOGO(
        id = "rsg_logo",
        nameEn = "RSG Logo Theme",
        nameBn = "আরএসজি লোগো থিম (RSG Logo)",
        description = "অফিশিয়াল RSG লোগো ও সবুজ-সাদা ব্র্যান্ডিং থিম",
        palette = RsgThemePalette(
            id = "rsg_logo",
            nameEn = "RSG Logo",
            nameBn = "আরএসজি লোগো",
            description = "অফিশিয়াল RSG লোগো ও সবুজ-সাদা ব্র্যান্ডিং",
            primary = Color(0xFF066830),
            secondary = Color(0xFFF5A623),
            bgDeep = Color(0xFFFFFFFF),
            bgPrimary = Color(0xFFF5FAF7),
            bgGradientEnd = Color(0xFFE8F5EC),
            isLightBackground = true,
            bubbleColors = listOf(
                Color(0xFF066830),
                Color(0xFF16A34A),
                Color(0xFFF5A623),
                Color(0xFF044D22)
            ),
            previewGradient = listOf(Color(0xFFFFFFFF), Color(0xFFE7F5EC), Color(0xFF066830)),
            isLogoWallpaper = true,
            surfaceCard = Color(0xF2FFFFFF),
            surfaceElevated = Color(0xF5ECF7F0),
            surfaceGlass = Color(0xFFDEF0E4),
            textPrimary = Color(0xFF000000),
            textSecondary = Color(0xFF0F172A),
            textMuted = Color(0xFF1E293B),
            borderSubtle = Color(0xFF6BBF8A)
        )
    );

    companion object {
        fun fromId(id: String?): RsgAppTheme {
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: BLACK_VOID
        }
    }
}

val LocalRsgTheme = compositionLocalOf { RsgAppTheme.BLACK_VOID.palette }
