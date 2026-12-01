package org.agroleaf.app.core.contracts
data class DiseaseCard(val id: String, val name: String, val summary: String, val symptoms: List<String>, val causes: List<String>,
                       val prevention: List<String>, val whenToCallExpert: String, val severity: String, val sources: List<String>)
interface ContentRepository { fun card(classId: String, lang: String): DiseaseCard? }
