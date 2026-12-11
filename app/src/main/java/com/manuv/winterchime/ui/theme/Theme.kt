package com.manuv.winterchime.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.manuv.winterchime.data.ThemeMode

private val WinterDarkColorScheme = darkColorScheme(
    primary = Color(0xFFF4B896),         // Mulled Apricot
    onPrimary = Color(0xFF28160C),
    primaryContainer = Color(0xFF42291C),
    onPrimaryContainer = Color(0xFFFFDCC8),
    secondary = Color(0xFFA8C3A4),       // Soft Pine
    onSecondary = Color(0xFF142613),
    background = Color(0xFF000000),      // True OLED Black
    onBackground = Color(0xFFF5EFEA),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFF5EFEA),
    surfaceVariant = Color(0xFF161311),  // Warm Charcoal Card
    onSurfaceVariant = Color(0xFFB5A99F),
    outline = Color(0xFF2E2722),
    outlineVariant = Color(0xFF221D19)
)

private val WinterLightColorScheme = lightColorScheme(
    primary = Color(0xFFC97355),         // Spiced Cinnamon
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFF5D8C8),
    onPrimaryContainer = Color(0xFF3A1A0E),
    secondary = Color(0xFF6B8F71),       // Frosted Pine
    onSecondary = Color(0xFFFFFFFF),
    background = Color(0xFFFAF6F0),      // Warm Oat
    onBackground = Color(0xFF2C241E),
    surface = Color(0xFFFAF6F0),
    onSurface = Color(0xFF2C241E),
    surfaceVariant = Color(0xFFF1E9DE),  // Soft Linen Card
    onSurfaceVariant = Color(0xFF6E6259),
    outline = Color(0xFFDDD0C0),
    outlineVariant = Color(0xFFE7DDD0)
)

@Composable
fun WinterChimeTheme(
    themeMode: ThemeMode,
    useDynamicColor: Boolean,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val context = LocalContext.current
    val baseScheme = when {
        useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        isDark -> WinterDarkColorScheme
        else -> WinterLightColorScheme
    }

    // Keep true OLED black canvas in Dark mode even when Dynamic Color is enabled
    val colorScheme = if (isDark) {
        baseScheme.copy(
            background = Color(0xFF000000),
            surface = Color(0xFF000000)
        )
    } else {
        baseScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
