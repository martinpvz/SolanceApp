package com.example.solanceapp.ui.theme

import androidx.compose.ui.graphics.Color

// ─────────────────────────────────────────────────────────────────
// Solance Redesign — Dark neo-brutalist + glassmorphism palette
// Inspired by Revolut, Apple Card, Cash App
// ─────────────────────────────────────────────────────────────────

// Backgrounds (OLED-friendly)
val SolBg          = Color(0xFF08090B)
val SolBgElev1     = Color(0xFF0E1013)
val SolSurface     = Color(0xFF15171C)
val SolSurfaceAlt  = Color(0xFF1C1F26)

// Lines / dividers
val SolLine        = Color(0x12FFFFFF) // ~7%
val SolLineStrong  = Color(0x24FFFFFF) // ~14%

// Text
val SolText        = Color(0xFFF3F4F6)
val SolTextDim     = Color(0xFF9CA3AF)
val SolTextFaint   = Color(0xFF525762)

// Vibrant accents
val SolLime        = Color(0xFFD4FF3A)
val SolLimeBright  = Color(0xFF7EFF00)
val SolMagenta     = Color(0xFFFF2E93)
val SolMagentaWarm = Color(0xFFFF5E3A)
val SolCyan        = Color(0xFF00E5FF)
val SolViolet      = Color(0xFF7C5CFF)
val SolEmerald     = Color(0xFF5CF08E)
val SolAmber       = Color(0xFFFFAA00)

// Status
val SolSuccess     = Color(0xFF5CF08E)
val SolWarn        = Color(0xFFFFAA00)
val SolDanger      = Color(0xFFFF4D6D)

val SolOnAccent    = Color(0xFF0A0A0B) // text on bright accents

// ─────────────────────────────────────────────────────────────────
// Legacy aliases — kept so existing screens compile during the
// phased redesign. Remove once every screen is migrated.
// ─────────────────────────────────────────────────────────────────
val Primary = SolLime
val PrimaryLight = SolLimeBright
val PrimaryDark = SolLime
val Secondary = SolCyan
val SecondaryLight = SolCyan
val SecondaryDark = SolCyan
val Background = SolBg
val Surface = SolSurface
val SurfaceVariant = SolSurfaceAlt
val OnPrimary = SolOnAccent
val OnSecondary = SolOnAccent
val OnBackground = SolText
val OnSurface = SolText
val OnSurfaceVariant = SolTextDim
val Success = SolSuccess
val Warning = SolWarn
val Error = SolDanger
val Info = SolCyan
val VisaBlue = SolCyan
val MastercardOrange = SolMagentaWarm
val AmexBlue = SolViolet
val Gray50 = SolSurface
val Gray100 = SolText
val Gray200 = Color(0xFFE8EAED)
val Gray300 = SolLineStrong
val Gray400 = SolTextDim
val Gray500 = Color(0xFF9AA0A6)
val Gray600 = SolTextFaint
val Gray700 = SolTextFaint
val Gray800 = SolSurfaceAlt
val Gray900 = SolBgElev1
