package com.dideat.app.ui.theme

import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.RamenDining
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.dideat.app.R
import com.dideat.app.domain.MealStatus
import com.dideat.app.domain.MealType
import com.dideat.app.domain.SugarLevel

// Warm saffron fallback palette, used below Android 12 (no dynamic color).
private val Light = lightColorScheme(
  primary = Color(0xFF8B5000), onPrimary = Color.White,
  primaryContainer = Color(0xFFFFDCBC), onPrimaryContainer = Color(0xFF2C1600),
  secondary = Color(0xFF735A42), onSecondary = Color.White,
  secondaryContainer = Color(0xFFFFDCBC), onSecondaryContainer = Color(0xFF291805),
  tertiary = Color(0xFF586339), onTertiary = Color.White,
  tertiaryContainer = Color(0xFFDCE8B4), onTertiaryContainer = Color(0xFF161F01),
  background = Color(0xFFFFF8F3), onBackground = Color(0xFF211A14),
  surface = Color(0xFFFFF8F3), onSurface = Color(0xFF211A14),
  surfaceVariant = Color(0xFFF2DFD1), onSurfaceVariant = Color(0xFF51443A),
  surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFFCF2EB),
  surfaceContainer = Color(0xFFF7ECE4), surfaceContainerHigh = Color(0xFFF1E6DF),
  surfaceContainerHighest = Color(0xFFEBE0D9),
  outline = Color(0xFF837468), outlineVariant = Color(0xFFD5C3B5),
)

private val Dark = darkColorScheme(
  primary = Color(0xFFFFB86C), onPrimary = Color(0xFF4A2800),
  primaryContainer = Color(0xFF6A3C00), onPrimaryContainer = Color(0xFFFFDCBC),
  secondary = Color(0xFFE1C1A4), onSecondary = Color(0xFF402C18),
  secondaryContainer = Color(0xFF59422C), onSecondaryContainer = Color(0xFFFFDCBC),
  tertiary = Color(0xFFC0CC9A), onTertiary = Color(0xFF2A340F),
  tertiaryContainer = Color(0xFF404B24), onTertiaryContainer = Color(0xFFDCE8B4),
  background = Color(0xFF19120C), onBackground = Color(0xFFEFE0D6),
  surface = Color(0xFF19120C), onSurface = Color(0xFFEFE0D6),
  surfaceVariant = Color(0xFF51443A), onSurfaceVariant = Color(0xFFD5C3B5),
  surfaceContainerLowest = Color(0xFF130D08), surfaceContainerLow = Color(0xFF211A14),
  surfaceContainer = Color(0xFF261E18), surfaceContainerHigh = Color(0xFF312822),
  surfaceContainerHighest = Color(0xFF3C332C),
  outline = Color(0xFF9E8E81), outlineVariant = Color(0xFF51443A),
)

/** Colours that mean the same thing everywhere, independent of the dynamic scheme. */
data class Palette(
  val breakfast: Color, val lunch: Color, val dinner: Color,
  val home: Color, val outside: Color, val skipped: Color, val notLogged: Color,
  val snack: Color, val sugarLow: Color, val sugarMedium: Color, val sugarHigh: Color,
)

private val LightPalette = Palette(
  breakfast = Color(0xFFF2A516), lunch = Color(0xFFE8702A), dinner = Color(0xFF5562C9),
  home = Color(0xFF3E9B4F), outside = Color(0xFFF0624D), skipped = Color(0xFF5E6B7A), notLogged = Color(0xFFE4DCD5),
  snack = Color(0xFFD9468F), sugarLow = Color(0xFF3E9B4F), sugarMedium = Color(0xFFE59A12), sugarHigh = Color(0xFFD8432F),
)

private val DarkPalette = Palette(
  breakfast = Color(0xFFFFC14D), lunch = Color(0xFFFF9459), dinner = Color(0xFF8C97F2),
  home = Color(0xFF6FCB7D), outside = Color(0xFFFF8A78), skipped = Color(0xFF93A1B2), notLogged = Color(0xFF3A322C),
  snack = Color(0xFFF27CB6), sugarLow = Color(0xFF6FCB7D), sugarMedium = Color(0xFFFFBF4D), sugarHigh = Color(0xFFFF7A66),
)

