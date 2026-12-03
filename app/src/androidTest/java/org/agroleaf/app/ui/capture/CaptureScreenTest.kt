package org.agroleaf.app.ui.capture

import android.net.Uri
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.agroleaf.app.capture.SampleImages
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CaptureScreenTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun pickingSampleEmitsAssetUri() {
        var picked: Uri? = null
        compose.setContent { CaptureScreen(onImage = { picked = it }, onBack = {}) }
        compose.onNodeWithTag(CaptureTags.sample("blast")).performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(SampleImages.uriString("blast.jpg"), picked.toString())
        }
    }

    @Test
    fun galleryButtonIsAlwaysShown() {
        compose.setContent { CaptureScreen(onImage = {}, onBack = {}) }
        compose.onNodeWithTag(CaptureTags.GALLERY).performScrollTo()
    }
}
