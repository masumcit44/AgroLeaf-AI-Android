package org.agroleaf.app.ui.navigation

/**
 * APP-UI-001: every navigation route of the app, in one place.
 *
 * How other owners plug in: each route already has a placeholder destination in [AppNavHost].
 * Replace only the body of your own `composable(...)` block there (e.g. CAM-001 replaces the
 * [CAPTURE] placeholder with the camera / gallery picker). Navigate with the constants and the
 * builders below; never hard-code route strings elsewhere.
 */
object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"

    /** Capture takes a [CaptureSource] argument: camera or gallery. Use [capture] to build it. */
    const val ARG_SOURCE = "source"
    const val CAPTURE = "capture/{$ARG_SOURCE}"

    const val QUALITY = "quality"
    const val ANALYSING = "analysing"
    const val RESULT = "result"
    const val HISTORY = "history"

    /** History detail and feedback take a scan id (history record id). Use [historyDetail] / [feedback]. */
    const val ARG_SCAN_ID = "scanId"
    const val HISTORY_DETAIL = "history/{$ARG_SCAN_ID}"
    const val ABOUT_MODEL = "aboutmodel"
    const val ABOUT = "about"
    const val FEEDBACK = "feedback/{$ARG_SCAN_ID}"
    const val SETTINGS = "settings"

    /** Start destination of the NavHost. */
    const val START = HOME

    /** All route patterns registered in the NavHost (used by tests to check every route exists). */
    val ALL: List<String> = listOf(
        ONBOARDING, HOME, CAPTURE, QUALITY, ANALYSING, RESULT,
        HISTORY, HISTORY_DETAIL, ABOUT_MODEL, ABOUT, FEEDBACK, SETTINGS,
    )

    /** Concrete route for the capture screen, e.g. `capture/camera`. */
    fun capture(source: CaptureSource): String = "capture/${source.routeValue}"

    /** Concrete route for one saved scan's detail, e.g. `history/42`. */
    fun historyDetail(scanId: Long): String = "history/$scanId"

    /** Concrete route for "report wrong result" on one saved scan, e.g. `feedback/42`. */
    fun feedback(scanId: Long): String = "feedback/$scanId"
}

/** Where the capture screen gets its photo from. */
enum class CaptureSource(val routeValue: String) {
    CAMERA("camera"),
    GALLERY("gallery");

    companion object {
        /** Parses the route argument; unknown or missing values fall back to [CAMERA]. */
        fun fromRouteValue(value: String?): CaptureSource =
            entries.firstOrNull { it.routeValue == value } ?: CAMERA
    }
}