val LocalPalette = staticCompositionLocalOf { LightPalette }

/** True when the user turned animations off in system settings. */
val LocalReduceMotion = staticCompositionLocalOf { false }

val MealType.color: Color
  @Composable @ReadOnlyComposable get() = LocalPalette.current.let {
    when (this) {
      MealType.BREAKFAST -> it.breakfast
      MealType.LUNCH -> it.lunch
      MealType.DINNER -> it.dinner
    }
  }

val MealType.icon: ImageVector
  get() = when (this) {
    MealType.BREAKFAST -> Icons.Rounded.WbSunny
    MealType.LUNCH -> Icons.Rounded.RamenDining
    MealType.DINNER -> Icons.Rounded.Bedtime
  }

val MealStatus?.color: Color
  @Composable @ReadOnlyComposable get() = LocalPalette.current.let {
    when (this) {
      MealStatus.HOME -> it.home
      MealStatus.OUTSIDE -> it.outside
      MealStatus.SKIPPED -> it.skipped
      null -> it.notLogged
    }
  }

val SugarLevel.color: Color
  @Composable @ReadOnlyComposable get() = LocalPalette.current.let {
    when (this) {
      SugarLevel.LOW -> it.sugarLow
      SugarLevel.MEDIUM -> it.sugarMedium
      SugarLevel.HIGH -> it.sugarHigh
    }
  }

val MealStatus.icon: ImageVector
  get() = when (this) {
    MealStatus.HOME -> Icons.Rounded.Home
    MealStatus.OUTSIDE -> Icons.Rounded.Storefront
    MealStatus.SKIPPED -> Icons.Rounded.Block
  }

/** Text/icon colour that stays readable on top of [this] solid colour. */
fun Color.onColor(): Color =
  if (red * 0.299f + green * 0.587f + blue * 0.114f > 0.6f) Color(0xFF1F1A16) else Color.White

@OptIn(ExperimentalTextApi::class)
private fun outfit(weight: Int) = Font(
  R.font.outfit, FontWeight(weight),
  variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

val Outfit = FontFamily(outfit(400), outfit(500), outfit(600), outfit(700), outfit(800))

private val Base = Typography()
private val AppTypography = Typography(
  displayLarge = Base.displayLarge.copy(fontFamily = Outfit, fontWeight = FontWeight.SemiBold),
  displayMedium = Base.displayMedium.copy(fontFamily = Outfit, fontWeight = FontWeight.SemiBold),
  displaySmall = Base.displaySmall.copy(fontFamily = Outfit, fontWeight = FontWeight.SemiBold),
  headlineLarge = Base.headlineLarge.copy(fontFamily = Outfit, fontWeight = FontWeight.SemiBold),
  headlineMedium = Base.headlineMedium.copy(fontFamily = Outfit, fontWeight = FontWeight.SemiBold),
  headlineSmall = Base.headlineSmall.copy(fontFamily = Outfit, fontWeight = FontWeight.SemiBold),
  titleLarge = Base.titleLarge.copy(fontFamily = Outfit, fontWeight = FontWeight.SemiBold),
  titleMedium = Base.titleMedium.copy(fontFamily = Outfit, fontWeight = FontWeight.SemiBold),
  titleSmall = Base.titleSmall.copy(fontFamily = Outfit, fontWeight = FontWeight.Medium),
)

@Composable
fun DidIEatTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
  val context = LocalContext.current
  val scheme = when {
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    dark -> Dark
    else -> Light
  }
  val reduceMotion = remember(context) {
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
  }
  CompositionLocalProvider(
    LocalPalette provides if (dark) DarkPalette else LightPalette,
    LocalReduceMotion provides reduceMotion,
  ) {
    MaterialTheme(colorScheme = scheme, typography = AppTypography, content = content)
  }
}
