package id.biz.litexly.lirih.app.core.theme

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.isSystemInDarkTheme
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
 * Extended semantic colors for Lirih's clean minimalist redesign:
 * crisp light canvas, 1px hairline borders, soft mint ambient wash,
 * and layered blue orb accent.
 */
@Immutable
data class LirihExtendedColors(
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val hairline: Color,
    val ambientMint: Color,
    val ambientBlue: Color,
    val orbDeep: Color,
    val orbMid: Color,
    val orbLight: Color,
    val cardMuted: Color,
)

val LocalLirihColors =
    staticCompositionLocalOf {
        LirihExtendedColors(
            success = Color(0xFF1E7E4C),
            onSuccess = Color(0xFFFFFFFF),
            successContainer = Color(0xFFE7F6EC),
            onSuccessContainer = Color(0xFF0A3820),
            hairline = Color(0xFFE8E9EE),
            ambientMint = Color(0xFFEBF7EC),
            ambientBlue = Color(0xFFEDF3FF),
            orbDeep = Color(0xFF1E6BF1),
            orbMid = Color(0xFF4796FF),
            orbLight = Color(0xFFAAD2FF),
            cardMuted = Color(0xFFF6F7F9),
        )
    }

val LirihLightColorScheme =
    lightColorScheme(
        primary = Color(0xFF18191C),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFEEF4FF),
        onPrimaryContainer = Color(0xFF0F3B8F),
        secondary = Color(0xFF2F7CF6),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFEAF2FF),
        onSecondaryContainer = Color(0xFF103E8C),
        tertiary = Color(0xFF8A5416),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFFFF3E4),
        onTertiaryContainer = Color(0xFF4E2D06),
        error = Color(0xFFD12D2D),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFFECEC),
        onErrorContainer = Color(0xFF6B1111),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF151618),
        onSurfaceVariant = Color(0xFF6C6E75),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF9FAFB),
        surfaceContainer = Color(0xFFF4F5F7),
        surfaceContainerHigh = Color(0xFFECEEF2),
        surfaceContainerHighest = Color(0xFFE2E5EB),
        outline = Color(0xFFD4D6DC),
        outlineVariant = Color(0xFFE8E9EE),
        inverseSurface = Color(0xFF1C1D21),
        inverseOnSurface = Color(0xFFF5F6F8),
        inversePrimary = Color(0xFF8AB8FF),
    )

val LirihDarkColorScheme =
    darkColorScheme(
        primary = Color(0xFFF3F4F6),
        onPrimary = Color(0xFF111214),
        primaryContainer = Color(0xFF1B2B49),
        onPrimaryContainer = Color(0xFFCDE0FF),
        secondary = Color(0xFF63A1FF),
        onSecondary = Color(0xFF082452),
        secondaryContainer = Color(0xFF18315A),
        onSecondaryContainer = Color(0xFFD6E6FF),
        tertiary = Color(0xFFFFC88A),
        onTertiary = Color(0xFF4A2B04),
        tertiaryContainer = Color(0xFF3E2912),
        onTertiaryContainer = Color(0xFFFFE1BF),
        error = Color(0xFFFF8F8F),
        onError = Color(0xFF560A0A),
        errorContainer = Color(0xFF4A1818),
        onErrorContainer = Color(0xFFFFD8D8),
        surface = Color(0xFF101114),
        onSurface = Color(0xFFF1F2F4),
        onSurfaceVariant = Color(0xFF9C9FA8),
        surfaceContainerLowest = Color(0xFF0B0C0E),
        surfaceContainerLow = Color(0xFF15171B),
        surfaceContainer = Color(0xFF1B1D22),
        surfaceContainerHigh = Color(0xFF23262D),
        surfaceContainerHighest = Color(0xFF2C3038),
        outline = Color(0xFF3B404A),
        outlineVariant = Color(0xFF282B33),
        inverseSurface = Color(0xFFF1F2F4),
        inverseOnSurface = Color(0xFF151618),
        inversePrimary = Color(0xFF2F7CF6),
    )

private val LightExtendedColors =
    LirihExtendedColors(
        success = Color(0xFF1E7E4C),
        onSuccess = Color(0xFFFFFFFF),
        successContainer = Color(0xFFE7F6EC),
        onSuccessContainer = Color(0xFF0A3820),
        hairline = Color(0xFFE8E9EE),
        ambientMint = Color(0xFFEBF7EC),
        ambientBlue = Color(0xFFEDF3FF),
        orbDeep = Color(0xFF1E6BF1),
        orbMid = Color(0xFF4796FF),
        orbLight = Color(0xFFAAD2FF),
        cardMuted = Color(0xFFF6F7F9),
    )

private val DarkExtendedColors =
    LirihExtendedColors(
        success = Color(0xFF6CD49B),
        onSuccess = Color(0xFF00391D),
        successContainer = Color(0xFF133322),
        onSuccessContainer = Color(0xFFA9F2C2),
        hairline = Color(0xFF282B33),
        ambientMint = Color(0xFF132219),
        ambientBlue = Color(0xFF131D2E),
        orbDeep = Color(0xFF1B64E6),
        orbMid = Color(0xFF4A99FF),
        orbLight = Color(0xFF9AC8FF),
        cardMuted = Color(0xFF181A1F),
    )

/** Crisp rounded shape scale matching the redesign reference. */
val LirihShapes =
    Shapes(
        extraSmall = RoundedCornerShape(6.dp),
        small = RoundedCornerShape(10.dp),
        medium = RoundedCornerShape(16.dp),
        large = RoundedCornerShape(22.dp),
        extraLarge = RoundedCornerShape(30.dp),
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
        displayLarge =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Bold,
                fontSize = 48.sp,
                letterSpacing = (-1.2).sp,
            ),
        displayMedium =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Bold,
                fontSize = 38.sp,
                letterSpacing = (-0.8).sp,
            ),
        displaySmall =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Bold,
                fontSize = 32.sp,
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
                fontSize = 24.sp,
                letterSpacing = (-0.3).sp,
            ),
        headlineSmall =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 20.sp,
                letterSpacing = (-0.2).sp,
            ),
        titleLarge =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 18.sp,
            ),
        titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
        titleSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 13.sp),
        bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
        bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 19.sp),
        bodySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
        labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
        labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 12.sp),
        labelSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 11.sp),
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
    darkTheme: Boolean = isSystemInDarkTheme(),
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
