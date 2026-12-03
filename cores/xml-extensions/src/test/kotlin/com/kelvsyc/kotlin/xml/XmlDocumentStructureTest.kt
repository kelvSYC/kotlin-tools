package com.kelvsyc.kotlin.xml

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.io.StringReader
import javax.xml.stream.XMLStreamException

class XmlDocumentStructureTest : FunSpec({
    val parsers = mapOf<String, (String) -> XmlElement>(
        "String" to { it.parseXml() },
        "Reader" to { StringReader(it).parseXml() },
        "InputStream" to { it.byteInputStream().parseXml() },
    )

    val trailingContent = listOf("<a/>junk", "<a/><b/>", "<a></a><a></a>", "<a/>]]>")
    val noRootElement = listOf("", "   ", "<!-- only a comment -->", "<?xml version=\"1.0\"?>", "<?pi data?>")
    val allowedEpilogue = listOf(
        "<a/>",
        "<a/>\n  \n",
        "<a/><!-- trailing comment -->",
        "<a/><?pi data?>",
        "<?xml version=\"1.0\"?>\n<!-- c --><?pi?>\n<a/>\n<!-- c -->\n",
    )

    parsers.forEach { (kind, parse) ->
        context("$kind.parseXml") {
            trailingContent.forEach { xml ->
                test("rejects content after the root element: $xml") {
                    shouldThrow<XMLStreamException> { parse(xml) }
                }
            }
            noRootElement.forEach { xml ->
                test("rejects a document with no root element: '$xml'") {
                    shouldThrow<XMLStreamException> { parse(xml) }
                }
            }
            allowedEpilogue.forEach { xml ->
                test("accepts whitespace, comments and processing instructions around the root: $xml") {
                    parse(xml).name.localPart shouldBe "a"
                }
            }
        }
    }
})
