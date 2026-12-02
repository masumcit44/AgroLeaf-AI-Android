package org.agroleaf.app.audio

import org.agroleaf.app.core.contracts.Tier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ClipMapperTest {
    private val classIds = listOf(
        "healthy",
        "blast",
        "brown_spot",
        "leaf_smut",
        "tungro",
        "sheath_blight",
    )

    @Test
    fun mapsHighAndMediumResultsForEveryRiceClass() {
        for (classId in classIds) {
            assertEquals("high_$classId", ClipMapper.clipName(Tier.HIGH, classId))
            assertEquals("medium_$classId", ClipMapper.clipName(Tier.MEDIUM, classId))
        }
    }

    @Test
    fun mapsMediumPairLowAndNotRiceResults() {
        assertEquals("medium_pair", ClipMapper.clipName(Tier.MEDIUM, ClipMapper.PAIR_CLASS_ID))
        assertEquals("low", ClipMapper.clipName(Tier.LOW, "not_sure"))
        assertEquals("not_rice", ClipMapper.clipName(Tier.NOT_RICE, "not_rice"))
    }

    @Test
    fun rejectsUnknownClassIdsForClassSpecificClips() {
        for (tier in listOf(Tier.HIGH, Tier.MEDIUM)) {
            val error = runCatching { ClipMapper.clipName(tier, "unknown_class") }.exceptionOrNull()
            assertTrue("$tier should reject unknown class IDs", error is IllegalArgumentException)
        }
    }

    @Test
    fun everyMappedClipHasAnOfflineRawAsset() {
        val expectedNames = classIds.flatMap { classId ->
            listOf(
                ClipMapper.clipName(Tier.HIGH, classId),
                ClipMapper.clipName(Tier.MEDIUM, classId),
            )
        } + listOf(
            ClipMapper.clipName(Tier.MEDIUM, ClipMapper.PAIR_CLASS_ID),
            ClipMapper.clipName(Tier.LOW, "not_sure"),
            ClipMapper.clipName(Tier.NOT_RICE, "not_rice"),
        )
        val rawDirectory = File("src/main/res/raw")
        val assets = rawDirectory.listFiles().orEmpty().filter { it.isFile && it.extension == "mp3" }

        assertEquals(15, expectedNames.toSet().size)
        assertEquals(expectedNames.toSet(), assets.map { it.nameWithoutExtension }.toSet())
        assertTrue("Every audio clip must be larger than 2 KB", assets.all { it.length() > 2_048 })
        assertTrue(
            "Audio assets must stay under 1.2 MB",
            assets.sumOf { it.length() } <= (1.2 * 1024 * 1024).toLong(),
        )
    }
}
