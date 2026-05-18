package eu.neondrift.schafkopf.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Muted sage-green palette — earthy, modern, low saturation
private val SageDeep   = Color(0xFF2D4438) // icon bg, dark anchors
private val SageDark   = Color(0xFF3B6350) // primary light
private val SageMid    = Color(0xFF8BB5A2) // primary dark
private val SageLight  = Color(0xFFBDD8CD) // primary container light
private val SageWash   = Color(0xFFF1F4F1) // background / surface light

// Warm amber — muted, not gold-yellow
private val AmberDeep  = Color(0xFF7A5C00)
private val AmberMid   = Color(0xFFBF9000)
private val AmberLight = Color(0xFFFFF0C8)

// Error
private val ErrorLight = Color(0xFFBA1A1A)
private val ErrorDark  = Color(0xFFFFB4AB)

private val LightColorScheme = lightColorScheme(
    primary = SageDark,
    onPrimary = Color.White,
    primaryContainer = SageLight,
    onPrimaryContainer = SageDeep,
    secondary = AmberMid,
    onSecondary = Color.White,
    secondaryContainer = AmberLight,
    onSecondaryContainer = AmberDeep,
    error = ErrorLight,
    onError = Color.White,
    // surface == background → TopAppBar/sheets blend with the page
    background = SageWash,
    onBackground = Color(0xFF191C1A),
    surface = SageWash,
    onSurface = Color(0xFF191C1A),
    surfaceVariant = Color(0xFFDBE5DF),
    onSurfaceVariant = Color(0xFF3F4944),
)

private val DarkColorScheme = darkColorScheme(
    primary = SageMid,
    onPrimary = Color(0xFF1A3829),
    primaryContainer = Color(0xFF274D3B),
    onPrimaryContainer = SageLight,
    secondary = Color(0xFFDDB84A),
    onSecondary = Color(0xFF3E2E00),
    secondaryContainer = Color(0xFF594500),
    onSecondaryContainer = AmberLight,
    error = ErrorDark,
    onError = Color(0xFF690005),
    background = Color(0xFF161D19),
    onBackground = Color(0xFFDDE5DF),
    surface = Color(0xFF161D19),
    onSurface = Color(0xFFDDE5DF),
    surfaceVariant = Color(0xFF1E2E28),
    onSurfaceVariant = Color(0xFFBBC9C2),
)

@Composable
fun SchafkopfTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        content = content,
    )
}
