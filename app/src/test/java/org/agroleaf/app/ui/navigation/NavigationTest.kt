package org.agroleaf.app.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** APP-UI-001: route constants and builders. */
class NavigationTest {

    @Test
    fun allRoutesAreUniqueAndIncludeEveryScreen() {
        assertEquals(Routes.ALL.size, Routes.ALL.toSet().size)
        listOf(
            "onboarding", "home", "capture/{source}", "quality", "analysing", "result",
            "history", "history/{scanId}", "aboutmodel", "about", "feedback/{scanId}", "settings",
        ).forEach { assertTrue("missing $it", it in Routes.ALL) }
        assertTrue(Routes.START in Routes.ALL)
    }

    @Test
    fun captureRouteBuilderFillsTheSourceArgument() {
        assertEquals("capture/camera", Routes.capture(CaptureSource.CAMERA))
        assertEquals("capture/gallery", Routes.capture(CaptureSource.GALLERY))
        assertEquals(Routes.CAPTURE.replace("{${Routes.ARG_SOURCE}}", "camera"), Routes.capture(CaptureSource.CAMERA))
    }

    @Test
    fun captureSourceRoundTripsAndFallsBackToCamera() {
        CaptureSource.entries.forEach { assertEquals(it, CaptureSource.fromRouteValue(it.routeValue)) }
        assertEquals(CaptureSource.CAMERA, CaptureSource.fromRouteValue(null))
        assertEquals(CaptureSource.CAMERA, CaptureSource.fromRouteValue("scanner"))
    }

    @Test
    fun captureArgParsingIsExactAndSafe() {
        assertEquals(CaptureSource.GALLERY, CaptureSource.fromRouteValue("gallery"))
        assertEquals(CaptureSource.CAMERA, CaptureSource.fromRouteValue(""))
        assertEquals(CaptureSource.CAMERA, CaptureSource.fromRouteValue("GALLERY"))
        assertEquals(CaptureSource.CAMERA, CaptureSource.fromRouteValue(" gallery"))
        // The concrete route's last segment parses back to the same source.
        CaptureSource.entries.forEach {
            assertEquals(it, CaptureSource.fromRouteValue(Routes.capture(it).substringAfterLast('/')))
        }
    }

    @Test
    fun scanIdRouteBuildersFillTheArgument() {
        assertEquals("history/42", Routes.historyDetail(42L))
        assertEquals("feedback/42", Routes.feedback(42L))
        assertEquals(Routes.FEEDBACK.replace("{${Routes.ARG_SCAN_ID}}", "7"), Routes.feedback(7L))
        assertEquals(Routes.HISTORY_DETAIL.replace("{${Routes.ARG_SCAN_ID}}", "7"), Routes.historyDetail(7L))
    }
}
