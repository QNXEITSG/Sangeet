package com.anmol.echofy.services.theme

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

data class ExtractedPalette(
    val dominantArgb: Int,
    val vibrantArgb: Int,
    val mutedArgb: Int,
    val darkMutedArgb: Int,
    val lightMutedArgb: Int,
)

data class ThemedTokens(
    val accentArgb: Int,
    val onAccentArgb: Int,
    val bgGradientStartArgb: Int,
    val bgGradientEndArgb: Int,
    val surfaceArgb: Int,
    val textPrimaryArgb: Int,
    val textSecondaryArgb: Int,
)

/**
 * Pure WCAG 2.1 relative luminance & contrast ratio utilities.
 */
object WcagContrast {
    fun relativeLuminance(argb: Int): Double {
        fun channel(c: Int): Double {
            val srgb = (c and 0xFF) / 255.0
            return if (srgb <= 0.03928) srgb / 12.92 else ((srgb + 0.055) / 1.055).pow(2.4)
        }
        val r = channel(argb shr 16)
        val g = channel(argb shr 8)
        val b = channel(argb)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    fun contrastRatio(fgArgb: Int, bgArgb: Int): Double {
        val l1 = relativeLuminance(fgArgb)
        val l2 = relativeLuminance(bgArgb)
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    fun meetsAaText(fgArgb: Int, bgArgb: Int): Boolean = contrastRatio(fgArgb, bgArgb) >= 4.5
    fun meetsAaLargeOrIcon(fgArgb: Int, bgArgb: Int): Boolean = contrastRatio(fgArgb, bgArgb) >= 3.0

    /**
     * Adjusts [fgArgb] lightness toward white or black until [minRatio] is satisfied against [bgArgb].
     */
    fun ensureContrast(fgArgb: Int, bgArgb: Int, minRatio: Double = 4.5): Int {
        if (contrastRatio(fgArgb, bgArgb) >= minRatio) return fgArgb
        val bgLum = relativeLuminance(bgArgb)
        val targetArgb = if (bgLum < 0.5) 0xFFFFFFFF.toInt() else 0xFF000000.toInt()
        for (step in 1..20) {
            val t = step / 20f
            val candidate = lerpArgb(fgArgb, targetArgb, t)
            if (contrastRatio(candidate, bgArgb) >= minRatio) return candidate
        }
        return targetArgb
    }

    private fun lerpArgb(a: Int, b: Int, t: Float): Int {
        val ar = (a shr 16) and 0xFF; val ag = (a shr 8) and 0xFF; val ab = a and 0xFF
        val br = (b shr 16) and 0xFF; val bg = (b shr 8) and 0xFF; val bb = b and 0xFF
        val r = (ar + (br - ar) * t).toInt().coerceIn(0, 255)
        val g = (ag + (bg - ag) * t).toInt().coerceIn(0, 255)
        val bl = (ab + (bb - ab) * t).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or bl
    }
}

interface PaletteCache {
    suspend fun get(coverKey: String): ExtractedPalette?
    suspend fun put(coverKey: String, palette: ExtractedPalette)
}

class InMemoryPaletteCache : PaletteCache {
    private val map = LinkedHashMap<String, ExtractedPalette>()
    override suspend fun get(coverKey: String): ExtractedPalette? = map[coverKey]
    override suspend fun put(coverKey: String, palette: ExtractedPalette) { map[coverKey] = palette }
}

/**
 * Extracts and caches album-art palettes with WCAG AA contrast guard and deterministic fallback.
 *
 * // TODO(integrate): Wire Android Palette / Skia 64x64 downsample quantization and persist PaletteCache.
 */
class PaletteService(
    private val cache: PaletteCache = InMemoryPaletteCache(),
) {
    suspend fun resolveTokens(
        coverUrl: String?,
        fallbackSeed: String,
        isDarkMode: Boolean = true,
        extractFromPixels: (suspend () -> ExtractedPalette?)? = null,
    ): ThemedTokens {
        val cacheKey = coverUrl ?: "fallback:$fallbackSeed"
        val palette = cache.get(cacheKey)
            ?: runCatching { extractFromPixels?.invoke() }.getOrNull()?.also { cache.put(cacheKey, it) }
            ?: deterministicFallbackPalette(fallbackSeed)

        return buildTokens(palette, isDarkMode)
    }

    fun buildTokens(palette: ExtractedPalette, isDarkMode: Boolean): ThemedTokens {
        val bgStart = if (isDarkMode) palette.darkMutedArgb else palette.lightMutedArgb
        val bgEnd = if (isDarkMode) 0xFF0E0E12.toInt() else 0xFFF7F7FA.toInt()
        val surface = if (isDarkMode) 0xFF18181F.toInt() else 0xFFFFFFFF.toInt()
        val baseAccent = palette.vibrantArgb
        val accent = WcagContrast.ensureContrast(baseAccent, surface, minRatio = 3.0)
        val onAccent = WcagContrast.ensureContrast(0xFFFFFFFF.toInt(), accent, minRatio = 4.5)
        val textPrimary = WcagContrast.ensureContrast(
            if (isDarkMode) 0xFFF4F4F6.toInt() else 0xFF121216.toInt(),
            bgStart,
            minRatio = 4.5,
        )
        val textSecondary = WcagContrast.ensureContrast(
            if (isDarkMode) 0xFFB8B8C4.toInt() else 0xFF4A4A55.toInt(),
            bgStart,
            minRatio = 4.5,
        )
        return ThemedTokens(
            accentArgb = accent,
            onAccentArgb = onAccent,
            bgGradientStartArgb = bgStart,
            bgGradientEndArgb = bgEnd,
            surfaceArgb = surface,
            textPrimaryArgb = textPrimary,
            textSecondaryArgb = textSecondary,
        )
    }

    fun deterministicFallbackPalette(seed: String): ExtractedPalette {
        val hue = abs(seed.hashCode() % 360).toFloat()
        val vibrant = hslToArgb(hue, 0.65f, 0.52f)
        val dominant = hslToArgb(hue, 0.45f, 0.38f)
        val muted = hslToArgb(hue, 0.25f, 0.42f)
        val darkMuted = hslToArgb(hue, 0.30f, 0.16f)
        val lightMuted = hslToArgb(hue, 0.25f, 0.88f)
        return ExtractedPalette(dominant, vibrant, muted, darkMuted, lightMuted)
    }

    private fun hslToArgb(h: Float, s: Float, l: Float): Int {
        val c = (1f - abs(2f * l - 1f)) * s
        val x = c * (1f - abs((h / 60f) % 2f - 1f))
        val m = l - c / 2f
        val (r1, g1, b1) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        val r = ((r1 + m) * 255).toInt().coerceIn(0, 255)
        val g = ((g1 + m) * 255).toInt().coerceIn(0, 255)
        val b = ((b1 + m) * 255).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    companion object {
        val DEFAULT_DARK = PaletteService().buildTokens(
            ExtractedPalette(0xFF282838.toInt(), 0xFF1DB954.toInt(), 0xFF3E3E4E.toInt(), 0xFF14141C.toInt(), 0xFFDCDCE6.toInt()),
            isDarkMode = true,
        )
    }
}
