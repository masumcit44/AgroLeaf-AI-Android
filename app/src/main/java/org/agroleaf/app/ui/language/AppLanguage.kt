package org.agroleaf.app.ui.language

import java.util.Locale

/** App languages. Bangla is the default; English is the toggle. */
enum class AppLanguage(val tag: String) {
    BN("bn"),
    EN("en");

    val locale: Locale get() = Locale.forLanguageTag(tag)

    /** The other language (what the bn/en toggle switches to). */
    fun toggled(): AppLanguage = if (this == BN) EN else BN

    companion object {
        val DEFAULT = BN

        /** Parses a stored tag; unknown or missing values fall back to [DEFAULT]. */
        fun fromTag(tag: String?): AppLanguage = entries.firstOrNull { it.tag == tag } ?: DEFAULT
    }
}
