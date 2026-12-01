package org.agroleaf.app.ui.quality

import android.graphics.Bitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.agroleaf.app.quality.QualityReport
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** APP-CAM-002 integration test: warning vs good card, and both buttons call back (never blocking). */
@RunWith(AndroidJUnit4::class)
class QualityCheckScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val bitmap: Bitmap = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)

    @Test
    fun warningReportShowsWarningCardAndContinueStillWorks() {
        var continued = 0
        var retaken = 0
        val dark = QualityReport(10.0, 0.0, tooDark = true, tooBright = false, tooBlurry = true)
        compose.setContent {
            QualityCheckScreen(bitmap, dark, onRetake = { retaken++ }, onContinue = { continued++ })
        }
        compose.onNodeWithTag("quality_warning").assertIsDisplayed()
        compose.onNodeWithTag("quality_continue").performScrollTo().performClick()
        compose.onNodeWithTag("quality_retake").performScrollTo().performClick()
        assertEquals(1, continued)
        assertEquals(1, retaken)
    }

    @Test
    fun goodReportShowsGoodCard() {
        val good = QualityReport(120.0, 80.0, tooDark = false, tooBright = false, tooBlurry = false)
        compose.setContent { QualityCheckScreen(bitmap, good, onRetake = {}, onContinue = {}) }
        compose.onNodeWithTag("quality_good").assertIsDisplayed()
    }
}
