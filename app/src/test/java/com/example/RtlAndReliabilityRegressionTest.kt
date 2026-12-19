package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.res.Configuration
import android.os.Looper
import android.view.View
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.DialogWindowProvider
import androidx.test.core.app.ApplicationProvider
import com.example.domain.jalali.JalaliDate
import com.example.domain.jalali.formatPersianTime
import com.example.domain.model.AppFontFamily
import com.example.domain.model.ThemeMode
import com.example.domain.model.UserSettings
import com.example.reminder.NotificationHelper
import com.example.reminder.NotificationSoundManager
import com.example.ui.MainViewModel
import com.example.ui.components.EventTypePickerBottomSheet
import com.example.ui.components.HourlyMedicationFormDialog
import com.example.ui.components.JalaliDatePickerDialog
import com.example.ui.components.MedicationFormDialog
import com.example.ui.components.RtlDialog
import com.example.ui.screens.MedicationsScreen
import com.example.ui.theme.YadavarDarooTheme
import com.example.util.RtlLocaleHelper
import com.example.util.SettingsStartupSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RtlAndReliabilityRegressionTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `RtlDialog enforces RTL direction on composition and window from frame zero`() {
        var firstCompositionLayoutDirection: LayoutDirection? = null
        var capturedView: android.view.View? = null

        composeTestRule.setContent {
            // Deliberately do NOT wrap outer host in LocalLayoutDirection; YadavarDarooTheme + RtlDialog must handle it
            YadavarDarooTheme(themeMode = ThemeMode.LIGHT, appFont = AppFontFamily.VAZIRMATN) {
                RtlDialog(onDismissRequest = {}) {
                    val view = LocalView.current
                    val dir = LocalLayoutDirection.current
                    if (firstCompositionLayoutDirection == null) {
                        capturedView = view
                        firstCompositionLayoutDirection = dir
                    }
                    SideEffect {
                        assertEquals(LayoutDirection.Rtl, dir)
                    }
                }
            }
        }

        composeTestRule.waitForIdle()
        assertEquals(LayoutDirection.Rtl, firstCompositionLayoutDirection)
        assertEquals(View.LAYOUT_DIRECTION_RTL, capturedView?.layoutDirection)
        assertEquals(View.TEXT_DIRECTION_RTL, capturedView?.textDirection)
        val dialogWindow = (capturedView?.parent as? DialogWindowProvider)?.window
        if (dialogWindow != null) {
            assertEquals(View.LAYOUT_DIRECTION_RTL, dialogWindow.decorView.layoutDirection)
            assertEquals(View.TEXT_DIRECTION_RTL, dialogWindow.decorView.textDirection)
        }
    }

    @Test
    fun `add medication flow and dialogs render RTL immediately from first frame`() {
        var screenFirstLayoutDirection: LayoutDirection? = null

        composeTestRule.setContent {
            YadavarDarooTheme(themeMode = ThemeMode.LIGHT, appFont = AppFontFamily.VAZIRMATN) {
                if (screenFirstLayoutDirection == null) {
                    screenFirstLayoutDirection = LocalLayoutDirection.current
                }
                MedicationsScreen(
                    medications = emptyList(),
                    hourlyMedications = emptyList(),
                    todayEpochDay = 20_000L,
                    onAddMedication = { _, _, _, _, _, _ -> },
                    onUpdateMedication = { _, _, _, _, _, _, _, _ -> },
                    onToggleActive = {},
                    onDeleteMedication = {},
                    onAddHourlyMedication = { _, _, _, _, _, _ -> },
                    onUpdateHourlyMedication = { _, _, _, _, _, _, _, _ -> },
                    onToggleHourlyActive = {},
                    onDeleteHourlyMedication = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        assertEquals(LayoutDirection.Rtl, screenFirstLayoutDirection)

        // Open Add Medication flow -> Type selection -> Daily form -> Date Picker
        composeTestRule.onNodeWithTag("add_new_medication_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("انتخاب نوع مصرف دارو").assertIsDisplayed()
        composeTestRule.onNodeWithTag("med_type_daily_card").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("med_form_name_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("med_form_start_date_button")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("date_picker_confirm_button")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `hourly medication form, daily form, date picker, and event sheet mount cleanly inside RTL theme`() {
        composeTestRule.setContent {
            YadavarDarooTheme(themeMode = ThemeMode.DARK, appFont = AppFontFamily.LALEZAR) {
                MedicationFormDialog(
                    existingMedication = null,
                    todayEpochDay = 20_000L,
                    onDismiss = {},
                    onSaveNew = { _, _, _, _, _, _ -> },
                    onUpdateExisting = { _, _, _, _, _, _, _, _ -> }
                )
                HourlyMedicationFormDialog(
                    existingMedication = null,
                    onDismiss = {},
                    onSaveNew = { _, _, _, _, _, _ -> },
                    onUpdateExisting = { _, _, _, _, _, _, _, _ -> }
                )
                JalaliDatePickerDialog(
                    initialEpochDay = 20_000L,
                    todayEpochDay = 20_000L,
                    onDismiss = {},
                    onConfirm = {}
                )
                EventTypePickerBottomSheet(
                    themeMode = ThemeMode.DARK,
                    selectedDateLabel = "امروز",
                    onDismiss = {},
                    onSelectType = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("med_form_name_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hourly_form_name_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("date_picker_confirm_button")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("انتخاب نوع رویداد تقویم").assertIsDisplayed()
    }

    @Test
    fun `MainActivity configures Persian RTL context and window before first frame`() {
        val rtlConfig = RtlLocaleHelper.applyPersianRtlConfiguration(Configuration())
        assertEquals(View.LAYOUT_DIRECTION_RTL, rtlConfig.layoutDirection)
        assertEquals("fa", rtlConfig.locales[0].language)

        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        assertEquals(View.LAYOUT_DIRECTION_RTL, activity.window.decorView.layoutDirection)
        assertEquals(View.TEXT_DIRECTION_RTL, activity.window.decorView.textDirection)
        assertEquals("۱۴۰۵/۰۹/۰۵", JalaliDate(1405, 9, 5).formatNumeric())
        assertEquals("۰۸:۰۵", formatPersianTime(8, 5))

        Shadows.shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun `startup appearance snapshot prevents cold start light and default font flash`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        SettingsStartupSnapshot.saveAppearance(app, ThemeMode.DARK, AppFontFamily.LALEZAR)

        val snapshot = SettingsStartupSnapshot.read(app)
        assertEquals(ThemeMode.DARK, snapshot.themeMode)
        assertEquals(AppFontFamily.LALEZAR, snapshot.appFont)

        val vm = MainViewModel(app)
        assertEquals(ThemeMode.DARK, vm.settings.value.themeMode)
        assertEquals(AppFontFamily.LALEZAR, vm.settings.value.appFont)

        SettingsStartupSnapshot.resetToDefault(app)
        val resetSnapshot = SettingsStartupSnapshot.read(app)
        assertEquals(ThemeMode.LIGHT, resetSnapshot.themeMode)
        assertEquals(AppFontFamily.VAZIRMATN, resetSnapshot.appFont)
    }

    @Test
    fun `ensureChannelsForSettings creates hourly channel even when med and event channels exist`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val settings = UserSettings()

        manager.createNotificationChannel(
            NotificationChannel(
                NotificationSoundManager.medChannelId(settings.notificationChannelVersion),
                "Med",
                NotificationManager.IMPORTANCE_HIGH
            )
        )
        manager.createNotificationChannel(
            NotificationChannel(
                NotificationSoundManager.eventChannelId(settings.notificationChannelVersion),
                "Event",
                NotificationManager.IMPORTANCE_HIGH
            )
        )
        manager.deleteNotificationChannel(NotificationSoundManager.BASE_HOURLY_ALARM_CHANNEL_ID)

        NotificationSoundManager.ensureChannelsForSettings(context, settings)
        assertNotNull(manager.getNotificationChannel(NotificationSoundManager.BASE_HOURLY_ALARM_CHANNEL_ID))
    }

    @Test
    fun `notification IDs remain disjoint past 1000 records`() {
        val event1000 = NotificationHelper.eventNotificationId(1000L)
        val hourly1 = NotificationHelper.hourlyNotificationId(1L)
        val hourly1000 = NotificationHelper.hourlyNotificationId(1000L)
        val hourly2000 = NotificationHelper.hourlyNotificationId(2000L)

        assertTrue(event1000 >= 1_000_000)
        assertTrue(hourly1 >= 3_000_000)
        assertNotEquals(event1000, hourly1)
        assertNotEquals(hourly1, hourly1000)
        assertNotEquals(hourly1000, hourly2000)
        assertNotEquals(NotificationHelper.NOTIFICATION_ID_TODAY, hourly1)
    }
}
