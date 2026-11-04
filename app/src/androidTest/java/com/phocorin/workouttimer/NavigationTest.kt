package com.phocorin.workouttimer

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.After
import org.junit.Assert.*

class NavigationTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    private val app get()=compose.activity.application as WorkoutApp
    @After fun cleanup() { compose.runOnIdle { app.controller.end() } }
    @Test fun pausedCountdownSurvivesCalendarSettingsAndActivityRecreation() {
        compose.runOnIdle {
            app.controller.start(TimerConfig(name="Navigation test",prep=30))
            app.controller.pause()
        }
        compose.waitForIdle()
        val left=app.controller.state.value!!.leftMs
        compose.onNodeWithText("カレンダー",useUnmergedTree=true).performClick()
        compose.onNodeWithText("タイマー",useUnmergedTree=true).performClick()
        compose.onNodeWithTag("countdown").assertTextEquals(formatTime(left))
        compose.onNodeWithText("⚙").performClick()
        compose.onNodeWithText("タイマー",useUnmergedTree=true).performClick()
        compose.onNodeWithTag("countdown").assertTextEquals(formatTime(left))
        compose.activityRule.scenario.recreate()
        compose.onNodeWithTag("countdown").assertTextEquals(formatTime(left))
        assertTrue(app.controller.state.value!!.paused)
        assertEquals(left,app.controller.state.value!!.leftMs)
    }
    @Test fun resetAndEndRequireCorrectlyLabelledConfirmation() {
        compose.runOnIdle {
            app.controller.start(TimerConfig(name="Confirm test"))
            app.controller.pause()
        }
        compose.onNodeWithText("リセット").performScrollTo().performClick()
        compose.onAllNodesWithText("リセット").assertCountEquals(2)
        compose.onNodeWithText("キャンセル").performClick()
        assertTrue(app.controller.state.value!!.paused)
        compose.onNodeWithText("終了").performScrollTo().performClick()
        compose.onAllNodesWithText("終了").assertCountEquals(2)
        compose.onNodeWithText("キャンセル").performClick()
        assertNotNull(app.controller.state.value)
    }
}
