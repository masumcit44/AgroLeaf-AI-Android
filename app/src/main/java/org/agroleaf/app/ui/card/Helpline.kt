package org.agroleaf.app.ui.card

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri

/**
 * Krishi Call Centre (16123) call-to-action. Uses ACTION_DIAL, which only opens the dialer
 * with the number filled in, so the app needs no CALL_PHONE permission.
 */
object Helpline {
    const val NUMBER = "16123"
    const val TEL_URI = "tel:$NUMBER"

    /** "tel:<digits>" for a plain digit-only number. */
    fun telUri(number: String = NUMBER): String {
        require(number.isNotEmpty() && number.all { it in '0'..'9' }) { "Helpline number must be digits only" }
        return "tel:$number"
    }

    fun dialIntent(number: String = NUMBER): Intent =
        Intent(Intent.ACTION_DIAL, telUri(number).toUri())

    /** Opens the dialer; returns false when the device has no dialer (e.g. some tablets). */
    fun dial(context: Context, number: String = NUMBER): Boolean {
        val intent = dialIntent(number).apply {
            if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (error: ActivityNotFoundException) {
            false
        } catch (error: SecurityException) {
            false
        }
    }
}
