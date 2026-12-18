package com.fitpulse.planner.ui.theme

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fitpulse.planner.data.ThemeBackgroundStore
import com.fitpulse.planner.model.ThemeMode
import com.fitpulse.planner.model.ThemePalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

val ProteinColor = Color(0xFFE65B75)
val CarbsColor = Color(0xFF4B7BE5)
val FatColor = Color(0xFFE6A23C)
val WaterColor = Color(0xFF24A6C9)
val BurnColor = Color(0xFFF07C3C)
val SuccessColor = Color(0xFF18A477)

val LocalHasCustomBackground = staticCompositionLocalOf { false }
val LocalIsDarkTheme = staticCompositionLocalOf { false }

private fun paletteLight(
    primary: Color,
    onPrimary: Color,
    primaryContainer: Color,
    onPrimaryContainer: Color,
    secondary: Color,
    secondaryContainer: Color,
    onSecondaryContainer: Color,
    background: Color,
    surface: Color,
    surfaceVariant: Color,
    onSurfaceVariant: Color,
    outline: Color,
) = lightColorScheme(
    primary = primary,
    onPrimary = onPrimary,
    primaryContainer = primaryContainer,
    onPrimaryContainer = onPrimaryContainer,
    secondary = secondary,
    onSecondary = Color.White,
    secondaryContainer = secondaryContainer,
    onSecondaryContainer = onSecondaryContainer,
    tertiary = Color(0xFFC16812),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE8C7),
    onTertiaryContainer = Color(0xFF5A3300),
    background = background,
    onBackground = Color(0xFF17211E),
    surface = surface,
    onSurface = Color(0xFF17211E),
    surfaceVariant = surfaceVariant,
    onSurfaceVariant = onSurfaceVariant,
    outline = outline,
    outlineVariant = surfaceVariant,
    error = Color(0xFFC83B4B),
    onError = Color.White,
    errorContainer = Color(0xFFFFDADF),
    onErrorContainer = Color(0xFF5A0A19),
)

private fun paletteDark(
    primary: Color,
    onPrimary: Color,
    primaryContainer: Color,
    onPrimaryContainer: Color,
    secondary: Color,
    secondaryContainer: Color,
    onSecondaryContainer: Color,
    background: Color,
    surface: Color,
    surfaceVariant: Color,
    onSurfaceVariant: Color,
    outline: Color,
) = darkColorScheme(
    primary = primary,
    onPrimary = onPrimary,
    primaryContainer = primaryContainer,
    onPrimaryContainer = onPrimaryContainer,
    secondary = secondary,
    onSecondary = Color(0xFF082A60),
    secondaryContainer = secondaryContainer,
    onSecondaryContainer = onSecondaryContainer,
    tertiary = Color(0xFFF4B35F),
    onTertiary = Color(0xFF472A00),
    tertiaryContainer = Color(0xFF624000),
    onTertiaryContainer = Color(0xFFFFDDB3),
    background = background,
    onBackground = Color(0xFFE1E9E5),
    surface = surface,
    onSurface = Color(0xFFE1E9E5),
    surfaceVariant = surfaceVariant,
    onSurfaceVariant = onSurfaceVariant,
    outline = outline,
    outlineVariant = surfaceVariant,
    error = Color(0xFFFF8996),
    onError = Color(0xFF680016),
    errorContainer = Color(0xFF921C2E),
    onErrorContainer = Color(0xFFFFDADF),
)

