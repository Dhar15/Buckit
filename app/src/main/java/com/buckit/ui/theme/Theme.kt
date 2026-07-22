package com.buckit.ui.theme

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// ─── Buckit color palette ────────────────────────────────────────────────────
// Dark background, muted green accents, clean whites

//private val BuckitGreen     = Color(0xFF2DD4BF)   // teal-green primary
//private val BuckitGreenDark = Color(0xFF0D9488)
//private val Background       = Color(0xFF0F172A)   // deep navy
//private val Surface          = Color(0xFF1E293B)
//private val SurfaceVariant   = Color(0xFF334155)
//private val OnSurface        = Color(0xFFF1F5F9)
//private val OnSurfaceVariant = Color(0xFF94A3B8)
//private val DebitRed         = Color(0xFFEF4444)
//private val CreditGreen      = Color(0xFF22C55E)

//private val DarkColorScheme = darkColorScheme(
//    primary          = BuckitGreen,
//    onPrimary        = Color(0xFF003731),
//    primaryContainer = BuckitGreenDark,
//    secondary        = Color(0xFF7C3AED),
//    background       = Background,
//    surface          = Surface,
//    surfaceVariant   = SurfaceVariant,
//    onBackground     = OnSurface,
//    onSurface        = OnSurface,
//    onSurfaceVariant = OnSurfaceVariant,
//    error            = DebitRed,
//    outline          = Color(0xFF475569)
//)

object BuckitTokens {
    // Surfaces
    val Ink         = Color(0xFF0A0A0F)   // near-black base
    val InkRaised   = Color(0xFF131318)   // card surface
    val InkHigher   = Color(0xFF1C1C24)   // elevated surface
    val InkBorder   = Color(0xFF242430)   // subtle border

    // Gold accent — single signature color
    val Gold        = Color(0xFFC9A96E)
    val GoldMuted   = Color(0xFF7A6540)
    val GoldDim     = Color(0xFF2A2218)   // gold tint on surface

    // Text
    val TextPrimary   = Color(0xFFF0EDE8)  // warm white
    val TextSecondary = Color(0xFF8A8790)  // muted
    val TextTertiary  = Color(0xFF4A4850)  // ghost

    // Semantic
    val Debit  = Color(0xFFE05C5C)
    val Credit = Color(0xFF4CAF7D)

    // Notification/Pending
    val Amber  = Color(0xFFE8A946)
}

private val BuckitColorScheme = darkColorScheme(
    primary            = BuckitTokens.Gold,
    onPrimary          = Color(0xFF1A1408),
    primaryContainer   = BuckitTokens.GoldDim,
    onPrimaryContainer = BuckitTokens.Gold,
    secondary          = BuckitTokens.TextSecondary,
    background         = BuckitTokens.Ink,
    surface            = BuckitTokens.InkRaised,
    surfaceVariant     = BuckitTokens.InkHigher,
    onBackground       = BuckitTokens.TextPrimary,
    onSurface          = BuckitTokens.TextPrimary,
    onSurfaceVariant   = BuckitTokens.TextSecondary,
    outline            = BuckitTokens.InkBorder,
    error              = BuckitTokens.Debit,
)

object BuckitColors {
    val debit  = BuckitTokens.Debit
    val credit = BuckitTokens.Credit
    val gold   = BuckitTokens.Gold
    val amber  = BuckitTokens.Amber
}

// Typography — tabular numerals for money, clean sans for labels
private val BuckitTypography = Typography(
    // Large balance display
    displayLarge = TextStyle(
        fontWeight = FontWeight.W300,
        fontSize = 48.sp,
        letterSpacing = (-1.5).sp
    ),
    displayMedium = TextStyle(
        fontWeight = FontWeight.W300,
        fontSize = 36.sp,
        letterSpacing = (-1).sp
    ),
    // Screen titles
    headlineLarge = TextStyle(
        fontWeight = FontWeight.W600,
        fontSize = 24.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontWeight = FontWeight.W500,
        fontSize = 20.sp,
        letterSpacing = (-0.3).sp
    ),
    // Wallet names, section headers
    titleLarge = TextStyle(
        fontWeight = FontWeight.W500,
        fontSize = 17.sp,
        letterSpacing = 0.sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.W500,
        fontSize = 15.sp,
        letterSpacing = 0.1.sp
    ),
    // Body
    bodyLarge = TextStyle(
        fontWeight = FontWeight.W400,
        fontSize = 16.sp,
        letterSpacing = 0.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.W400,
        fontSize = 14.sp,
        letterSpacing = 0.1.sp
    ),
    bodySmall = TextStyle(
        fontWeight = FontWeight.W400,
        fontSize = 12.sp,
        letterSpacing = 0.2.sp
    ),
    // All-caps overline labels
    labelLarge = TextStyle(
        fontWeight = FontWeight.W500,
        fontSize = 11.sp,
        letterSpacing = 1.2.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.W500,
        fontSize = 10.sp,
        letterSpacing = 1.4.sp
    ),
)

@Composable
fun BuckitTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BuckitColorScheme,
        typography = BuckitTypography,
        content = content
    )
}
