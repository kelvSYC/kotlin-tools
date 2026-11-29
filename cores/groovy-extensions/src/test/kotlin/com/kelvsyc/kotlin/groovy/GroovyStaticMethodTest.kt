package com.kelvsyc.kotlin.groovy

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain

private val makeMethod = groovyStaticMethod<Companioned, String>("make")

private fun Companioned.Companion.make(): String = makeMethod()

class GroovyStaticMethodTest : FunSpec({
    afterTest { removeMetaClass(Companioned::class.java) }

    test("a companion facade calls a Groovy-side static addition") {
        addMethods(Companioned::class.java, "static.make = { -> 'made' }")
        Companioned.make() shouldBe "made"
    }

    test("a static descriptor with one argument") {
        addMethods(Companioned::class.java, "static.twice = { int n -> n * 2 }")
        groovyStaticMethod<Companioned, Int, Int>("twice")(21) shouldBe 42
    }

    test("a static descriptor with two arguments") {
        addMethods(Companioned::class.java, "static.join2 = { String a, int b -> a + b }")
        groovyStaticMethod<Companioned, String, Int, String>("join2")("a", 1) shouldBe "a1"
    }

    test("a static descriptor with three arguments") {
        addMethods(Companioned::class.java, "static.join3 = { String a, int b, String c -> a + b + c }")
        groovyStaticMethod<Companioned, String, Int, String, String>("join3")("a", 1, "b") shouldBe "a1b"
    }

    test("a static descriptor calls a real JVM static") {
        groovyStaticMethod<String, Int, String>("valueOf")(5) shouldBe "5"
    }

    test("a static N descriptor") {
        addMethods(Companioned::class.java, "static.four = { String a, int b, String c, int d -> a + b + c + d }")
        val four = groovyStaticMethod<Companioned, String>(
            "four",
            listOf(String::class, Int::class, String::class, Int::class),
        )
        four("a", 1, "b", 2) shouldBe "a1b2"
        val tooFew = shouldThrow<IllegalArgumentException> { four("a", 1, "b") }
        tooFew.message shouldContain "four"
        tooFew.message shouldContain "takes 4 arguments but got 3"
        val tooMany = shouldThrow<IllegalArgumentException> { four("a", 1, "b", 2, "c") }
        tooMany.message shouldContain "takes 4 arguments but got 5"
    }
})
