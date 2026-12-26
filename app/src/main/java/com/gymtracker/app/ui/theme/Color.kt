package com.gymtracker.app.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.gymtracker.app.data.ThemeColor
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin

// ────────────────────────────────────────────────────────────────
// Teintes de base : le choix « Couleur » des réglages.
// Elles ne sont jamais affichées telles quelles dans l'interface : chaque
// rôle (accent, texte sur l'accent, fonds…) en est dérivé ci-dessous pour
// garantir la lisibilité en thème sombre comme en thème clair.
// ────────────────────────────────────────────────────────────────
object ThemeColors {
    val GreenPrimary = Color(0xFF4CAF50)
    val BluePrimary = Color(0xFF2196F3)
    val PurplePrimary = Color(0xFF9C27B0)
    val PinkPrimary = Color(0xFFE91E63)
    val OrangePrimary = Color(0xFFFF9800)
    val RedPrimary = Color(0xFFF44336)
    val TealPrimary = Color(0xFF009688)

    fun base(themeColor: ThemeColor): Color = when (themeColor) {
        ThemeColor.GREEN -> GreenPrimary
        ThemeColor.BLUE -> BluePrimary
        ThemeColor.PURPLE -> PurplePrimary
        ThemeColor.PINK -> PinkPrimary
        ThemeColor.ORANGE -> OrangePrimary
        ThemeColor.RED -> RedPrimary
        ThemeColor.TEAL -> TealPrimary
    }
}

/** Tous les rôles de couleur de l'app, pour une teinte et un mode donnés. */
data class AppPalette(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val surfaceHigh: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val outline: Color,
    val outlineVariant: Color,
    val success: Color,
    val onSuccess: Color,
    val warning: Color,
    val onWarning: Color,
    val error: Color,
    val onError: Color
)

/**
 * Dérive la palette en OKLCH : la teinte vient de la couleur choisie, la
 * luminosité de chaque rôle est fixe. Les contrastes texte/fond restent ainsi
 * identiques quelle que soit la couleur (≥ 6:1 sur l'accent en sombre,
 * ≥ 5:1 en clair) — voir PaletteContrastTest.
 *
 * Les neutres portent une pointe de la teinte (chroma ~0,01) : les gris
 * s'accordent à l'accent au lieu de rester des gris purs, à la manière de
 * Material 3. Leurs luminosités reprennent celles des anciens gris
 * (#121212, #1E1E1E, #2D2D2D) pour conserver l'ambiance de l'app.
 */
object PaletteBuilder {

    fun build(base: Color, dark: Boolean): AppPalette {
        val (_, baseChroma, hue) = Oklch.fromColor(base)
        val accentChroma = minOf(0.17f, baseChroma)
        fun c(l: Float, chroma: Float, h: Float = hue) = Oklch.toColor(l, chroma, h)

        return if (dark) {
            AppPalette(
                primary = c(0.70f, accentChroma),
                onPrimary = c(0.22f, 0.06f),
                primaryContainer = c(0.33f, 0.075f),
                onPrimaryContainer = c(0.90f, 0.07f),
                background = c(0.182f, 0.008f),
                surface = c(0.235f, 0.010f),
                surfaceVariant = c(0.297f, 0.012f),
                surfaceHigh = c(0.345f, 0.014f),
                onSurface = c(0.95f, 0.006f),
                onSurfaceVariant = c(0.78f, 0.014f),
                outline = c(0.56f, 0.014f),
                outlineVariant = c(0.37f, 0.012f),
                success = c(0.78f, 0.17f, SUCCESS_HUE),
                onSuccess = c(0.24f, 0.05f, SUCCESS_HUE),
                warning = c(0.84f, 0.15f, WARNING_HUE),
                onWarning = c(0.24f, 0.05f, WARNING_HUE),
                error = c(0.78f, 0.17f, ERROR_HUE),
                onError = c(0.24f, 0.05f, ERROR_HUE)
            )
        } else {
            AppPalette(
                primary = c(0.52f, accentChroma),
                onPrimary = c(0.995f, 0f),
                primaryContainer = c(0.93f, 0.05f),
                onPrimaryContainer = c(0.30f, 0.09f),
                background = c(0.975f, 0.006f),
                surface = c(0.998f, 0.003f),
                surfaceVariant = c(0.955f, 0.010f),
                surfaceHigh = c(0.925f, 0.012f),
                onSurface = c(0.22f, 0.010f),
                onSurfaceVariant = c(0.45f, 0.014f),
                outline = c(0.62f, 0.014f),
                outlineVariant = c(0.87f, 0.010f),
                success = c(0.50f, 0.17f, SUCCESS_HUE),
                onSuccess = c(0.995f, 0f),
                warning = c(0.55f, 0.13f, WARNING_HUE),
                onWarning = c(0.995f, 0f),
                error = c(0.50f, 0.17f, ERROR_HUE),
                onError = c(0.995f, 0f)
            )
        }
    }

