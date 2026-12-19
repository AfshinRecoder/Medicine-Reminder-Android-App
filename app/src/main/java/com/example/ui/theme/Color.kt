package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// ==================== Light Liquid Glass Sky-Blue Palette ====================
val SkyPrimaryLight = Color(0xFF0284C7)
val OnSkyPrimaryLight = Color(0xFFFFFFFF)
val SkyContainerLight = Color(0xFFD8F0FE)
val OnSkyContainerLight = Color(0xFF06324E)

val AquaSecondaryLight = Color(0xFF0D9488)
val OnAquaSecondaryLight = Color(0xFFFFFFFF)
val AquaContainerLight = Color(0xFFCCFBF1)
val OnAquaContainerLight = Color(0xFF04433E)

val AmberTertiaryLight = Color(0xFFD97706)
val OnAmberTertiaryLight = Color(0xFFFFFFFF)
val AmberContainerLight = Color(0xFFFEF3C7)
val OnAmberContainerLight = Color(0xFF451A03)

val ErrorLight = Color(0xFFDC2626)
val OnErrorLight = Color(0xFFFFFFFF)
val ErrorContainerLight = Color(0xFFFEE2E2)
val OnErrorContainerLight = Color(0xFF7F1D1D)

val BackgroundLight = Color(0xFFEDF6FF)
val OnBackgroundLight = Color(0xFF0B1F36)
val SurfaceLight = Color(0xFFF7FBFF)
val OnSurfaceLight = Color(0xFF0B1F36)
val SurfaceVariantLight = Color(0xFFDCEEFB)
val OnSurfaceVariantLight = Color(0xFF33506E)
val SurfaceContainerLowestLight = Color(0xFFFFFFFF)
val SurfaceContainerLowLight = Color(0xFFF2F8FF)
val SurfaceContainerLight = Color(0xFFE9F4FE)
val SurfaceContainerHighLight = Color(0xFFE0EFFD)
val SurfaceContainerHighestLight = Color(0xFFD6E9FB)
val OutlineLight = Color(0xFF5D80A3)
val OutlineVariantLight = Color(0xFFBAE0FA)
val InverseSurfaceLight = Color(0xFF0E2542)
val InverseOnSurfaceLight = Color(0xFFF1F7FF)

// ==================== Dark Liquid Glass Deep-Navy + Sky-Blue Palette ====================
val SkyPrimaryDark = Color(0xFF38BDF8)
val OnSkyPrimaryDark = Color(0xFF04263D)
val SkyContainerDark = Color(0xFF0E4B72)
val OnSkyContainerDark = Color(0xFFE0F2FE)

val AquaSecondaryDark = Color(0xFF2DD4BF)
val OnAquaSecondaryDark = Color(0xFF02342F)
val AquaContainerDark = Color(0xFF0F5C56)
val OnAquaContainerDark = Color(0xFFD1FAE5)

val AmberTertiaryDark = Color(0xFFFBBF24)
val OnAmberTertiaryDark = Color(0xFF451A03)
val AmberContainerDark = Color(0xFF6E350B)
val OnAmberContainerDark = Color(0xFFFEF3C7)

val ErrorDark = Color(0xFFFCA5A5)
val OnErrorDark = Color(0xFF5F0A0A)
val ErrorContainerDark = Color(0xFF691822)
val OnErrorContainerDark = Color(0xFFFFE4E6)

val BackgroundDark = Color(0xFF050E1C)
val OnBackgroundDark = Color(0xFFF1F7FF)
val SurfaceDark = Color(0xFF0B1C33)
val OnSurfaceDark = Color(0xFFF1F7FF)
val SurfaceVariantDark = Color(0xFF152E4E)
val OnSurfaceVariantDark = Color(0xFFC2D7EE)
val SurfaceContainerLowestDark = Color(0xFF040B16)
val SurfaceContainerLowDark = Color(0xFF0A192E)
val SurfaceContainerDark = Color(0xFF0F223D)
val SurfaceContainerHighDark = Color(0xFF152C4D)
val SurfaceContainerHighestDark = Color(0xFF1C375E)
val OutlineDark = Color(0xFF7B9FC4)
val OutlineVariantDark = Color(0xFF2B4E78)
val InverseSurfaceDark = Color(0xFFE7F3FF)
val InverseOnSurfaceDark = Color(0xFF081A33)

