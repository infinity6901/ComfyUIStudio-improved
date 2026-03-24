package com.comfyui.studio.ui.theme

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// ── Color palette data class ──────────────────────────────────────────────────
data class AppColors(
    val Bg  : Color,
    val S1  : Color,
    val S2  : Color,
    val S3  : Color,
    val S4  : Color,
    val Ln  : Color,
    val Ln2 : Color,
    val Mu  : Color,
    val Di  : Color,
    val Tx  : Color,
    val Br  : Color,
    val Ac  : Color,
    val Ag  : Color,
    val Ao  : Color,
    val Ar  : Color,
    val Av  : Color,
    val Gac : Color,
)

// ── Dark palette ──────────────────────────────────────────────────────────────
val DarkAppColors = AppColors(
    Bg  = Color(0xFF07090F),
    S1  = Color(0xFF0C0F18),
    S2  = Color(0xFF111520),
    S3  = Color(0xFF161B28),
    S4  = Color(0xFF1C2233),
    Ln  = Color(0xFF202840),
    Ln2 = Color(0xFF283254),
    Mu  = Color(0xFF374870),
    Di  = Color(0xFF5A72A0),
    Tx  = Color(0xFFB8CCEC),
    Br  = Color(0xFFDDEAFF),
    Ac  = Color(0xFF5B8CFF),
    Ag  = Color(0xFF00E5B0),
    Ao  = Color(0xFFFF7B3D),
    Ar  = Color(0xFFFF4466),
    Av  = Color(0xFFB06AFF),
    Gac = Color(0x1F5B8CFF),
)

// ── Light palette ─────────────────────────────────────────────────────────────
val LightAppColors = AppColors(
    Bg  = Color(0xFFF0F4FF),
    S1  = Color(0xFFE8EDF8),
    S2  = Color(0xFFDDE4F5),
    S3  = Color(0xFFD2DAEF),
    S4  = Color(0xFFC8D1E8),
    Ln  = Color(0xFFB8C4DE),
    Ln2 = Color(0xFFA0B0D0),
    Mu  = Color(0xFF8090B8),
    Di  = Color(0xFF506090),
    Tx  = Color(0xFF2A3A60),
    Br  = Color(0xFF0A1A40),
    Ac  = Color(0xFF3A6AE0),
    Ag  = Color(0xFF00B890),
    Ao  = Color(0xFFE06020),
    Ar  = Color(0xFFD02040),
    Av  = Color(0xFF8040D0),
    Gac = Color(0x1F3A6AE0),
)

// ── CompositionLocal ──────────────────────────────────────────────────────────
val LocalAppColors = staticCompositionLocalOf { DarkAppColors }

// ── Material color schemes ────────────────────────────────────────────────────
private val DarkColorScheme = darkColorScheme(
    primary          = DarkAppColors.Ac,
    onPrimary        = DarkAppColors.Br,
    primaryContainer = DarkAppColors.Gac,
    secondary        = DarkAppColors.Av,
    tertiary         = DarkAppColors.Ag,
    error            = DarkAppColors.Ar,
    background       = DarkAppColors.Bg,
    onBackground     = DarkAppColors.Tx,
    surface          = DarkAppColors.S1,
    onSurface        = DarkAppColors.Tx,
    surfaceVariant   = DarkAppColors.S2,
    onSurfaceVariant = DarkAppColors.Di,
    outline          = DarkAppColors.Ln,
    outlineVariant   = DarkAppColors.Ln2,
)

private val LightColorScheme = lightColorScheme(
    primary          = LightAppColors.Ac,
    onPrimary        = LightAppColors.Br,
    primaryContainer = LightAppColors.Gac,
    secondary        = LightAppColors.Av,
    tertiary         = LightAppColors.Ag,
    error            = LightAppColors.Ar,
    background       = LightAppColors.Bg,
    onBackground     = LightAppColors.Tx,
    surface          = LightAppColors.S1,
    onSurface        = LightAppColors.Tx,
    surfaceVariant   = LightAppColors.S2,
    onSurfaceVariant = LightAppColors.Di,
    outline          = LightAppColors.Ln,
    outlineVariant   = LightAppColors.Ln2,
)

@Composable
fun ComfyTheme(dark: Boolean = true, content: @Composable () -> Unit) {
    val appColors = if (dark) DarkAppColors else LightAppColors
    CompositionLocalProvider(LocalAppColors provides appColors) {
        MaterialTheme(
            colorScheme = if (dark) DarkColorScheme else LightColorScheme,
            typography  = Typography(
                bodyMedium  = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal),
                bodySmall   = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Normal),
                labelSmall  = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp),
                titleMedium = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
            ),
            content = content,
        )
    }
}
