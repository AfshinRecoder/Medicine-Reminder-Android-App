package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.AppFontFamily
import com.example.domain.model.ThemeMode
import com.example.domain.model.UserSettings
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassDivider
import com.example.ui.components.GlassTopHeader
import com.example.ui.theme.composeFontFamilyFor

val SelectableAppFonts: List<AppFontFamily> = listOf(
    AppFontFamily.VAZIRMATN,
    AppFontFamily.IRAN_YEKAN,
    AppFontFamily.LALEZAR,
    AppFontFamily.TITR,
    AppFontFamily.KOODAK
)

@Composable
fun AppearanceScreen(
    settings: UserSettings,
    onBack: () -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectAppFont: (AppFontFamily) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    Column(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        GlassTopHeader(
            title = "ظاهر برنامه و فونت",
            subtitle = "شخصی‌سازی تم دیداری و قلم نمایش",
            leadingAction = {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("appearance_screen_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "بازگشت به تنظیمات"
                    )
                }
            }
        )

        Box(
            modifier = Modifier
                .fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 48.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Section 1: Theme Settings (Light & Dark Only)
                item {
                    AppearanceSectionHeader(title = "تنظیمات تم برنامه")
                    Spacer(modifier = Modifier.height(8.dp))
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        AppearanceThemeRow(
                            title = "تم روشن (شیشه آسمانی — پیش‌فرض)",
                            selected = settings.themeMode == ThemeMode.LIGHT,
                            icon = Icons.Rounded.LightMode,
                            onClick = { onSelectThemeMode(ThemeMode.LIGHT) },
                            testTag = "appearance_theme_light"
                        )
                        GlassDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        AppearanceThemeRow(
                            title = "تم تاریک (شیشه شبانه)",
                            selected = settings.themeMode == ThemeMode.DARK,
                            icon = Icons.Rounded.DarkMode,
                            onClick = { onSelectThemeMode(ThemeMode.DARK) },
                            testTag = "appearance_theme_dark"
                        )
                    }
                }

                // Section 2: Font Selection (IranYekan default + Vazirmatn, Lalezar, Titr, Koodak)
                item {
                    AppearanceSectionHeader(title = "انتخاب فونت برنامه")
                    Spacer(modifier = Modifier.height(8.dp))
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        SelectableAppFonts.forEachIndexed { index, fontOption ->
                            if (index > 0) {
                                GlassDivider(modifier = Modifier.padding(horizontal = 16.dp))
                            }
                            AppearanceFontOptionRow(
                                fontOption = fontOption,
                                selected = settings.appFont == fontOption,
                                onClick = { onSelectAppFont(fontOption) }
                            )
                        }

                        GlassDivider(modifier = Modifier.padding(horizontal = 16.dp))

                        AppearanceFontLivePreview(appFont = settings.appFont)
                    }
                }
            }
        }
    }
}

@Composable
private fun AppearanceSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 4.dp)
    )
}

@Composable
private fun AppearanceThemeRow(
    title: String,
    selected: Boolean,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        RadioButton(
            selected = selected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(
                selectedColor = MaterialTheme.colorScheme.primary,
                unselectedColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        )
    }
}

@Composable
private fun AppearanceFontOptionRow(
    fontOption: AppFontFamily,
    selected: Boolean,
    onClick: () -> Unit
) {
    val previewFamily = remember(fontOption) { composeFontFamilyFor(fontOption) }
    val titleText = if (fontOption == AppFontFamily.VAZIRMATN) {
        "${fontOption.persianLabel} (پیش‌فرض)"
    } else {
        fontOption.persianLabel
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("appearance_font_${fontOption.name.lowercase()}"),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = Icons.Rounded.FontDownload,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = titleText,
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = previewFamily),
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = fontOption.description,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = previewFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "نمونه: یادآور مصرف دارو • ۱۲:۳۰ • ۱۴۰۵",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = previewFamily),
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                )
            }
        }
        RadioButton(
            selected = selected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(
                selectedColor = MaterialTheme.colorScheme.primary,
                unselectedColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        )
    }
}

@Composable
private fun AppearanceFontLivePreview(appFont: AppFontFamily) {
    val effectiveFont = if (appFont in SelectableAppFonts) appFont else AppFontFamily.VAZIRMATN
    val previewFamily = remember(effectiveFont) { composeFontFamilyFor(effectiveFont) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f))
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                shape = RoundedCornerShape(18.dp)
            )
            .padding(14.dp)
            .testTag("appearance_font_live_preview")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "پیش‌نمایش زنده فونت (${effectiveFont.persianLabel})",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = previewFamily),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "۱۲:۳۰",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = previewFamily),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = "یادآور مصرف قرص ویتامین D و مراقبت روزانه",
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = previewFamily),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "شنبه ۲۱ آذر ۱۴۰۵ • تعداد ۱۲ عدد • کد 123456",
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = previewFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
