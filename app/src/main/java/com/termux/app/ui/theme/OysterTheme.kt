package com.termux.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.googlefonts.Font
import androidx.compose.ui.text.googlefonts.GoogleFont
import com.termux.R

/**
 * Oyster Material You theme.
 *
 * On Android 12+ everything follows the wallpaper-based dynamic palette.
 * Below that we fall back to a hand-tuned Google-blue scheme so the app
 * still reads as "Google" instead of the default M3 purple.
 */

private val OysterLightColors = lightColorScheme(
    primary = Color(0xFF0B57D0),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD3E3FD),
    onPrimaryContainer = Color(0xFF041E49),
    secondary = Color(0xFF4A5A75),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD8E3F8),
    onSecondaryContainer = Color(0xFF0E1B30),
    tertiary = Color(0xFF146C2E),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFC4EED0),
    onTertiaryContainer = Color(0xFF072711),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    background = Color(0xFFF9F9FF),
    onBackground = Color(0xFF191C20),
    surface = Color(0xFFF9F9FF),
    onSurface = Color(0xFF191C20),
    surfaceVariant = Color(0xFFE0E2EC),
    onSurfaceVariant = Color(0xFF44474E),
    surfaceTint = Color(0xFF0B57D0),
    inverseSurface = Color(0xFF2E3035),
    inverseOnSurface = Color(0xFFF0F0F7),
    inversePrimary = Color(0xFFA8C7FA),
    outline = Color(0xFF74777F),
    outlineVariant = Color(0xFFC4C6D0),
    scrim = Color(0xFF000000),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF3F3FA),
    surfaceContainer = Color(0xFFEDEDF4),
    surfaceContainerHigh = Color(0xFFE7E8EE),
    surfaceContainerHighest = Color(0xFFE1E2E9),
)

private val OysterDarkColors = darkColorScheme(
    primary = Color(0xFFA8C7FA),
    onPrimary = Color(0xFF062E6F),
    primaryContainer = Color(0xFF0842A0),
    onPrimaryContainer = Color(0xFFD3E3FD),
    secondary = Color(0xFFBBC7DB),
    onSecondary = Color(0xFF253140),
    secondaryContainer = Color(0xFF3B4858),
    onSecondaryContainer = Color(0xFFD8E3F8),
    tertiary = Color(0xFF8ED49B),
    onTertiary = Color(0xFF0D3A1B),
    tertiaryContainer = Color(0xFF1D522B),
    onTertiaryContainer = Color(0xFFC4EED0),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
    background = Color(0xFF111318),
    onBackground = Color(0xFFE1E2E9),
    surface = Color(0xFF111318),
    onSurface = Color(0xFFE1E2E9),
    surfaceVariant = Color(0xFF44474E),
    onSurfaceVariant = Color(0xFFC4C6D0),
    surfaceTint = Color(0xFFA8C7FA),
    inverseSurface = Color(0xFFE1E2E9),
    inverseOnSurface = Color(0xFF2E3035),
    inversePrimary = Color(0xFF0B57D0),
    outline = Color(0xFF8E9099),
    outlineVariant = Color(0xFF44474E),
    scrim = Color(0xFF000000),
    surfaceContainerLowest = Color(0xFF0C0E13),
    surfaceContainerLow = Color(0xFF191C20),
    surfaceContainer = Color(0xFF1D2024),
    surfaceContainerHigh = Color(0xFF282A2F),
    surfaceContainerHighest = Color(0xFF33353A),
)

private val googleFontProvider = GoogleFont.Provider(
    providerAuthority = "com.google.android.gms.fonts",
    providerPackage = "com.google.android.gms",
    certificates = R.array.com_google_android_gms_fonts_certs,
)

/** Google Sans Flex via downloadable fonts; falls back to the system font if unavailable. */
private val GoogleSans = FontFamily(
    Font(
        googleFont = GoogleFont("Google Sans Flex"),
        fontProvider = googleFontProvider,
        weight = FontWeight.Normal,
    ),
)

private val baseTypography = Typography()

val OysterTypography: Typography = baseTypography.run {
    copy(
        displayLarge = displayLarge.copy(fontFamily = GoogleSans),
        displayMedium = displayMedium.copy(fontFamily = GoogleSans),
        displaySmall = displaySmall.copy(fontFamily = GoogleSans),
        headlineLarge = headlineLarge.copy(fontFamily = GoogleSans),
        headlineMedium = headlineMedium.copy(fontFamily = GoogleSans),
        headlineSmall = headlineSmall.copy(fontFamily = GoogleSans),
        titleLarge = titleLarge.copy(fontFamily = GoogleSans),
        titleMedium = titleMedium.copy(fontFamily = GoogleSans),
        titleSmall = titleSmall.copy(fontFamily = GoogleSans),
        bodyLarge = bodyLarge.copy(fontFamily = GoogleSans),
        bodyMedium = bodyMedium.copy(fontFamily = GoogleSans),
        bodySmall = bodySmall.copy(fontFamily = GoogleSans),
        labelLarge = labelLarge.copy(fontFamily = GoogleSans),
        labelMedium = labelMedium.copy(fontFamily = GoogleSans),
        labelSmall = labelSmall.copy(fontFamily = GoogleSans),
    )
}

@Composable
fun OysterTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colors = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        darkTheme -> OysterDarkColors
        else -> OysterLightColors
    }
    MaterialTheme(
        colorScheme = colors,
        typography = OysterTypography,
        content = content,
    )
}
