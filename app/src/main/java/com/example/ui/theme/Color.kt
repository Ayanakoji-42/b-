package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// ============================================================================
// LIGHT MODE PALETTE — Warm Ivory, Soft Cream, Charcoal & Natural Sage
// ============================================================================
val LightMainBackground = Color(0xFFF5F4EF)        // Warm ivory
val LightSecondaryBackground = Color(0xFFEFEEE7)   // Soft cream
val LightCardBackground = Color(0xFFFAF9F5)        // Warm off-white
val LightPrimaryText = Color(0xFF292D2A)           // Deep charcoal
val LightSecondaryText = Color(0xFF858A84)         // Muted grey
val LightPrimaryGreen = Color(0xFF668C72)          // Natural sage
val LightSecondaryGreen = Color(0xFF789B80)        // Soft forest green
val LightSubtleGreenSurface = Color(0xFFE7EEE6)    // Pale sage
val LightBorder = Color(0xFFE4E2DA)                // Warm grey border
val LightSecondaryAccent = Color(0xFFBBA982)       // Muted champagne
val LightSecondaryAccentContainer = Color(0xFFF2ECE0)
val LightOnSecondaryAccentContainer = Color(0xFF3F3828)

// ============================================================================
// DARK MODE PALETTE — Deep Charcoal, Graphite, Soft Ivory & Natural Green
// ============================================================================
val DarkMainBackground = Color(0xFF191D1B)         // Deep charcoal
val DarkSecondaryBackground = Color(0xFF212623)    // Graphite
val DarkCardBackground = Color(0xFF272E2A)         // Muted charcoal
val DarkPrimaryText = Color(0xFFE9EAE4)            // Soft ivory
val DarkSecondaryText = Color(0xFFA1A9A1)          // Muted grey
val DarkPrimaryGreen = Color(0xFF8FB79A)           // Soft natural green
val DarkSecondaryGreen = Color(0xFF709A7B)         // Muted forest green
val DarkSubtleGreenSurface = Color(0xFF29382F)     // Deep muted green
val DarkBorder = Color(0xFF343B36)                 // Dark grey border
val DarkSecondaryAccent = Color(0xFFB5A47E)        // Muted bronze
val DarkSecondaryAccentContainer = Color(0xFF302C23)
val DarkOnSecondaryAccentContainer = Color(0xFFEAE2CF)

// ============================================================================
// GREEN CONSISTENCY SCALE (Maps, Progress Rings & Productivity Graphs)
// ============================================================================
// Light scale: subtle pale sage -> soft sage -> natural sage -> deeper forest sage
val GreenScaleLightEmpty = Color(0xFFECEAE2)       // Neutral unfilled cell/track
val GreenScaleLightLow = Color(0xFFCFE0D1)         // Lower activity
val GreenScaleLightMid = Color(0xFF93B69B)         // Moderate activity
val GreenScaleLightHigh = Color(0xFF5D8369)        // High / goal activity
val GreenScaleLightLine = Color(0xFF668C72)        // Graph line & active ring

// Dark scale: neutral graphite -> muted deep sage -> soft forest -> bright natural sage
val GreenScaleDarkEmpty = Color(0xFF2E3531)        // Neutral unfilled cell/track
val GreenScaleDarkLow = Color(0xFF364B3E)          // Lower activity
val GreenScaleDarkMid = Color(0xFF557D61)          // Moderate activity
val GreenScaleDarkHigh = Color(0xFF8FB79A)         // High / goal activity
val GreenScaleDarkLine = Color(0xFF8FB79A)         // Graph line & active ring

// Restrained distraction tone for phone usage breakdown (never neon)
val MutedDistractionLight = Color(0xFFB08475)
val MutedDistractionDark = Color(0xFFC29687)