// ==================== Centralized Glass & Semantic Design Tokens ====================
@Immutable
data class AppGlassColors(
    val bgTop: Color,
    val bgMid: Color,
    val bgBottom: Color,
    val blobTop: Color,
    val blobMid: Color,
    val blobBottom: Color,
    val cardFillTop: Color,
    val cardFillBottom: Color,
    val cardBorderTop: Color,
    val cardBorderBottom: Color,
    val cardShadow: Color,
    val heroStart: Color,
    val heroMid: Color,
    val heroEnd: Color,
    val heroBorderTop: Color,
    val heroBorderBottom: Color,
    val heroSheen: Color,
    val heroShadow: Color,
    val onHero: Color,
    val onHeroMuted: Color,
    val heroPillBg: Color,
    val heroPillBorder: Color,
    val heroTrack: Color,
    val dialogSurface: Color,
    val dialogBorderTop: Color,
    val dialogBorderBottom: Color,
    val sheetSurface: Color,
    val topBarSurface: Color,
    val topBarBorder: Color,
    val navBarFillTop: Color,
    val navBarFillBottom: Color,
    val navBarBorderTop: Color,
    val navBarBorderBottom: Color,
    val navBarShadow: Color,
    val railSurface: Color,
    val divider: Color,
    val roseHeart: Color,
    val resetGradientEnd: Color,
    val eventMedColor: Color,
    val eventMedContainer: Color,
    val eventDoctorColor: Color,
    val eventDoctorContainer: Color,
    val eventLabColor: Color,
    val eventLabContainer: Color,
    val eventVaccineColor: Color,
    val eventVaccineContainer: Color,
    val eventPharmacyColor: Color,
    val eventPharmacyContainer: Color,
    val eventLaserColor: Color,
    val eventLaserContainer: Color,
    val eventFacialColor: Color,
    val eventFacialContainer: Color,
    val eventOtherColor: Color,
    val eventOtherContainer: Color
)

val LightGlassColors = AppGlassColors(
    bgTop = Color(0xFFE7F3FF),
    bgMid = Color(0xFFF3F9FF),
    bgBottom = Color(0xFFE3F2FE),
    blobTop = Color(0xFF7DD3FC).copy(alpha = 0.45f),
    blobMid = Color(0xFFBAE6FD).copy(alpha = 0.50f),
    blobBottom = Color(0xFF99F6E4).copy(alpha = 0.30f),
    cardFillTop = Color.White.copy(alpha = 0.86f),
    cardFillBottom = Color(0xFFF1F8FF).copy(alpha = 0.78f),
    cardBorderTop = Color.White.copy(alpha = 0.96f),
    cardBorderBottom = Color(0xFF7DD3FC).copy(alpha = 0.42f),
    cardShadow = Color(0xFF0284C7).copy(alpha = 0.12f),
    heroStart = Color(0xFF0284C7).copy(alpha = 0.94f),
    heroMid = Color(0xFF0EA5E9).copy(alpha = 0.88f),
    heroEnd = Color(0xFF0D9488).copy(alpha = 0.82f),
    heroBorderTop = Color.White.copy(alpha = 0.75f),
    heroBorderBottom = Color.White.copy(alpha = 0.14f),
    heroSheen = Color.White.copy(alpha = 0.24f),
    heroShadow = Color(0xFF0284C7).copy(alpha = 0.30f),
    onHero = Color.White,
    onHeroMuted = Color.White.copy(alpha = 0.90f),
    heroPillBg = Color.White.copy(alpha = 0.18f),
    heroPillBorder = Color.White.copy(alpha = 0.28f),
    heroTrack = Color.White.copy(alpha = 0.26f),
    dialogSurface = Color(0xFFF6FBFF).copy(alpha = 0.98f),
    dialogBorderTop = Color.White,
    dialogBorderBottom = Color(0xFFBAE6FD),
    sheetSurface = Color(0xFFF3F9FF),
    topBarSurface = Color.White.copy(alpha = 0.78f),
    topBarBorder = Color(0xFFBAE6FD).copy(alpha = 0.85f),
    navBarFillTop = Color.White.copy(alpha = 0.92f),
    navBarFillBottom = Color(0xFFEBF6FF).copy(alpha = 0.90f),
    navBarBorderTop = Color.White,
    navBarBorderBottom = Color(0xFF7DD3FC).copy(alpha = 0.55f),
    navBarShadow = Color(0xFF0284C7).copy(alpha = 0.18f),
    railSurface = Color.White.copy(alpha = 0.82f),
    divider = Color(0xFF93C5FD).copy(alpha = 0.45f),
    roseHeart = Color(0xFFF43F5E),
    resetGradientEnd = Color(0xFFE11D48),
    eventMedColor = Color(0xFF059669),
    eventMedContainer = Color(0xFFD1FAE5),
    eventDoctorColor = Color(0xFF2563EB),
    eventDoctorContainer = Color(0xFFDBEAFE),
    eventLabColor = Color(0xFF7C3AED),
    eventLabContainer = Color(0xFFEDE9FE),
    eventVaccineColor = Color(0xFFEA580C),
    eventVaccineContainer = Color(0xFFFFEDD5),
    eventPharmacyColor = Color(0xFF475569),
    eventPharmacyContainer = Color(0xFFE2E8F0),
    eventLaserColor = Color(0xFFE11D48),
    eventLaserContainer = Color(0xFFFFE4E6),
    eventFacialColor = Color(0xFF0891B2),
    eventFacialContainer = Color(0xFFCFFAFE),
    eventOtherColor = Color(0xFFDB2777),
    eventOtherContainer = Color(0xFFFCE7F3)
)

