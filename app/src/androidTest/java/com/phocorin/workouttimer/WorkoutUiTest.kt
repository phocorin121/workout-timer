package com.phocorin.workouttimer

import android.graphics.Bitmap
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.*
import java.io.File

class WorkoutUiTest {
    @get:Rule val compose=createComposeRule()
    @Test fun darkRunnerMetadataIsWhiteAndScreenshotIsSaved() { verifyTheme(false,"runner-dark") }
    @Test fun lightRunnerMetadataHasDarkTextAndScreenshotIsSaved() { verifyTheme(true,"runner-light") }
    private fun verifyTheme(light: Boolean,name: String) {
        val s=Session(TimerConfig(),deadline=10000,leftMs=10000)
        compose.setContent { WorkoutTheme(light) {
            Surface(color=androidx.compose.material3.MaterialTheme.colorScheme.background) {
                Column(Modifier.fillMaxSize()) { Runner(s,false,{},{},{},{},{}) }
            }
        } }
        listOf("round","cycle","remainingRounds","remainingCycles","totalRemaining").forEach { tag ->
            val bitmap=compose.onNodeWithTag(tag).captureToImage()
            val pixels=bitmap.toPixelMap()
            var foreground=0
            for(y in 0 until pixels.height) for(x in 0 until pixels.width) {
                val c=pixels[x,y]
                if(!light && c.red>.97f && c.green>.97f && c.blue>.97f) foreground++
                if(light && c.red<.15f && c.green<.2f && c.blue<.25f) foreground++
            }
            assertTrue("Readable foreground pixels in $tag",foreground>5)
        }
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val output=File(context.getExternalFilesDir(null),"$name.png")
        output.outputStream().use { compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG,100,it) }
    }
}
