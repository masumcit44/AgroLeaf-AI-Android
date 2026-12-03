package org.agroleaf.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class A11yStringsTest {

    private val values = File("src/main/res/values")
    private val valuesBn = File("src/main/res/values-bn")

    @Test
    fun englishAndBanglaStringResourcesHaveIdenticalKeysAndNoEmptyValues() {
        val english = readStrings(values).filterKeys { it !in nonTranslatable(values) }
        val bangla = readStrings(valuesBn)

        assertTrue("Non-translatable keys must not be copied into values-bn",
            nonTranslatable(valuesBn).isEmpty())

        assertEquals("English and Bangla string resource keys differ", english.keys, bangla.keys)
        (english.entries + bangla.entries).forEach { (name, value) ->
            assertFalse("String resource $name is empty", value.isBlank())
        }
    }

    private fun stringElements(directory: File): List<Element> =
        directory.listFiles { file -> file.isFile && file.name.startsWith("strings") && file.extension == "xml" }
            .orEmpty()
            .flatMap { file ->
                val strings = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
                    .getElementsByTagName("string")
                (0 until strings.length).map { strings.item(it) as Element }
            }

    private fun nonTranslatable(directory: File): Set<String> =
        stringElements(directory).filter { it.getAttribute("translatable") == "false" }
            .map { it.getAttribute("name") }.toSet()

    private fun readStrings(directory: File): Map<String, String> =
        directory.listFiles { file -> file.isFile && file.name.startsWith("strings") && file.extension == "xml" }
            .orEmpty()
            .flatMap { file ->
                val document = DocumentBuilderFactory.newInstance()
                    .newDocumentBuilder()
                    .parse(file)
                val strings = document.getElementsByTagName("string")
                (0 until strings.length).map { index ->
                    val element = strings.item(index) as Element
                    element.getAttribute("name") to element.textContent
                }
            }
            .toMap()
}
