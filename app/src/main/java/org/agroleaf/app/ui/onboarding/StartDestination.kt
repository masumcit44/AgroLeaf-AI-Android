package org.agroleaf.app.ui.onboarding

import org.agroleaf.app.ui.navigation.Routes

/** APP-UI-004: where the app starts. No consent yet -> onboarding (capture is unreachable). */
object StartDestination {
    /** `null` while the consent flag is still loading: render nothing rather than flash a screen. */
    fun resolve(consentAccepted: Boolean?): String? = when (consentAccepted) {
        null -> null
        true -> Routes.HOME
        false -> Routes.ONBOARDING
    }
}
