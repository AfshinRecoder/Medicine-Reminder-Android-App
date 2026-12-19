package com.example

import android.app.Application
import android.content.Intent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.example.domain.model.ThemeMode
import com.example.domain.model.UserSettings
import com.example.ui.components.LiquidGlassBackground
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.YadavarDarooTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SettingsScreenLinksRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `support us and atom group signature order and browser links work in light theme`() {
        verifySettingsFooterInTheme(ThemeMode.LIGHT)
    }

    @Test
    fun `support us and atom group signature order and browser links work in dark theme`() {
        verifySettingsFooterInTheme(ThemeMode.DARK)
    }

    private fun verifySettingsFooterInTheme(themeMode: ThemeMode) {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val shadowApp = Shadows.shadowOf(app)
        while (shadowApp.nextStartedActivity != null) {
            // Drain prior intents
        }

        composeTestRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                YadavarDarooTheme(themeMode = themeMode) {
                    LiquidGlassBackground {
                        SettingsScreen(
                            settings = UserSettings(themeMode = themeMode),
                            hasNotificationPermission = true,
                            canScheduleExactAlarms = true,
                            pendingRestoreSnapshot = null,
                            onUpdateReminderTime = { _, _ -> },
                            onToggleNotifications = {},
                            onOpenSmartReminderScreen = {},
                            onOpenNotificationSoundScreen = {},
                            onOpenAppearanceScreen = {},
                            onManageNotificationPermission = {},
                            onManageExactAlarmPermission = {},
                            onExportBackupToUri = {},
                            onShareBackup = {},
                            onInspectBackupFile = {},
                            onConfirmRestoreBackup = {},
                            onDismissRestorePreview = {},
                            onOpenResetScreen = {}
                        )
                    }
                }
            }
        }

        composeTestRule.waitForIdle()

        val listNode = composeTestRule.onNodeWithTag("settings_lazy_column")

        // Scroll to Support Us card and verify content
        listNode.performScrollToNode(hasTestTag("settings_support_us_card"))
        composeTestRule.waitForIdle()

        val supportNode = composeTestRule.onNodeWithTag("settings_support_us_card")
        composeTestRule.onNodeWithText("حمایت از ما").assertIsDisplayed()
        composeTestRule.onNodeWithText(
            "اگر از این برنامه استفاده می‌کنید و تجربه خوبی از آن دارید، خوشحال می‌شویم با حمایت خودتان به ادامه مسیر و توسعه بهتر برنامه کمک کنید. حمایت شما، هرچند کوچک، انگیزه بزرگی برای ماست تا با انرژی بیشتری امکانات جدید بسازیم و برنامه را بهتر کنیم. ❤️"
        ).assertIsDisplayed()
        supportNode.assertIsDisplayed()

        // Scroll to Designer Signature footer and verify replacement of legacy signature
        listNode.performScrollToNode(hasTestTag("settings_designer_signature"))
        composeTestRule.waitForIdle()

        val signatureNode = composeTestRule.onNodeWithTag("settings_designer_signature")
        composeTestRule.onNodeWithText("افشین").assertDoesNotExist()
        composeTestRule.onNodeWithText("طراحی شده توسط ").assertIsDisplayed()
        val signatureLink = composeTestRule.onNodeWithTag("settings_designer_signature_link")
        signatureLink.assertIsDisplayed()

        // Verify vertical order: Support Us section sits strictly above Designer Signature
        val supportBounds = supportNode.fetchSemanticsNode().boundsInRoot
        val signatureBounds = signatureNode.fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected support section (${supportBounds.bottom}) above signature (${signatureBounds.top})",
            supportBounds.bottom <= signatureBounds.top + 1f
        )

        // Click Support Us card -> opens coffeete link in browser
        listNode.performScrollToNode(hasTestTag("settings_support_us_card"))
        composeTestRule.waitForIdle()
        supportNode.performClick()
        composeTestRule.waitForIdle()

        val supportIntent = shadowApp.nextStartedActivity
        assertNotNull("Expected browser intent when clicking Support Us in $themeMode", supportIntent)
        assertEquals(Intent.ACTION_VIEW, supportIntent.action)
        assertEquals("https://www.coffeete.ir/AfshinRecoder", supportIntent.dataString)

        // Click "تیم برنامه‌نویسی اتم ATOM Group" -> opens atom.per24.ir in browser
        listNode.performScrollToNode(hasTestTag("settings_designer_signature"))
        composeTestRule.waitForIdle()
        signatureLink.performClick()
        composeTestRule.waitForIdle()

        val signatureIntent = shadowApp.nextStartedActivity
        assertNotNull("Expected browser intent when clicking ATOM Group signature in $themeMode", signatureIntent)
        assertEquals(Intent.ACTION_VIEW, signatureIntent.action)
        assertEquals("https://atom.per24.ir", signatureIntent.dataString)
    }
}