val DarkGlassColors = AppGlassColors(
    bgTop = Color(0xFF040C18),
    bgMid = Color(0xFF081A33),
    bgBottom = Color(0xFF061326),
    blobTop = Color(0xFF0284C7).copy(alpha = 0.28f),
    blobMid = Color(0xFF0EA5E9).copy(alpha = 0.18f),
    blobBottom = Color(0xFF14B8A6).copy(alpha = 0.14f),
    cardFillTop = Color(0xFF132D4F).copy(alpha = 0.78f),
    cardFillBottom = Color(0xFF0B1D36).copy(alpha = 0.74f),
    cardBorderTop = Color(0xFF7DD3FC).copy(alpha = 0.36f),
    cardBorderBottom = Color(0xFF38BDF8).copy(alpha = 0.12f),
    cardShadow = Color.Black.copy(alpha = 0.38f),
    heroStart = Color(0xFF0C4A6E).copy(alpha = 0.90f),
    heroMid = Color(0xFF075985).copy(alpha = 0.86f),
    heroEnd = Color(0xFF0F766E).copy(alpha = 0.76f),
    heroBorderTop = Color.White.copy(alpha = 0.42f),
    heroBorderBottom = Color.White.copy(alpha = 0.12f),
    heroSheen = Color.White.copy(alpha = 0.14f),
    heroShadow = Color(0xFF0284C7).copy(alpha = 0.25f),
    onHero = Color.White,
    onHeroMuted = Color.White.copy(alpha = 0.90f),
    heroPillBg = Color.White.copy(alpha = 0.16f),
    heroPillBorder = Color.White.copy(alpha = 0.26f),
    heroTrack = Color.White.copy(alpha = 0.24f),
    dialogSurface = Color(0xFF0C1E35).copy(alpha = 0.97f),
    dialogBorderTop = Color(0xFF38BDF8).copy(alpha = 0.44f),
    dialogBorderBottom = Color(0xFF38BDF8).copy(alpha = 0.14f),
    sheetSurface = Color(0xFF0B1C33),
    topBarSurface = Color(0xFF0A1B33).copy(alpha = 0.78f),
    topBarBorder = Color(0xFF38BDF8).copy(alpha = 0.26f),
    navBarFillTop = Color(0xFF102746).copy(alpha = 0.90f),
    navBarFillBottom = Color(0xFF0A1B33).copy(alpha = 0.94f),
    navBarBorderTop = Color(0xFF7DD3FC).copy(alpha = 0.38f),
    navBarBorderBottom = Color(0xFF38BDF8).copy(alpha = 0.14f),
    navBarShadow = Color.Black.copy(alpha = 0.45f),
    railSurface = Color(0xFF0A1B33).copy(alpha = 0.82f),
    divider = Color(0xFF38BDF8).copy(alpha = 0.22f),
    roseHeart = Color(0xFFFB7185),
    resetGradientEnd = Color(0xFFE11D48),
    eventMedColor = Color(0xFF34D399),
    eventMedContainer = Color(0xFF064E3B),
    eventDoctorColor = Color(0xFF60A5FA),
    eventDoctorContainer = Color(0xFF1E3A8A),
    eventLabColor = Color(0xFFA78BFA),
    eventLabContainer = Color(0xFF4C1D95),
    eventVaccineColor = Color(0xFFFB923C),
    eventVaccineContainer = Color(0xFF7C2D12),
    eventPharmacyColor = Color(0xFFCBD5E1),
    eventPharmacyContainer = Color(0xFF334155),
    eventLaserColor = Color(0xFFFB7185),
    eventLaserContainer = Color(0xFF881337),
    eventFacialColor = Color(0xFF22D3EE),
    eventFacialContainer = Color(0xFF164E63),
    eventOtherColor = Color(0xFFF472B6),
    eventOtherContainer = Color(0xFF831843)
)
