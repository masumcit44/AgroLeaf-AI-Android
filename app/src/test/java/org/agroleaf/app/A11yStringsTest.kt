package org.agroleaf.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class A11yStringsTest {

    private val values = File("src/main/res/values")
    private val valuesBn = File("src/main/res/values-bn")

    @Test
    fun englishAndBanglaStringResourcesHaveIdenticalKeysAndNoEmptyValues() {
        val english = readStrings(values)
        val bangla = readStrings(valuesBn)

        assertEquals("English and Bangla string resource keys differ", english.keys, bangla.keys)
        (english.entries + bangla.entries).forEach { (name, value) ->
            assertFalse("String resource $name is empty", value.isBlank())
        }
    }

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
