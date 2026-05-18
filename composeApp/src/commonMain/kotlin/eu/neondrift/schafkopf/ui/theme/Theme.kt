package eu.neondrift.schafkopf.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Primary: deep forest green (card table felt)
private val Green900 = Color(0xFF155724)
private val Green700 = Color(0xFF2E7D32)
private val Green400 = Color(0xFF66BB6A)
private val Green200 = Color(0xFFA5D6A7)
private val Green50  = Color(0xFFF2F7EE)

// Secondary: warm gold (Bavarian card suits)
private val Gold700 = Color(0xFFC09000)
private val Gold400 = Color(0xFFFFCA28)
private val Gold100 = Color(0xFFFFF8E1)

// Error
private val Red900 = Color(0xFFB71C1C)
private val Red200 = Color(0xFFEF9A9A)

private val LightColorScheme = lightColorScheme(
    primary = Green700,
    onPrimary = Color.White,
    primaryContainer = Green200,
    onPrimaryContainer = Green900,
    secondary = Gold700,
    onSecondary = Color.White,
    secondaryContainer = Gold100,
    onSecondaryContainer = Color(0xFF3E2723),
    error = Red900,
    onError = Color.White,
    // surface == background so TopAppBar/sheets blend with the page
    background = Green50,
    onBackground = Color(0xFF1C1B1F),
    surface = Green50,
    onSurface = Color(0xFF1C1B1F),
    surfaceVariant = Color(0xFFE2EFE0),
    onSurfaceVariant = Color(0xFF404943),
)

private val DarkColorScheme = darkColorScheme(
    primary = Green400,
    onPrimary = Green900,
    primaryContainer = Green700,
    onPrimaryContainer = Green200,
    secondary = Gold400,
    onSecondary = Color(0xFF3E2000),
    secondaryContainer = Color(0xFF5D4200),
    onSecondaryContainer = Gold100,
    error = Red200,
    onError = Color(0xFF7F0000),
    // surface == background so TopAppBar/sheets blend with the page
    background = Color(0xFF101F12),
    onBackground = Color(0xFFE2E8E0),
    surface = Color(0xFF101F12),
    onSurface = Color(0xFFE2E8E0),
    surfaceVariant = Color(0xFF253D27),
    onSurfaceVariant = Color(0xFFBDCBBB),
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
