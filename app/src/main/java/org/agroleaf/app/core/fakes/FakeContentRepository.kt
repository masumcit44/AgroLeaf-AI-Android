package org.agroleaf.app.core.fakes

import org.agroleaf.app.core.contracts.ContentRepository
import org.agroleaf.app.core.contracts.DiseaseCard

/** One in-memory card ("blast"); every other class id returns null. */
class FakeContentRepository : ContentRepository {
    override fun card(classId: String, lang: String): DiseaseCard? =
        if (classId == "blast") BLAST else null

    private companion object {
        val BLAST = DiseaseCard(
            id = "blast",
            name = "Rice blast",
            summary = "Placeholder card used until the real content arrives.",
            symptoms = listOf("Diamond-shaped spots on leaves"),
            causes = listOf("Fungus favoured by humid weather"),
            prevention = listOf("Use clean seed", "Avoid excess nitrogen"),
            whenToCallExpert = "If spots spread quickly, call the Krishi Call Centre (16123).",
            severity = "high",
            sources = listOf("placeholder"),
        )
    }
}