internal fun lightColorsFor(palette: ThemePalette) = when (palette) {
    ThemePalette.JADE -> paletteLight(Color(0xFF0E8A70), Color.White, Color(0xFFD5F2E7), Color(0xFF063D31), Color(0xFF3B6FE0), Color(0xFFDDE7FF), Color(0xFF163367), Color(0xFFF4F7F5), Color.White, Color(0xFFEAF0ED), Color(0xFF5D6C66), Color(0xFF87958F))
    ThemePalette.MINT -> paletteLight(Color(0xFF27836D), Color.White, Color(0xFFD1F0E4), Color(0xFF0B4034), Color(0xFF497A98), Color(0xFFDCECF6), Color(0xFF183D52), Color(0xFFF3F8F5), Color.White, Color(0xFFE7F1EC), Color(0xFF53665F), Color(0xFF7F918A))
    ThemePalette.SKY -> paletteLight(Color(0xFF176B9A), Color.White, Color(0xFFD4EAF7), Color(0xFF07344D), Color(0xFF4C6AC5), Color(0xFFDEE4FF), Color(0xFF1D2D67), Color(0xFFF2F7FA), Color.White, Color(0xFFE7F0F5), Color(0xFF526571), Color(0xFF80919B))
    ThemePalette.INDIGO -> paletteLight(Color(0xFF4855B8), Color.White, Color(0xFFE0E4FF), Color(0xFF171D61), Color(0xFF7156B4), Color(0xFFECE3FA), Color(0xFF37215E), Color(0xFFF5F5FB), Color.White, Color(0xFFE9EAF3), Color(0xFF5B6073), Color(0xFF888C9F))
    ThemePalette.LAVENDER -> paletteLight(Color(0xFF7A4DA3), Color.White, Color(0xFFEFDEF9), Color(0xFF3B1958), Color(0xFF4E76B8), Color(0xFFDDE8FA), Color(0xFF183354), Color(0xFFF8F4FB), Color.White, Color(0xFFEEE7F2), Color(0xFF675C6E), Color(0xFF93869B))
    ThemePalette.SAKURA -> paletteLight(Color(0xFFB34B71), Color.White, Color(0xFFFBDDE8), Color(0xFF56182F), Color(0xFF6A70B5), Color(0xFFE6E5FA), Color(0xFF2C2D61), Color(0xFFFBF4F7), Color.White, Color(0xFFF3E7EC), Color(0xFF705D65), Color(0xFF9E8791))
    ThemePalette.CRIMSON -> paletteLight(Color(0xFFB53644), Color.White, Color(0xFFFFDCDC), Color(0xFF5D0C18), Color(0xFF3E6D9D), Color(0xFFD9E8F8), Color(0xFF173751), Color(0xFFFAF4F4), Color.White, Color(0xFFF1E8E8), Color(0xFF6F5C5C), Color(0xFF9C8585))
    ThemePalette.SUNSET -> paletteLight(Color(0xFFB75A1C), Color.White, Color(0xFFFFE2C8), Color(0xFF582700), Color(0xFF84702B), Color(0xFFF3EBC8), Color(0xFF3F3507), Color(0xFFFBF6F1), Color.White, Color(0xFFF2EBE3), Color(0xFF6E6258), Color(0xFF9A8D82))
    ThemePalette.CHARCOAL -> paletteLight(Color(0xFF303B40), Color.White, Color(0xFFDDE5E8), Color(0xFF10191D), Color(0xFF526D7C), Color(0xFFDCE8EF), Color(0xFF19323F), Color(0xFFF2F4F5), Color.White, Color(0xFFE8ECEE), Color(0xFF566267), Color(0xFF849095))
}

