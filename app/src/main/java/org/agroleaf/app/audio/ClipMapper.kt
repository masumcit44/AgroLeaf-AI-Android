package org.agroleaf.app.audio

import org.agroleaf.app.core.contracts.Tier

object ClipMapper {
    const val PAIR_CLASS_ID = "pair"

    private val classIds = setOf(
        "healthy",
        "blast",
        "brown_spot",
        "leaf_smut",
        "tungro",
        "sheath_blight",
    )

    fun clipName(tier: Tier, classId: String): String = when (tier) {
        Tier.HIGH -> "high_${requireRiceClassId(classId)}"
        Tier.MEDIUM -> if (classId == PAIR_CLASS_ID) {
            "medium_pair"
        } else {
            "medium_${requireRiceClassId(classId)}"
        }
        Tier.LOW -> "low"
        Tier.NOT_RICE -> "not_rice"
    }

    private fun requireRiceClassId(classId: String): String {
        require(classId in classIds) { "Unknown rice class ID: $classId" }
        return classId
    }
}