    /**
     * Couleurs distinguant les groupes de superset (bordure et étiquette).
     * Même luminosité que l'accent : lisibles en texte sur les cartes dans
     * les deux thèmes, quelle que soit la teinte.
     */
    fun supersetColors(dark: Boolean): List<Color> =
        SUPERSET_BASES.map { base ->
            val (_, chroma, hue) = Oklch.fromColor(base)
            Oklch.toColor(if (dark) 0.70f else 0.52f, minOf(0.15f, chroma), hue)
        }

    private val SUPERSET_BASES = listOf(
        Color(0xFFE91E63), // rose
        Color(0xFF2196F3), // bleu
        Color(0xFFFF9800), // orange
        Color(0xFF9C27B0), // violet
        Color(0xFF00BCD4)  // cyan
    )

    // Teintes des couleurs d'état, indépendantes de l'accent
    private const val SUCCESS_HUE = 150f
    private const val WARNING_HUE = 80f
    private const val ERROR_HUE = 25f
}

/** Conversions sRGB ↔ OKLCH (Björn Ottosson), avec réduction de chroma hors gamut. */
internal object Oklch {

    data class Lch(val l: Float, val c: Float, val h: Float)

    fun fromColor(color: Color): Lch {
        val r = toLinear(color.red)
        val g = toLinear(color.green)
        val b = toLinear(color.blue)
        val l = cbrt(0.4122214708f * r + 0.5363325363f * g + 0.0514459929f * b)
        val m = cbrt(0.2119034982f * r + 0.6806995451f * g + 0.1073969566f * b)
        val s = cbrt(0.0883024619f * r + 0.2817188376f * g + 0.6299787005f * b)
        val lightness = 0.2104542553f * l + 0.7936177850f * m - 0.0040720468f * s
        val a = 1.9779984951f * l - 2.4285922050f * m + 0.4505937099f * s
        val bb = 0.0259040371f * l + 0.7827717662f * m - 0.8086757660f * s
        val hue = (Math.toDegrees(atan2(bb, a).toDouble()).toFloat() + 360f) % 360f
        return Lch(lightness, hypot(a, bb), hue)
    }

    /** Couleur la plus proche dans le gamut sRGB : on réduit la chroma, pas la luminosité. */
    fun toColor(l: Float, c: Float, h: Float): Color {
        var rgb = toLinearRgb(l, c, h)
        if (!inGamut(rgb)) {
            var lo = 0f
            var hi = c
            rgb = toLinearRgb(l, 0f, h)
            repeat(24) {
                val mid = (lo + hi) / 2f
                val candidate = toLinearRgb(l, mid, h)
                if (inGamut(candidate)) {
                    lo = mid
                    rgb = candidate
                } else {
                    hi = mid
                }
            }
        }
        return Color(
            red = toSrgb(rgb[0]),
            green = toSrgb(rgb[1]),
            blue = toSrgb(rgb[2])
        )
    }

    private fun toLinearRgb(l: Float, c: Float, h: Float): FloatArray {
        val rad = Math.toRadians(h.toDouble())
        val a = (c * cos(rad)).toFloat()
        val b = (c * sin(rad)).toFloat()
        val l3 = (l + 0.3963377774f * a + 0.2158037573f * b).pow(3)
        val m3 = (l - 0.1055613458f * a - 0.0638541728f * b).pow(3)
        val s3 = (l - 0.0894841775f * a - 1.2914855480f * b).pow(3)
        return floatArrayOf(
            4.0767416621f * l3 - 3.3077115913f * m3 + 0.2309699292f * s3,
            -1.2684380046f * l3 + 2.6097574011f * m3 - 0.3413193965f * s3,
            -0.0041960863f * l3 - 0.7034186147f * m3 + 1.7076147010f * s3
        )
    }

