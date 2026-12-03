package com.kelvsyc.kotlin.snakeyaml

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.snakeyaml.engine.v2.exceptions.DuplicateKeyException
import java.io.StringReader

class YamlMappingKeysTest : FunSpec({
    test("duplicate keys are rejected") {
        val e = shouldThrow<DuplicateKeyException> { "a: 1\na: 2".parseYaml() }
        e.message shouldContain "a"
    }

    test("duplicate keys are rejected by the Reader parser") {
        shouldThrow<DuplicateKeyException> { StringReader("a: 1\na: 2").parseYaml() }
    }

    test("duplicate keys are rejected by the InputStream parser") {
        shouldThrow<DuplicateKeyException> { "a: 1\na: 2".byteInputStream().parseYaml() }
    }

    test("duplicate keys in a nested mapping are rejected") {
        shouldThrow<DuplicateKeyException> { "outer:\n  a: 1\n  a: 2".parseYaml() }
    }

    test("differently quoted spellings of the same key are duplicates") {
        shouldThrow<DuplicateKeyException> { "a: 1\n'a': 2".parseYaml() }
    }

    test("keys that collapse to the same string are rejected") {
        shouldThrow<DuplicateKeyException> { "1: a\n\"1\": b".parseYaml() }
    }

    test("the same key in different mappings is allowed") {
        "x: {a: 1}\ny: {a: 2}".parseYaml() shouldBe YamlMapping(
            mapOf(
                "x" to YamlMapping(mapOf("a" to YamlScalar("1"))),
                "y" to YamlMapping(mapOf("a" to YamlScalar("2"))),
            )
        )
    }
})
