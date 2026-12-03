package com.kelvsyc.kotlin.moshi

import com.squareup.moshi.JsonEncodingException
import com.squareup.moshi.JsonReader
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import okio.Buffer

class ParseJsonTest : FunSpec({
    val trailing = listOf(
        """{"a":1} garbage""",
        """{"a":1}{"b":2}""",
        """[1] ]""",
        """1 2""",
    )

    context("String.parseJson rejects content after the document") {
        trailing.forEach { json ->
            test(json) {
                shouldThrow<JsonEncodingException> { json.parseJson() }
            }
        }
    }

    context("BufferedSource.parseJson rejects content after the document") {
        trailing.forEach { json ->
            test(json) {
                shouldThrow<JsonEncodingException> { Buffer().writeUtf8(json).parseJson() }
            }
        }
    }

    context("InputStream.parseJson rejects content after the document") {
        trailing.forEach { json ->
            test(json) {
                shouldThrow<JsonEncodingException> { json.byteInputStream().parseJson() }
            }
        }
    }

    test("trailing whitespace is allowed") {
        "{\"a\":1}\n  \n".parseJson() shouldBe JsonObject(mapOf("a" to JsonNumber(1.0)))
    }

    test("JsonValueAdapter reads one value from a reader positioned mid-stream") {
        val reader = JsonReader.of(Buffer().writeUtf8("""[{"a":1}, 2]"""))
        reader.beginArray()
        JsonValueAdapter().fromJson(reader) shouldBe JsonObject(mapOf("a" to JsonNumber(1.0)))
        reader.nextInt() shouldBe 2
        reader.endArray()
    }
})
