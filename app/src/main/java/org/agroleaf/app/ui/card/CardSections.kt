package org.agroleaf.app.ui.card

import org.agroleaf.app.core.contracts.DiseaseCard

/**
 * APP-DATA-004: pure (Android-free) mapping from a [DiseaseCard] to the ordered guidance
 * sections the card view renders. Kept separate from Compose so it is unit-testable.
 *
 * Order follows the web reference (features/result): first the symptoms a farmer can
 * compare against the leaf, then the safe non-chemical steps, then background (causes),
 * then when to call an expert, and finally the sources. The content contains no chemical
 * names or doses (guarded by NoDoseTest) and this mapping never adds any.
 */
enum class CardSectionType { SYMPTOMS, PREVENTION, CAUSES, WHEN_TO_CALL, SOURCES }

data class CardSection(val type: CardSectionType, val items: List<String>)

enum class CardSeverity { NONE, WATCH, ACT, UNKNOWN }

object CardSections {
    /** Render order of the guidance sections. */
    val ORDER: List<CardSectionType> = listOf(
        CardSectionType.SYMPTOMS,
        CardSectionType.PREVENTION,
        CardSectionType.CAUSES,
        CardSectionType.WHEN_TO_CALL,
        CardSectionType.SOURCES,
    )

    /** Ordered, non-empty sections; blank items are dropped and an empty section is skipped. */
    fun sectionsFor(card: DiseaseCard): List<CardSection> = ORDER.mapNotNull { type ->
        val raw = when (type) {
            CardSectionType.SYMPTOMS -> card.symptoms
            CardSectionType.PREVENTION -> card.prevention
            CardSectionType.CAUSES -> card.causes
            CardSectionType.WHEN_TO_CALL -> listOf(card.whenToCallExpert)
            CardSectionType.SOURCES -> card.sources
        }
        val items = raw.map { it.trim() }.filter { it.isNotEmpty() }
        if (items.isEmpty()) null else CardSection(type, items)
    }

    /** Maps the content's severity string ("none" / "watch" / "act") to a UI level. */
    fun severityOf(card: DiseaseCard): CardSeverity = when (card.severity.trim().lowercase()) {
        "none" -> CardSeverity.NONE
        "watch" -> CardSeverity.WATCH
        "act", "high" -> CardSeverity.ACT
        else -> CardSeverity.UNKNOWN
    }
}

/** Play-button state for the spoken guidance clip. */
enum class AudioButtonState {
    STOPPED,
    PLAYING,

    /** The last play attempt failed (missing clip); the on-screen text stays the fallback. */
    UNAVAILABLE,
    ;

    /** State after the user taps the button and the player reported [started]. */
    fun afterPlayAttempt(started: Boolean): AudioButtonState = if (started) PLAYING else UNAVAILABLE

    /** State after the user stops playback or the player reports it finished. */
    fun afterStop(): AudioButtonState = if (this == PLAYING) STOPPED else this
}
