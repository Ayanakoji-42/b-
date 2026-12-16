package com.example

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.UserPreferences
import com.example.data.repository.ConsistencyMetrics
import com.example.data.repository.DateKeyHelper
import com.example.data.repository.DayConsistencyPoint
import com.example.ui.CadenceUiState
import com.example.ui.components.SettingsNudgeSheet
import com.example.ui.screens.TodayScreen
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.CadenceTheme
import com.example.ui.theme.DarkMainBackground
import com.example.ui.theme.GreenScaleDarkHigh
import com.example.ui.theme.GreenScaleLightHigh
import com.example.ui.theme.LightMainBackground
import com.example.ui.theme.LocalConsistencyTokens
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `app name is b2`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("b²", context.getString(R.string.app_name))
    }

    @Test
    fun `light and dark themes apply strict tokens and preserve green consistency`() {
        var lightBg = LightMainBackground
        var lightGreen = GreenScaleLightHigh
        var darkBg = DarkMainBackground
        var darkGreen = GreenScaleDarkHigh

        composeRule.setContent {
            CadenceTheme(themeMode = AppThemeMode.LIGHT) {
                lightBg = MaterialTheme.colorScheme.background
                lightGreen = LocalConsistencyTokens.current.high
            }
            CadenceTheme(themeMode = AppThemeMode.DARK) {
                darkBg = MaterialTheme.colorScheme.background
                darkGreen = LocalConsistencyTokens.current.high
            }
        }
        composeRule.waitForIdle()

        assertEquals(LightMainBackground, lightBg)
        assertEquals(GreenScaleLightHigh, lightGreen)
        assertEquals(DarkMainBackground, darkBg)
        assertEquals(GreenScaleDarkHigh, darkGreen)
    }

    @Test
    fun `today dashboard displays graph and consistency map in dark mode`() {
        val sampleDays = DateKeyHelper.recentDateKeys(28).mapIndexed { idx, key ->
            DayConsistencyPoint(
                dateKey = key,
                minutes = if (idx % 2 == 0) 90 else 30,
                goalMinutes = 120,
            )
        }
        val state = CadenceUiState(
            metrics = ConsistencyMetrics(
                todayKey = DateKeyHelper.todayKey(),
                todayMinutes = 75,
                todayNote = "Architecture & UI polish",
                todayEnergy = "Sharp",
                dailyGoalMinutes = 120,
                currentStreakDays = 4,
                consistentDaysLast14 = 10,
                consistencyPercent14 = 71,
                isCheckedInToday = true,
                missedYesterday = false,
                recent28Days = sampleDays,
            ),
        )

        composeRule.setContent {
            CadenceTheme(themeMode = AppThemeMode.DARK) {
                TodayScreen(
                    uiState = state,
                    entranceActive = true,
                    onAddQuickMinutes = {},
                    onOpenCheckInEditor = {},
                    onOpenPhoneTime = {},
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(800L)
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Deep Work & Skill Building").assertIsDisplayed()
        composeRule.onNodeWithTag("today_lazy_column")
            .performScrollToNode(hasTestTag("consistency_graph_card"))
        composeRule.mainClock.advanceTimeBy(600L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("consistency_graph_card").assertIsDisplayed()

        composeRule.onNodeWithTag("today_lazy_column")
            .performScrollToNode(hasTestTag("consistency_map_card"))
        composeRule.mainClock.advanceTimeBy(600L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("consistency_map_card").assertIsDisplayed()
    }

    @Test
    fun `settings theme selector updates theme mode`() {
        var selectedMode = AppThemeMode.SYSTEM

        composeRule.setContent {
            CadenceTheme(themeMode = AppThemeMode.LIGHT) {
                SettingsNudgeSheet(
                    preferences = UserPreferences(themeMode = selectedMode),
                    onDismiss = {},
                    onUpdateGoal = {},
                    onUpdateFocusPriority = {},
                    onUpdateThemeMode = { selectedMode = it },
                    onUpdateNudgeSettings = { _, _, _ -> },
                    onSendTestNudge = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("theme_mode_dark").performClick()
        composeRule.waitForIdle()
        assertEquals(AppThemeMode.DARK, selectedMode)

        composeRule.onNodeWithTag("theme_mode_light").performClick()
        composeRule.waitForIdle()
        assertEquals(AppThemeMode.LIGHT, selectedMode)
    }
}
