package com.gymtracker.app.ui.theme

import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp

/** Rayons d'arrondi de l'app : 6 / 8 / 12 / 16 / 24 dp */
val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun GymTrackerTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    // Tous les rôles Material sont renseignés : un rôle oublié retomberait
    // sur la valeur sombre par défaut, même en thème clair (bordures de
    // champs, séparateurs, dialogues…).
    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = Primary,
            onPrimary = OnPrimary,
            primaryContainer = PrimaryContainer,
            onPrimaryContainer = OnPrimaryContainer,
            inversePrimary = PrimaryContainer,
            secondary = Primary,
            onSecondary = OnPrimary,
            secondaryContainer = PrimaryContainer,
            onSecondaryContainer = OnPrimaryContainer,
            tertiary = InProgress,
            onTertiary = OnInProgress,
            tertiaryContainer = SurfaceHigh,
            onTertiaryContainer = InProgress,
            background = Background,
            onBackground = OnBackground,
            surface = Surface,
            onSurface = OnSurface,
            surfaceVariant = SurfaceVariant,
            onSurfaceVariant = OnSurfaceVariant,
            // En sombre, une surface surélevée (dialogue, barre du bas) s'éclaircit
            // en gris neutre plutôt que de se teinter d'accent : avec un accent
            // lumineux, la teinte donnait une dominante verdâtre aux dialogues.
            surfaceTint = OnSurface,
            inverseSurface = OnSurface,
            inverseOnSurface = Surface,
            error = Error,
            onError = OnError,
            errorContainer = SurfaceHigh,
            onErrorContainer = Error,
            outline = Outline,
            outlineVariant = OutlineVariant,
            scrim = Color.Black
        )
    } else {
        lightColorScheme(
            primary = Primary,
            onPrimary = OnPrimary,
            primaryContainer = PrimaryContainer,
            onPrimaryContainer = OnPrimaryContainer,
            inversePrimary = PrimaryContainer,
            secondary = Primary,
            onSecondary = OnPrimary,
            secondaryContainer = PrimaryContainer,
            onSecondaryContainer = OnPrimaryContainer,
            tertiary = InProgress,
            onTertiary = OnInProgress,
            tertiaryContainer = SurfaceHigh,
            onTertiaryContainer = InProgress,
            background = Background,
            onBackground = OnBackground,
            surface = Surface,
            onSurface = OnSurface,
            surfaceVariant = SurfaceVariant,
            onSurfaceVariant = OnSurfaceVariant,
            surfaceTint = Primary,
            inverseSurface = OnSurface,
            inverseOnSurface = Surface,
            error = Error,
            onError = OnError,
            errorContainer = SurfaceHigh,
            onErrorContainer = Error,
            outline = Outline,
            outlineVariant = OutlineVariant,
            scrim = Color.Black
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        DisposableEffect(darkTheme) {
            // Barres système transparentes : c'est le fond de l'écran qui passe
            // derrière (plus de bandeau coloré au-dessus de la barre de titre).
            // Le style suit le thème de l'app, pas celui du téléphone, pour que
            // les icônes de la barre d'état restent lisibles dans les deux cas.
            val transparent = android.graphics.Color.TRANSPARENT
            val style = if (darkTheme) {
                SystemBarStyle.dark(transparent)
            } else {
                SystemBarStyle.light(transparent, transparent)
            }
            (view.context as ComponentActivity).enableEdgeToEdge(
                statusBarStyle = style,
                navigationBarStyle = style
            )
            onDispose { }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
