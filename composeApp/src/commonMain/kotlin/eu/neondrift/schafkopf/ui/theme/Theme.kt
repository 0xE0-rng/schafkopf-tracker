package eu.neondrift.schafkopf.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val SchafkopfGreen = Color(0xFF2E7D32)
private val SchafkopfGreenLight = Color(0xFF4CAF50)
private val SchafkopfGreenDark = Color(0xFF1B5E20)
private val SchafkopfRed = Color(0xFFB71C1C)
private val SchafkopfGold = Color(0xFFF9A825)

private val LightColorScheme = lightColorScheme(
    primary = SchafkopfGreen,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFA5D6A7),
    onPrimaryContainer = Color(0xFF1B5E20),
    secondary = SchafkopfGold,
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFFFFF9C4),
    onSecondaryContainer = Color(0xFF3E2723),
    error = SchafkopfRed,
    onError = Color.White,
    background = Color(0xFFF9FBE7),
    onBackground = Color(0xFF1C1B1F),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1C1B1F),
    surfaceVariant = Color(0xFFE8F5E9),
    onSurfaceVariant = Color(0xFF49454F),
)

private val DarkColorScheme = darkColorScheme(
    primary = SchafkopfGreenLight,
    onPrimary = Color(0xFF1B5E20),
    primaryContainer = SchafkopfGreenDark,
    onPrimaryContainer = Color(0xFFC8E6C9),
    secondary = SchafkopfGold,
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFF5D4037),
    onSecondaryContainer = Color(0xFFFFF9C4),
    error = Color(0xFFEF9A9A),
    onError = Color(0xFF7F0000),
    background = Color(0xFF1A1C1E),
    onBackground = Color(0xFFE2E2E6),
    surface = Color(0xFF1A1C1E),
    onSurface = Color(0xFFE2E2E6),
    surfaceVariant = Color(0xFF2D3129),
    onSurfaceVariant = Color(0xFFC5C9BD),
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
