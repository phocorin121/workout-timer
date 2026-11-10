package com.phocorin.workouttimer

import android.content.res.Configuration
import android.graphics.Bitmap
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File

class QualityRegressionTest {
    @get:Rule val compose=createComposeRule()

    @Test fun pendingCustomStartSurvivesSavedStateRestoration() {
        val restoration=StateRestorationTester(compose)
        val custom=TimerConfig(name="Custom pending",prep=0,work=45,rest=12,rounds=3,cycles=2)
        var restored: TimerConfig?=null
        lateinit var queue: () -> Unit
        restoration.setContent {
            var pending by rememberSaveable(stateSaver=timerConfigSaver) { mutableStateOf<TimerConfig?>(null) }
            queue={ pending=custom }
            SideEffect { restored=pending }
        }
        compose.runOnIdle { queue() }
        compose.runOnIdle { assertEquals(custom,restored) }
        restoration.emulateSavedInstanceStateRestore()
        compose.runOnIdle { assertEquals(custom,restored) }
    }

    @Test fun englishCalendarContainsTranslatedCompletionNotice() {
        compose.setContent { WorkoutTheme {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                CalendarScreen(emptyList(),true)
            }
        } }
        compose.onNodeWithText("Only completed workouts receive a calendar mark.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("※トレーニングは完了しないと丸は付きません。").assertDoesNotExist()
    }

    @Test fun compactEnglishRunnerAtDoubleFontHasReachableControlsAndUnclippedCountdown() {
        val s=Session(TimerConfig(prep=0,work=3600),deadline=3600000,leftMs=3600000,paused=true)
        compose.setContent {
            val baseDensity=LocalDensity.current
            val config=Configuration(LocalConfiguration.current).apply { screenWidthDp=320; fontScale=2f }
            CompositionLocalProvider(LocalDensity provides Density(baseDensity.density,2f),LocalConfiguration provides config) {
                WorkoutTheme {
                    Surface {
                        Column(Modifier.width(320.dp).fillMaxHeight().verticalScroll(rememberScrollState()).padding(18.dp)) {
                            Runner(s,true,{},{},{},{},{})
                        }
                    }
                }
            }
        }
        val layouts=mutableListOf<TextLayoutResult>()
        compose.onNodeWithTag("countdown").performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertEquals(1,layouts.single().lineCount)
        assertFalse(layouts.single().hasVisualOverflow)
        listOf("Resume","Skip ≫","≪ Previous","Reset","End").forEach {
            compose.onNodeWithText(it).performScrollTo().assertIsDisplayed()
        }
        val prev=compose.onNodeWithText("≪ Previous").fetchSemanticsNode().boundsInRoot
        val reset=compose.onNodeWithText("Reset").fetchSemanticsNode().boundsInRoot
        assertFalse(prev.overlaps(reset))
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        File(context.getExternalFilesDir(null),"runner-compact-large-font.png").outputStream().use {
            compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG,100,it)
        }
    }
}
