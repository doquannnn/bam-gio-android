package com.doquan.bamgio

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.doquan.bamgio.model.WorkoutConfig
import com.doquan.bamgio.model.WorkoutSession
import com.doquan.bamgio.ui.screens.SettingsScreen
import com.doquan.bamgio.ui.screens.WorkoutScreen
import com.doquan.bamgio.ui.theme.BamTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Test giao diện màn hình (không chạm store/service), chạy trên máy thật. */
@RunWith(AndroidJUnit4::class)
class ScreensTest {
    @get:Rule val rule = createComposeRule()

    @Test fun stepperChangesConfigAndTypedValueIsKeptWhenStartingImmediately() {
        var config by mutableStateOf(WorkoutConfig())
        var started: WorkoutConfig? = null
        rule.setContent {
            BamTheme(darkTheme = false) {
                SettingsScreen(config, 0.45f, true, true, { config = it }, {}, {}, {}, {}, { started = config })
            }
        }
        rule.onNodeWithText("10:25").assertIsDisplayed()
        rule.onNodeWithContentDescription("Increase Reps").performClick()
        rule.runOnIdle { assertEquals(4, config.reps) }
        rule.onNodeWithText("14:10").assertIsDisplayed() // 10 + 4 × (4×30 + 3×15) + 3 × 60 = 850 s
        rule.onNodeWithContentDescription("Decrease Reps").performClick()
        // Gõ số rồi bấm Start ngay, không rời ô trước (test "gõ số rồi Start" của iOS).
        rule.onNodeWithContentDescription("Work per set").performScrollTo().performTextReplacement("45")
        rule.onNodeWithTag("start").performClick()
        rule.runOnIdle { assertEquals(45, started?.work) }
    }

    @Test fun stepperClampsToLimits() {
        var config by mutableStateOf(WorkoutConfig(reps = 99))
        rule.setContent {
            BamTheme { SettingsScreen(config, 0f, false, false, { config = it }, {}, {}, {}, {}, {}) }
        }
        rule.onNodeWithContentDescription("Reps").performTextReplacement("500")
        rule.onNodeWithContentDescription("Increase Sets per rep").performClick()
        rule.runOnIdle { assertTrue(config.reps <= 99) }
        rule.onNodeWithText("Workouts aren’t saved.").performScrollTo().assertIsDisplayed()
    }

    private fun session(elapsedS: Int, paused: Boolean, now: Long) = WorkoutSession(
        config = WorkoutConfig(restRep = 30), accumulatedMs = elapsedS * 1000L,
        startedAtMs = if (paused) null else now, createdAtMs = now,
    )

    @Test fun runningPausedAndEndDialog() {
        val now = System.currentTimeMillis()
        var s by mutableStateOf(session(18, paused = false, now))
        var ended: Boolean? = null
        var saves by mutableStateOf(true)
        rule.setContent {
            BamTheme(darkTheme = true) {
                WorkoutScreen(s, now, 0.45f, {}, {}, {}, {}, { ended = it }, {}, {}, savesWorkout = saves)
            }
        }
        rule.onNodeWithTag("phaseBadge", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithText("Work", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithText("Rep 1/3 · Set 1/4").assertIsDisplayed()
        rule.onNodeWithText("Next: Rest Between Sets").assertIsDisplayed()
        rule.onNodeWithContentDescription("Pause").assertIsDisplayed()

        s = session(40, paused = true, now)
        rule.onNodeWithContentDescription("Resume").assertIsDisplayed()
        rule.onNodeWithText("Rest Between Sets", useUnmergedTree = true).assertIsDisplayed()
        // Nghỉ hiệp hiển thị hiệp sắp tập (theo PWA).
        rule.onNodeWithText("Rep 1/3 · Set 2/4").assertIsDisplayed()

        rule.onNodeWithContentDescription("End").performClick()
        rule.onNodeWithText("End this workout?").assertIsDisplayed()
        rule.onNodeWithTag("endSave").assertIsDisplayed()
        rule.onNodeWithTag("endDiscard").performClick()
        rule.runOnIdle { assertEquals(false, ended) }

        saves = false
        rule.onNodeWithContentDescription("End").performClick()
        rule.onNodeWithText("End Workout").performClick()
        rule.runOnIdle { assertEquals(false, ended) }
    }

    @Test fun completionShowsSummaryAndActions() {
        val now = System.currentTimeMillis()
        var again = 0
        var settings = 0
        rule.setContent {
            BamTheme {
                WorkoutScreen(session(565, paused = true, now), now, 0f, {}, {}, {}, {}, {}, { again++ }, { settings++ })
            }
        }
        rule.onNodeWithTag("done").assertIsDisplayed()
        rule.onNodeWithText("12").assertIsDisplayed()
        rule.onNodeWithText("9:25").assertIsDisplayed()
        rule.onNodeWithTag("goAgain").performScrollTo().performClick()
        rule.onNodeWithTag("settings").performScrollTo().performClick()
        rule.runOnIdle { assertEquals(1, again); assertEquals(1, settings) }
    }
}