    private fun inGamut(rgb: FloatArray) = rgb.all { it in -1e-4f..1.0001f }

    private fun toLinear(c: Float): Float =
        if (c <= 0.04045f) c / 12.92f else ((c + 0.055f) / 1.055f).pow(2.4f)

    private fun toSrgb(c: Float): Float {
        val v = c.coerceIn(0f, 1f)
        val s = if (v <= 0.0031308f) 12.92f * v else 1.055f * v.pow(1f / 2.4f) - 0.055f
        return s.coerceIn(0f, 1f)
    }
}

// ────────────────────────────────────────────────────────────────
// Rôles courants, lus partout dans l'interface.
// Ce sont des états Compose : changer la couleur ou le mode dans les
// réglages recompose immédiatement tout l'écran.
// ────────────────────────────────────────────────────────────────

private var currentBase: Color = ThemeColors.GreenPrimary
private var currentDark: Boolean = true
private val initial = PaletteBuilder.build(currentBase, currentDark)

var Primary by mutableStateOf(initial.primary)
    private set
var OnPrimary by mutableStateOf(initial.onPrimary)
    private set
var PrimaryContainer by mutableStateOf(initial.primaryContainer)
    private set
var OnPrimaryContainer by mutableStateOf(initial.onPrimaryContainer)
    private set
var Background by mutableStateOf(initial.background)
    private set
var OnBackground by mutableStateOf(initial.onSurface)
    private set
var Surface by mutableStateOf(initial.surface)
    private set
var SurfaceVariant by mutableStateOf(initial.surfaceVariant)
    private set
var SurfaceHigh by mutableStateOf(initial.surfaceHigh)
    private set
var OnSurface by mutableStateOf(initial.onSurface)
    private set
var OnSurfaceVariant by mutableStateOf(initial.onSurfaceVariant)
    private set
var Outline by mutableStateOf(initial.outline)
    private set
var OutlineVariant by mutableStateOf(initial.outlineVariant)
    private set

/** Série validée, objectif atteint */
var Completed by mutableStateOf(initial.success)
    private set
var OnCompleted by mutableStateOf(initial.onSuccess)
    private set

/** Avertissement : stagnation, reprise, référence approximative */
var InProgress by mutableStateOf(initial.warning)
    private set
var OnInProgress by mutableStateOf(initial.onWarning)
    private set

var Error by mutableStateOf(initial.error)
    private set
var OnError by mutableStateOf(initial.onError)
    private set

/**
 * Fond des champs de saisie et des pastilles inactives posés sur une ligne
 * de série : un creux translucide qui suit la teinte de la ligne (verte
 * quand la série est validée) au lieu d'un noir pur plaqué dessus.
 */
var FieldWell by mutableStateOf(Color.Black.copy(alpha = 0.24f))
    private set

/** Couleur de chaque groupe de superset, dans l'ordre des groupes */
var SupersetColors by mutableStateOf(PaletteBuilder.supersetColors(currentDark))
    private set

// Séries des graphiques de progression
val ChartLine1 = Color(0xFF4CAF50)
val ChartLine2 = Color(0xFF2196F3)
val ChartLine3 = Color(0xFFFFC107)

fun updateThemeMode(isDark: Boolean) {
    currentDark = isDark
    applyPalette()
}

fun updatePrimaryColor(themeColor: ThemeColor) {
    currentBase = ThemeColors.base(themeColor)
    applyPalette()
}

private fun applyPalette() {
    val p = PaletteBuilder.build(currentBase, currentDark)
    Primary = p.primary
    OnPrimary = p.onPrimary
    PrimaryContainer = p.primaryContainer
    OnPrimaryContainer = p.onPrimaryContainer
    Background = p.background
    OnBackground = p.onSurface
    Surface = p.surface
    SurfaceVariant = p.surfaceVariant
    SurfaceHigh = p.surfaceHigh
    OnSurface = p.onSurface
    OnSurfaceVariant = p.onSurfaceVariant
    Outline = p.outline
    OutlineVariant = p.outlineVariant
    Completed = p.success
    OnCompleted = p.onSuccess
    InProgress = p.warning
    OnInProgress = p.onWarning
    Error = p.error
    OnError = p.onError
    SupersetColors = PaletteBuilder.supersetColors(currentDark)
    FieldWell = if (currentDark) Color.Black.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.85f)
}
