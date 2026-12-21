package id.biz.litexly.lirih.app.core.theme

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Extended semantic brand colors derived directly from `assets/brand/tokens.json` (v0.1.0).
 * Pairs the official Lirih violet identity with the minimalist ambient layout.
 */
@Immutable
data class LirihExtendedColors(
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val hairline: Color,
    val ambientLavender: Color,
    val ambientMint: Color,
    val orbDeep: Color,
    val orbMid: Color,
    val orbLight: Color,
    val cardMuted: Color,
)

val LocalLirihColors =
    staticCompositionLocalOf {
        LirihExtendedColors(
            success = Color(0xFF1E6A3F),
            onSuccess = Color(0xFFFFFFFF),
            successContainer = Color(0xFFA9F2C2),
            onSuccessContainer = Color(0xFF00210F),
            hairline = Color(0xFFE6E0E9),
            ambientLavender = Color(0xFFE7DEFF),
            ambientMint = Color(0xFFE4F8EA),
            orbDeep = Color(0xFF4520AC),
            orbMid = Color(0xFF5B3CC4),
            orbLight = Color(0xFFCDBDFF),
            cardMuted = Color(0xFFF7F1FA),
        )
    }

/** Official light color scheme from `assets/brand/tokens.json`. */
val LirihLightColorScheme =
    lightColorScheme(
        primary = Color(0xFF5B3CC4),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFE7DEFF),
        onPrimaryContainer = Color(0xFF1C0062),
        secondary = Color(0xFF5F5C71),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFE5DFF9),
        onSecondaryContainer = Color(0xFF1B192C),
        tertiary = Color(0xFF9A4523),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFFFDBCF),
        onTertiaryContainer = Color(0xFF380D00),
        error = Color(0xFFBA1A1A),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF410002),
        surface = Color(0xFFFDF8FF),
        onSurface = Color(0xFF1C1B20),
        onSurfaceVariant = Color(0xFF48454F),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF7F1FA),
        surfaceContainer = Color(0xFFF1ECF4),
        surfaceContainerHigh = Color(0xFFEBE6EE),
        surfaceContainerHighest = Color(0xFFE6E0E9),
        outline = Color(0xFF79757F),
        outlineVariant = Color(0xFFCAC4CF),
        inverseSurface = Color(0xFF313036),
        inverseOnSurface = Color(0xFFF4EFF7),
        inversePrimary = Color(0xFFCDBDFF),
    )

/** Official dark color scheme from `assets/brand/tokens.json`. */
val LirihDarkColorScheme =
    darkColorScheme(
        primary = Color(0xFFCDBDFF),
        onPrimary = Color(0xFF320099),
        primaryContainer = Color(0xFF4520AC),
        onPrimaryContainer = Color(0xFFE7DEFF),
        secondary = Color(0xFFC8C3DC),
        onSecondary = Color(0xFF302E41),
        secondaryContainer = Color(0xFF474459),
        onSecondaryContainer = Color(0xFFE5DFF9),
        tertiary = Color(0xFFFFB59B),
        onTertiary = Color(0xFF5C1A01),
        tertiaryContainer = Color(0xFF7B2E0E),
        onTertiaryContainer = Color(0xFFFFDBCF),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
        surface = Color(0xFF141218),
        onSurface = Color(0xFFE6E0E9),
        onSurfaceVariant = Color(0xFFCAC4CF),
        surfaceContainerLowest = Color(0xFF0F0D13),
        surfaceContainerLow = Color(0xFF1D1B20),
        surfaceContainer = Color(0xFF211F26),
        surfaceContainerHigh = Color(0xFF2B2930),
        surfaceContainerHighest = Color(0xFF36343B),
        outline = Color(0xFF938F99),
        outlineVariant = Color(0xFF48454F),
        inverseSurface = Color(0xFFE6E0E9),
        inverseOnSurface = Color(0xFF313036),
        inversePrimary = Color(0xFF5B3CC4),
    )

private val LightExtendedColors =
    LirihExtendedColors(
        success = Color(0xFF1E6A3F),
        onSuccess = Color(0xFFFFFFFF),
        successContainer = Color(0xFFA9F2C2),
        onSuccessContainer = Color(0xFF00210F),
        hairline = Color(0xFFE6E0E9),
        ambientLavender = Color(0xFFE7DEFF),
        ambientMint = Color(0xFFE4F8EA),
        orbDeep = Color(0xFF4520AC),
        orbMid = Color(0xFF5B3CC4),
        orbLight = Color(0xFFCDBDFF),
        cardMuted = Color(0xFFF7F1FA),
    )

private val DarkExtendedColors =
    LirihExtendedColors(
        success = Color(0xFF8DD5A6),
        onSuccess = Color(0xFF00391D),
        successContainer = Color(0xFF00522C),
        onSuccessContainer = Color(0xFFA9F2C2),
        hairline = Color(0xFF36343B),
        ambientLavender = Color(0xFF2A195E),
        ambientMint = Color(0xFF122C1D),
        orbDeep = Color(0xFF320099),
        orbMid = Color(0xFF5B3CC4),
        orbLight = Color(0xFFCDBDFF),
        cardMuted = Color(0xFF1D1B20),
    )

/** Material 3 Expressive shape scale from `assets/brand/tokens.json`. */
val LirihShapes =
    Shapes(
        extraSmall = RoundedCornerShape(4.dp),
        small = RoundedCornerShape(8.dp),
        medium = RoundedCornerShape(12.dp),
        large = RoundedCornerShape(20.dp),
        extraLarge = RoundedCornerShape(28.dp),
    )

/** Material 3 Expressive motion spring tokens from `assets/brand/tokens.json`. */
object LirihMotion {
    fun <T> spatialFast(): SpringSpec<T> = spring(dampingRatio = 0.9f, stiffness = 1400f)

    fun <T> spatialDefault(): SpringSpec<T> = spring(dampingRatio = 0.8f, stiffness = 700f)

    fun <T> spatialSlow(): SpringSpec<T> = spring(dampingRatio = 0.8f, stiffness = 300f)

    fun <T> effectsDefault(): SpringSpec<T> = spring(dampingRatio = 1.0f, stiffness = 1600f)
}

val LirihTypography =
    Typography(
        displayLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.ExtraBold, fontSize = 57.sp),
        displayMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.ExtraBold, fontSize = 45.sp),
        displaySmall =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 36.sp,
                letterSpacing = (-0.6).sp,
            ),
        headlineLarge =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Bold,
                fontSize = 30.sp,
                letterSpacing = (-0.5).sp,
                lineHeight = 36.sp,
            ),
        headlineMedium =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Bold,
                fontSize = 26.sp,
                letterSpacing = (-0.3).sp,
            ),
        headlineSmall =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 22.sp,
                letterSpacing = (-0.2).sp,
            ),
        titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 20.sp),
        titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
        titleSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
        bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
        bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
        bodySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
        labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
        labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 12.sp),
        labelSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 11.sp),
    )

/** Monospace text style for 6-digit SAS, 24-word Recovery Key, and device fingerprints. */
val LirihMonoTextStyle =
    TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        letterSpacing = 0.8.sp,
    )

@Composable
fun LirihTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) LirihDarkColorScheme else LirihLightColorScheme
    val extended = if (darkTheme) DarkExtendedColors else LightExtendedColors
    CompositionLocalProvider(LocalLirihColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            shapes = LirihShapes,
            typography = LirihTypography,
            content = content,
        )
    }
}