internal fun darkColorsFor(palette: ThemePalette) = when (palette) {
    ThemePalette.JADE -> paletteDark(Color(0xFF48C9A8), Color(0xFF002D23), Color(0xFF165444), Color(0xFFC1F4E5), Color(0xFF8FB0FF), Color(0xFF24447C), Color(0xFFD9E3FF), Color(0xFF0D1311), Color(0xFF151E1B), Color(0xFF202C28), Color(0xFFB4C2BC), Color(0xFF84928C))
    ThemePalette.MINT -> paletteDark(Color(0xFF73D4B7), Color(0xFF00382C), Color(0xFF155544), Color(0xFFC4F4E4), Color(0xFF9ABDD4), Color(0xFF29495C), Color(0xFFD7EAF4), Color(0xFF0D1412), Color(0xFF141F1B), Color(0xFF1F2D27), Color(0xFFB4C5BD), Color(0xFF84968E))
    ThemePalette.SKY -> paletteDark(Color(0xFF6DB8E3), Color(0xFF00344F), Color(0xFF134D6B), Color(0xFFC9E8FA), Color(0xFFA5B5FF), Color(0xFF343F83), Color(0xFFE0E3FF), Color(0xFF0C1216), Color(0xFF141B20), Color(0xFF1F2930), Color(0xFFB5C4CD), Color(0xFF85949D))
    ThemePalette.INDIGO -> paletteDark(Color(0xFF9DA8FF), Color(0xFF121A6A), Color(0xFF323B91), Color(0xFFE0E3FF), Color(0xFFD2B3F4), Color(0xFF503C6C), Color(0xFFF1E1FF), Color(0xFF0F1018), Color(0xFF171923), Color(0xFF232534), Color(0xFFC1C2D5), Color(0xFF8F91A6))
    ThemePalette.LAVENDER -> paletteDark(Color(0xFFCFA6EF), Color(0xFF3D1D5C), Color(0xFF583575), Color(0xFFF0DEFF), Color(0xFF9CBDF3), Color(0xFF304C72), Color(0xFFD9E8FF), Color(0xFF131017), Color(0xFF1C1720), Color(0xFF2A232F), Color(0xFFC9BED0), Color(0xFF96899F))
    ThemePalette.SAKURA -> paletteDark(Color(0xFFF19AB9), Color(0xFF5B1530), Color(0xFF7A2A48), Color(0xFFFFDCE8), Color(0xFFB9B8FF), Color(0xFF403F82), Color(0xFFE3E2FF), Color(0xFF161114), Color(0xFF20191D), Color(0xFF30252A), Color(0xFFD8C2CA), Color(0xFFA28D95))
    ThemePalette.CRIMSON -> paletteDark(Color(0xFFF58D98), Color(0xFF5F0B18), Color(0xFF7E2230), Color(0xFFFFDADA), Color(0xFF9EC4EE), Color(0xFF2E4F70), Color(0xFFD7E8FF), Color(0xFF160F10), Color(0xFF201618), Color(0xFF312326), Color(0xFFD7C3C5), Color(0xFFA28E91))
    ThemePalette.SUNSET -> paletteDark(Color(0xFFF4A15F), Color(0xFF4E2600), Color(0xFF6B3A11), Color(0xFFFFE0C3), Color(0xFFD8C779), Color(0xFF514A23), Color(0xFFF2E9C4), Color(0xFF16120E), Color(0xFF201A15), Color(0xFF30271F), Color(0xFFD4C6B8), Color(0xFF9F9286))
    ThemePalette.CHARCOAL -> paletteDark(Color(0xFFB8C9D1), Color(0xFF1D2B31), Color(0xFF34444C), Color(0xFFDCE8ED), Color(0xFF8FB6CA), Color(0xFF294A5B), Color(0xFFD7EAF4), Color(0xFF0C1012), Color(0xFF14191C), Color(0xFF20282C), Color(0xFFB9C4C9), Color(0xFF879399))
}

private val AppTypography = Typography(
    displaySmall = TextStyle(fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontSize = 27.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
    headlineSmall = TextStyle(fontSize = 22.sp, lineHeight = 29.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontSize = 19.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 23.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 21.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 18.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun FitPulseTheme(
    mode: ThemeMode,
    palette: ThemePalette = ThemePalette.JADE,
    content: @Composable () -> Unit,
) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    CompositionLocalProvider(LocalIsDarkTheme provides dark) {
        MaterialTheme(
            colorScheme = if (dark) darkColorsFor(palette) else lightColorsFor(palette),
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}

@Composable
fun FitPulseThemeBackground(
    version: String,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    var image by remember(version) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(version) {
        image = withContext(Dispatchers.IO) {
            if (version.isBlank()) return@withContext null
            val file = ThemeBackgroundStore.file(context)
            if (!file.isFile) return@withContext null
            runCatching { BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() }.getOrNull()
        }
    }
    val dark = LocalIsDarkTheme.current
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        image?.let { bitmap ->
            Image(
                bitmap = bitmap,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
            Box(
                Modifier.fillMaxSize().background(
                    if (dark) Color.Black.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.72f),
                ),
            )
        }
        CompositionLocalProvider(LocalHasCustomBackground provides (image != null)) {
            content()
        }
    }
}

val ThemeMode.iconLabel: String
    get() = when (this) {
        ThemeMode.SYSTEM -> "跟随系统"
        ThemeMode.LIGHT -> "浅色"
        ThemeMode.DARK -> "深色"
    }

val ThemePalette.label: String
    get() = when (this) {
        ThemePalette.JADE -> "默认青绿"
        ThemePalette.MINT -> "薄荷绿"
        ThemePalette.SKY -> "晴空蓝"
        ThemePalette.INDIGO -> "靛蓝"
        ThemePalette.LAVENDER -> "丁香紫"
        ThemePalette.SAKURA -> "樱花粉"
        ThemePalette.CRIMSON -> "经典红"
        ThemePalette.SUNSET -> "暖阳橙"
        ThemePalette.CHARCOAL -> "酷炫黑"
    }
