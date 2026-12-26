package com.gymtracker.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Chiffres à chasse fixe partout : dans une app faite de poids, de reps et de
 * minutes, les colonnes restent alignées et le compte à rebours ne « tremble »
 * plus à chaque seconde.
 */
private val Base = TextStyle(
    fontFamily = FontFamily.Default,
    fontFeatureSettings = "tnum"
)

/**
 * Échelle complète Material 3 (un rôle oublié retomberait sur les valeurs par
 * défaut, sans les chiffres tabulaires). Graisses marquées sur les titres,
 * interlettrage resserré sur les grandes tailles. Les styles de texte courant
 * et d'étiquettes gardent l'interlettrage d'origine : l'élargir faisait passer
 * « Historique » sur deux lignes dans la barre du bas.
 */
val Typography = Typography(
    // Grands chiffres : compte à rebours du repos
    displayLarge = Base.copy(fontWeight = FontWeight.Medium, fontSize = 57.sp, lineHeight = 64.sp, letterSpacing = (-1).sp),
    displayMedium = Base.copy(fontWeight = FontWeight.Medium, fontSize = 45.sp, lineHeight = 52.sp, letterSpacing = (-1).sp),
    displaySmall = Base.copy(fontWeight = FontWeight.Medium, fontSize = 36.sp, lineHeight = 44.sp, letterSpacing = (-0.5).sp),

    headlineLarge = Base.copy(fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 36.sp, letterSpacing = (-0.4).sp),
    headlineMedium = Base.copy(fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 32.sp, letterSpacing = (-0.3).sp),
    headlineSmall = Base.copy(fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 28.sp, letterSpacing = (-0.2).sp),

    // Titres d'écran et noms d'exercices
    titleLarge = Base.copy(fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 26.sp, letterSpacing = (-0.1).sp),
    titleMedium = Base.copy(fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.sp),
    titleSmall = Base.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp),

    bodyLarge = Base.copy(fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.sp),
    bodyMedium = Base.copy(fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.sp),
    bodySmall = Base.copy(fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.4.sp),

    labelLarge = Base.copy(fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.sp),
    labelMedium = Base.copy(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.sp),
    labelSmall = Base.copy(fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 16.sp, letterSpacing = 0.5.sp)
)
