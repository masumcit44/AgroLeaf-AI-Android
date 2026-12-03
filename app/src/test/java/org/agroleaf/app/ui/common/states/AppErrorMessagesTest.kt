package org.agroleaf.app.ui.common.states

import org.agroleaf.app.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * APP-UI-003 unit test: verifies all five AppError types, their recovery actions,
 * R.string ID-to-key consistency, and English/Bangla strings_states.xml coverage.
 */
class AppErrorMessagesTest {

    private data class ExpectedKeys(
        val titleKey: String,
        val messageKey: String,
        val actionKey: String,
    )

    private val expectedErrorKeys = mapOf(
        AppError.MODEL_LOAD_FAILED to ExpectedKeys(
            titleKey = "states_error_model_load_title",
            messageKey = "states_error_model_load_message",
            actionKey = "states_error_model_load_action",
        ),
        AppError.IMAGE_UNREADABLE to ExpectedKeys(
            titleKey = "states_error_image_unreadable_title",
            messageKey = "states_error_image_unreadable_message",
            actionKey = "states_error_image_unreadable_action",
        ),
        AppError.PERMISSION_DENIED to ExpectedKeys(
            titleKey = "states_error_permission_denied_title",
            messageKey = "states_error_permission_denied_message",
            actionKey = "states_error_permission_denied_action",
        ),
        AppError.OUT_OF_MEMORY to ExpectedKeys(
            titleKey = "states_error_out_of_memory_title",
            messageKey = "states_error_out_of_memory_message",
            actionKey = "states_error_out_of_memory_action",
        ),
        AppError.STORAGE_FULL to ExpectedKeys(
            titleKey = "states_error_storage_full_title",
            messageKey = "states_error_storage_full_message",
            actionKey = "states_error_storage_full_action",
        ),
    )

    private val enStringsFile = File("src/main/res/values/strings_states.xml")
    private val bnStringsFile = File("src/main/res/values-bn/strings_states.xml")

    @Test
    fun allFiveExpectedErrorTypesExist() {
        val expected = setOf(
            "MODEL_LOAD_FAILED",
            "IMAGE_UNREADABLE",
            "PERMISSION_DENIED",
            "OUT_OF_MEMORY",
            "STORAGE_FULL",
        )
        assertEquals(expected, AppError.entries.map { it.name }.toSet())
    }

    @Test
    fun eachErrorHasDistinctResourcesAndValidRecoveryAction() {
        val titles = mutableSetOf<Int>()
        val messages = mutableSetOf<Int>()
        for (error in AppError.entries) {
            val keys = expectedErrorKeys.getValue(error)
            assertNotEquals("titleRes missing for $error", 0, error.titleRes)
            assertNotEquals("messageRes missing for $error", 0, error.messageRes)
            assertNotEquals("actionRes missing for $error", 0, error.actionRes)
            assertEquals("titleRes mismatch for $error", rStringId(keys.titleKey), error.titleRes)
            assertEquals("messageRes mismatch for $error", rStringId(keys.messageKey), error.messageRes)
            assertEquals("actionRes mismatch for $error", rStringId(keys.actionKey), error.actionRes)
            assertTrue("titleRes must be unique for $error", titles.add(error.titleRes))
            assertTrue("messageRes must be unique for $error", messages.add(error.messageRes))
            assertTrue(
                "primaryAction must be RETRY or CHOOSE_ANOTHER_PHOTO for $error",
                error.primaryAction == ErrorRecoveryAction.RETRY ||
                    error.primaryAction == ErrorRecoveryAction.CHOOSE_ANOTHER_PHOTO,
            )
        }
        assertEquals(ErrorRecoveryAction.CHOOSE_ANOTHER_PHOTO, AppError.IMAGE_UNREADABLE.primaryAction)
        assertEquals(ErrorRecoveryAction.RETRY, AppError.MODEL_LOAD_FAILED.primaryAction)
        assertEquals(ErrorRecoveryAction.RETRY, AppError.PERMISSION_DENIED.primaryAction)
        assertEquals(ErrorRecoveryAction.RETRY, AppError.OUT_OF_MEMORY.primaryAction)
        assertEquals(ErrorRecoveryAction.RETRY, AppError.STORAGE_FULL.primaryAction)
    }

    @Test
    fun englishAndBanglaStringsExistForAllStatesAndErrors() {
        assertTrue("Missing $enStringsFile", enStringsFile.isFile)
        assertTrue("Missing $bnStringsFile", bnStringsFile.isFile)

        val en = parseStrings(enStringsFile)
        val bn = parseStrings(bnStringsFile)

        val requiredKeys = buildList {
            add("states_loading_title")
            add("states_loading_subtitle")
            add("states_offline_badge")
            add("states_error_banner_offline_hint")
            add("states_action_retry")
            add("states_action_choose_another_photo")
            add("states_action_continue")
            add("states_loading_progress_cd")
            add("states_offline_title")
            add("states_offline_message")
            add("states_help_hint")
            for (error in AppError.entries) {
                val keys = expectedErrorKeys.getValue(error)
                add(keys.titleKey)
                add(keys.messageKey)
                add(keys.actionKey)
            }
        }

        for (key in requiredKeys) {
            assertNotEquals("Missing R.string field for $key", 0, rStringId(key))
            val enVal = en[key]
            val bnVal = bn[key]
            assertTrue("Missing or blank English string for $key", !enVal.isNullOrBlank())
            assertTrue("Missing or blank Bangla string for $key", !bnVal.isNullOrBlank())
            assertTrue(
                "Bangla string for $key should contain Bengali script: $bnVal",
                bnVal!!.any { it in '\u0980'..'\u09FF' },
            )
        }
    }

    @Test
    fun helpHintNamesKrishiCallCenterInBothLanguages() {
        assertTrue(parseStrings(enStringsFile).getValue("states_help_hint").contains("16123"))
        assertTrue(parseStrings(bnStringsFile).getValue("states_help_hint").contains("১৬১২৩"))
    }

    @Test
    fun englishAndBanglaFilesDefineTheSameKeys() {
        assertEquals(parseStrings(enStringsFile).keys, parseStrings(bnStringsFile).keys)
    }

    private fun rStringId(key: String): Int = R.string::class.java.getField(key).getInt(null)

    private fun parseStrings(file: File): Map<String, String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("string")
        val map = LinkedHashMap<String, String>()
        for (i in 0 until nodes.length) {
            val el = nodes.item(i)
            val name = el.attributes?.getNamedItem("name")?.nodeValue ?: continue
            map[name] = el.textContent?.trim().orEmpty()
        }
        return map
    }
}
