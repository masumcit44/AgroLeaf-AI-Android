package org.agroleaf.app.content

import android.content.Context
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import org.agroleaf.app.core.contracts.ContentRepository
import org.agroleaf.app.core.contracts.DiseaseCard
import java.io.IOException

class AssetContentRepository private constructor(
    private val cards: Map<String, DiseaseCardAsset>,
) : ContentRepository {
    constructor(context: Context) : this(loadCards(context))

    val cardIds: List<String> = cards.keys.toList()

    override fun card(classId: String, lang: String): DiseaseCard? {
        require(lang == "bn" || lang == "en") { "Unsupported disease card language: $lang" }
        val content = cards[classId] ?: return null
        return DiseaseCard(
            id = content.id,
            name = content.name.forLanguage(lang),
            summary = content.summary.forLanguage(lang),
            symptoms = content.symptoms.map { it.forLanguage(lang) },
            causes = content.causes.map { it.forLanguage(lang) },
            prevention = content.prevention.map { it.forLanguage(lang) },
            whenToCallExpert = content.whenToCallExpert.forLanguage(lang),
            severity = content.severity,
            sources = content.sources.map { "${it.title} (${it.url})" },
        )
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun parse(jsonText: String): AssetContentRepository {
            val decoded = try {
                json.decodeFromString<List<DiseaseCardAsset>>(jsonText)
            } catch (error: SerializationException) {
                throw IllegalArgumentException(
                    "Invalid disease card content: ${error.message}",
                    error,
                )
            }

            validate(decoded)
            return AssetContentRepository(decoded.associateBy { it.id })
        }

        private fun loadCards(context: Context): Map<String, DiseaseCardAsset> {
            val content = try {
                context.assets.open("content/diseases.json")
                    .bufferedReader(Charsets.UTF_8)
                    .use { it.readText() }
            } catch (error: IOException) {
                throw IllegalStateException("Unable to read content/diseases.json from app assets", error)
            }
            return parse(content).cards
        }

        private fun validate(cards: List<DiseaseCardAsset>) {
            requireContent(cards.isNotEmpty(), "expected at least one card")
            requireContent(cards.all { it.id.isNotBlank() }, "card IDs must not be blank")
            requireContent(cards.map { it.id }.distinct().size == cards.size, "card IDs must be unique")

            cards.forEach { card ->
                requireLocalized(card.id, "name", card.name)
                requireLocalized(card.id, "summary", card.summary)
                requireLocalized(card.id, "whenToCallExpert", card.whenToCallExpert)
                requireContent(card.severity.isNotBlank(), "${card.id}.severity must not be blank")
                requireLocalizedList(card.id, "symptoms", card.symptoms)
                requireLocalizedList(card.id, "causes", card.causes)
                requireLocalizedList(card.id, "prevention", card.prevention)
                requireContent(card.sources.isNotEmpty(), "${card.id}.sources must not be empty")
                card.sources.forEachIndexed { index, source ->
                    requireContent(
                        source.title.isNotBlank() && source.url.isNotBlank() && source.publisher.isNotBlank(),
                        "${card.id}.sources[$index] must include title, URL, and publisher",
                    )
                }
            }
        }

        private fun requireLocalized(cardId: String, field: String, value: LocalizedText) {
            requireContent(
                value.bn.isNotBlank() && value.en.isNotBlank(),
                "$cardId.$field must include non-blank bn and en values",
            )
        }

        private fun requireLocalizedList(cardId: String, field: String, values: List<LocalizedText>) {
            requireContent(values.isNotEmpty(), "$cardId.$field must not be empty")
            values.forEachIndexed { index, value ->
                requireLocalized(cardId, "$field[$index]", value)
            }
        }

        private fun requireContent(condition: Boolean, detail: String) {
            require(condition) { "Invalid disease card content: $detail" }
        }
    }
}

@Serializable
private data class DiseaseCardAsset(
    val id: String,
    val name: LocalizedText,
    val summary: LocalizedText,
    val symptoms: List<LocalizedText>,
    val causes: List<LocalizedText>,
    val prevention: List<LocalizedText>,
    val whenToCallExpert: LocalizedText,
    val severity: String,
    val sources: List<DiseaseSource>,
)

@Serializable
private data class LocalizedText(val bn: String, val en: String) {
    fun forLanguage(lang: String): String = if (lang == "bn") bn else en
}

@Serializable
private data class DiseaseSource(
    val title: String,
    val url: String,
    val publisher: String,
)
