package com.gymtracker.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.gymtracker.app.data.ThemeColor
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Chaque couleur choisissable, en thème sombre et clair, doit garder ses
 * paires texte/fond lisibles (WCAG AA : 4,5:1 pour le texte, 3:1 pour les
 * éléments graphiques et les grands titres).
 */
class PaletteContrastTest {

    private fun contrast(a: Color, b: Color): Double {
        val la = a.luminance().toDouble()
        val lb = b.luminance().toDouble()
        val (hi, lo) = if (la > lb) la to lb else lb to la
        return (hi + 0.05) / (lo + 0.05)
    }

    private val textPairs: List<Triple<String, (AppPalette) -> Color, (AppPalette) -> Color>> = listOf(
        Triple("texte sur accent", { it.onPrimary }, { it.primary }),
        Triple("texte sur conteneur d'accent", { it.onPrimaryContainer }, { it.primaryContainer }),
        Triple("texte principal sur carte", { it.onSurface }, { it.surface }),
        Triple("texte principal sur fond", { it.onSurface }, { it.background }),
        Triple("texte secondaire sur carte", { it.onSurfaceVariant }, { it.surface }),
        Triple("texte secondaire sur ligne de série", { it.onSurfaceVariant }, { it.surfaceVariant }),
        Triple("texte secondaire sur fond surélevé", { it.onSurfaceVariant }, { it.surfaceHigh }),
        Triple("accent en texte sur carte", { it.primary }, { it.surface }),
        Triple("accent en texte sur fond", { it.primary }, { it.background }),
        Triple("texte sur succès", { it.onSuccess }, { it.success }),
        Triple("texte sur avertissement", { it.onWarning }, { it.warning }),
        Triple("texte sur erreur", { it.onError }, { it.error }),
        Triple("avertissement en texte sur carte", { it.warning }, { it.surface }),
        Triple("erreur en texte sur carte", { it.error }, { it.surface }),
        Triple("succès en texte sur carte", { it.success }, { it.surface })
    )

    private val graphicPairs: List<Triple<String, (AppPalette) -> Color, (AppPalette) -> Color>> = listOf(
        Triple("contour sur carte", { it.outline }, { it.surface }),
        Triple("accent sur ligne de série", { it.primary }, { it.surfaceVariant })
    )

    @Test
    fun everyThemeColorStaysReadableInBothModes() {
        val failures = mutableListOf<String>()
        for (themeColor in ThemeColor.values()) {
            for (dark in listOf(true, false)) {
                val palette = PaletteBuilder.build(ThemeColors.base(themeColor), dark)
                val mode = if (dark) "sombre" else "clair"
                textPairs.forEach { (label, fg, bg) ->
                    val ratio = contrast(fg(palette), bg(palette))
                    if (ratio < 4.5) failures += "$themeColor $mode — $label : %.2f < 4.5".format(ratio)
                }
                graphicPairs.forEach { (label, fg, bg) ->
                    val ratio = contrast(fg(palette), bg(palette))
                    if (ratio < 3.0) failures += "$themeColor $mode — $label : %.2f < 3.0".format(ratio)
                }
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun supersetColorsAreReadableAsLabels() {
        // Les étiquettes « SUPERSET » sont écrites dans ces couleurs sur les cartes
        val failures = mutableListOf<String>()
        for (dark in listOf(true, false)) {
            val surface = PaletteBuilder.build(ThemeColors.base(ThemeColor.GREEN), dark).surface
            PaletteBuilder.supersetColors(dark).forEachIndexed { index, color ->
                val ratio = contrast(color, surface)
                if (ratio < 4.5) failures += "superset ${index + 1} ${if (dark) "sombre" else "clair"} : %.2f".format(ratio)
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun surfacesStepUpInLightnessInDarkMode() {
        // Fond < carte < ligne de série < surélevé : la hiérarchie des plans reste lisible
        for (themeColor in ThemeColor.values()) {
            val p = PaletteBuilder.build(ThemeColors.base(themeColor), dark = true)
            val levels = listOf(p.background, p.surface, p.surfaceVariant, p.surfaceHigh).map { it.luminance() }
            assertTrue("$themeColor : $levels", levels.zipWithNext().all { (a, b) -> b > a })
        }
    }
}
