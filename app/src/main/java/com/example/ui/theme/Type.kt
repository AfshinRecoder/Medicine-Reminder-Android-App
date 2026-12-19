package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.AppFontFamily

val VazirmatnFontFamily = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_semibold, FontWeight.SemiBold),
    Font(R.font.vazirmatn_bold, FontWeight.Bold)
)

val IranYekanFontFamily = FontFamily(
    Font(R.font.iranyekan_regular, FontWeight.Normal),
    Font(R.font.iranyekan_medium, FontWeight.Medium),
    Font(R.font.iranyekan_bold, FontWeight.SemiBold),
    Font(R.font.iranyekan_bold, FontWeight.Bold)
)

val LalezarFontFamily = FontFamily(
    Font(R.font.lalezar, FontWeight.Normal),
    Font(R.font.lalezar, FontWeight.Medium),
    Font(R.font.lalezar, FontWeight.SemiBold),
    Font(R.font.lalezar, FontWeight.Bold)
)

val TitrFontFamily = FontFamily(
    Font(R.font.titr_bold, FontWeight.Normal),
    Font(R.font.titr_bold, FontWeight.Medium),
    Font(R.font.titr_bold, FontWeight.SemiBold),
    Font(R.font.titr_bold, FontWeight.Bold)
)

val KoodakFontFamily = FontFamily(
    Font(R.font.koodak_bold, FontWeight.Normal),
    Font(R.font.koodak_bold, FontWeight.Medium),
    Font(R.font.koodak_bold, FontWeight.SemiBold),
    Font(R.font.koodak_bold, FontWeight.Bold)
)

val OrdibeheshtFontFamily = FontFamily(
    Font(R.font.ordibehesht_regular, FontWeight.Normal),
    Font(R.font.ordibehesht_regular, FontWeight.Medium),
    Font(R.font.ordibehesht_regular, FontWeight.SemiBold),
    Font(R.font.ordibehesht_regular, FontWeight.Bold)
)

fun composeFontFamilyFor(appFont: AppFontFamily): FontFamily = when (appFont) {
    AppFontFamily.IRAN_YEKAN -> IranYekanFontFamily
    AppFontFamily.VAZIRMATN -> VazirmatnFontFamily
    AppFontFamily.LALEZAR -> LalezarFontFamily
    AppFontFamily.TITR -> TitrFontFamily
    AppFontFamily.KOODAK -> KoodakFontFamily
    AppFontFamily.ORDIBEHESHT -> OrdibeheshtFontFamily
}

fun appTypographyFor(appFont: AppFontFamily): Typography {
    val fontFamily = composeFontFamilyFor(appFont)
    return Typography(
        displayLarge = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 40.sp,
            lineHeight = 48.sp,
            textDirection = TextDirection.Rtl
        ),
        displayMedium = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 36.sp,
            lineHeight = 44.sp,
            textDirection = TextDirection.Rtl
        ),
        displaySmall = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 32.sp,
            lineHeight = 40.sp,
            textDirection = TextDirection.Rtl
        ),
        headlineLarge = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 28.sp,
            lineHeight = 36.sp,
            textDirection = TextDirection.Rtl
        ),
        headlineMedium = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 24.sp,
            lineHeight = 34.sp,
            textDirection = TextDirection.Rtl
        ),
        headlineSmall = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 21.sp,
            lineHeight = 30.sp,
            textDirection = TextDirection.Rtl
        ),
        titleLarge = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 19.sp,
            lineHeight = 28.sp,
            textDirection = TextDirection.Rtl
        ),
        titleMedium = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            lineHeight = 24.sp,
            textDirection = TextDirection.Rtl
        ),
        titleSmall = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp,
            lineHeight = 22.sp,
            textDirection = TextDirection.Rtl
        ),
        bodyLarge = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 15.sp,
            lineHeight = 24.sp,
            textDirection = TextDirection.Rtl
        ),
        bodyMedium = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            lineHeight = 21.sp,
            textDirection = TextDirection.Rtl
        ),
        bodySmall = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 12.5.sp,
            lineHeight = 19.sp,
            textDirection = TextDirection.Rtl
        ),
        labelLarge = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            textDirection = TextDirection.Rtl
        ),
        labelMedium = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.5.sp,
            lineHeight = 17.sp,
            textDirection = TextDirection.Rtl
        ),
        labelSmall = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 11.5.sp,
            lineHeight = 16.sp,
            textDirection = TextDirection.Rtl
        )
    )
}

@Immutable
data class AppCalendarTypography(
    val monthTitle: TextStyle,
    val weekdayHeader: TextStyle,
    val dayNumber: TextStyle,
    val dayNumberSelected: TextStyle,
    val dayCountBadge: TextStyle,
    val legendLabel: TextStyle
)

fun calendarTypographyFor(appFont: AppFontFamily): AppCalendarTypography {
    val fontFamily = composeFontFamilyFor(appFont)
    return AppCalendarTypography(
        monthTitle = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            lineHeight = 28.sp,
            textDirection = TextDirection.Rtl
        ),
        weekdayHeader = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.5.sp,
            lineHeight = 18.sp,
            textDirection = TextDirection.Rtl
        ),
        dayNumber = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 16.5.sp,
            lineHeight = 20.sp,
            textDirection = TextDirection.Rtl
        ),
        dayNumberSelected = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp,
            lineHeight = 20.sp,
            textDirection = TextDirection.Rtl
        ),
        dayCountBadge = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 11.5.sp,
            lineHeight = 13.sp,
            textDirection = TextDirection.Rtl
        ),
        legendLabel = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            textDirection = TextDirection.Rtl
        )
    )
}

val AppTypography: Typography = appTypographyFor(AppFontFamily.VAZIRMATN)
val CalendarTypography: AppCalendarTypography = calendarTypographyFor(AppFontFamily.VAZIRMATN)
