package com.kelvsyc.kotlin.groovy

import groovy.lang.GroovyObject
import groovy.lang.MissingMethodException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain

class GroovyMethodCallTest : FunSpec({
    afterTest { removeMetaClass(Target::class.java) }

    test("calls a runtime-added method with no arguments") {
        addMethods(Target::class.java, "shout = { -> 'HI!' }")
        groovyMethod<Target, String>("shout")(Target()) shouldBe "HI!"
    }

    test("calls a runtime-added method with one argument") {
        addMethods(Target::class.java, "cat = { String a -> a + '!' }")
        groovyMethod<Target, String, String>("cat")(Target(), "x") shouldBe "x!"
    }

    test("calls a runtime-added method with two arguments") {
        addMethods(Target::class.java, "cat = { String a, int b -> a + b }")
        groovyMethod<Target, String, Int, String>("cat")(Target(), "x", 1) shouldBe "x1"
    }

    test("calls a runtime-added method with three arguments") {
        addMethods(Target::class.java, "cat = { String a, int b, String c -> a + b + c }")
        groovyMethod<Target, String, Int, String, String>("cat")(Target(), "x", 1, "y") shouldBe "x1y"
    }

    test("calls a GDK method") {
        groovyMethod<String, String>("reverse")("abc") shouldBe "cba"
    }

    test("calls a real Java method") {
        groovyMethod<String, String>("toUpperCase")("a") shouldBe "A"
    }

    test("calls a method declared by a GroovyObject's class") {
        val g = evalGroovy("class G { def hi() { 'hi' } }; new G()") as GroovyObject
        groovyMethod<GroovyObject, String>("hi")(g) shouldBe "hi"
    }

    test("passes a named-argument map first") {
        addMethods(Target::class.java, "configure = { Map o, String n -> \"\$n:\${o.port}\" }")
        groovyMethod<Target, Map<String, Any?>, String, String>("configure")(Target(), mapOf("port" to 80), "x") shouldBe
            "x:80"
    }

    test("a GString result converts to String") {
        addMethods(Target::class.java, "greet = { String n -> \"hi \$n\" }")
        groovyMethod<Target, String, String>("greet")(Target(), "x") shouldBe "hi x"
    }

    test("passes a single array argument to varargs as one argument") {
        groovyMethod<Vararger, Array<String>, String>("join")(Vararger(), arrayOf("a", "b")) shouldBe "a,b"
    }

    test("MissingMethodException propagates") {
        shouldThrow<MissingMethodException> { groovyMethod<Target, String>("nope")(Target()) }
    }

    test("a result of the wrong type fails with ClassCastException") {
        addMethods(Target::class.java, "n = { -> 1 }")
        shouldThrow<ClassCastException> { groovyMethod<Target, String>("n")(Target()) }
    }

    test("an int result read as Long fails with ClassCastException") {
        addMethods(Target::class.java, "n = { -> 1 }")
        shouldThrow<ClassCastException> { groovyMethod<Target, Long>("n")(Target()) }
    }

    test("null into a non-null result fails with NullPointerException") {
        addMethods(Target::class.java, "nothing = { -> null }")
        val e = shouldThrow<NullPointerException> { groovyMethod<Target, String>("nothing")(Target()) }
        e.message shouldContain "nothing"
    }

    test("null into a nullable result is null") {
        addMethods(Target::class.java, "nothing = { -> null }")
        groovyMethod<Target, String?>("nothing")(Target()).shouldBeNull()
    }

    test("Unit over a real void method returns Unit") {
        val list = arrayListOf(1, 2)
        groovyMethod<ArrayList<Int>, Unit>("clear")(list) shouldBe Unit
        list.isEmpty() shouldBe true
    }

    test("Unit discards the result") {
        addMethods(Target::class.java, "n = { -> 1 }; nothing = { -> null }")
        groovyMethod<Target, Unit>("n")(Target()) shouldBe Unit
        groovyMethod<Target, Unit>("nothing")(Target()) shouldBe Unit
    }

    test("an N descriptor calls a four-argument method") {
        addMethods(Target::class.java, "four = { a, b, c, d -> \"\$a\$b\$c\$d\" }")
        val four = groovyMethod<Target, String>(
            "four",
            listOf(String::class, Int::class, String::class, Int::class),
        )
        four(Target(), "a", 1, "b", 2) shouldBe "a1b2"
    }

    test("an N descriptor rejects the wrong argument count") {
        val four = groovyMethod<Target, String>(
            "four",
            listOf(String::class, Int::class, String::class, Int::class),
        )
        val tooFew = shouldThrow<IllegalArgumentException> { four(Target(), "a", 1, "b") }
        tooFew.message shouldContain "four"
        tooFew.message shouldContain "takes 4 arguments but got 3"
        val tooMany = shouldThrow<IllegalArgumentException> { four(Target(), "a", 1, "b", 2, "c") }
        tooMany.message shouldContain "takes 4 arguments but got 5"
    }

    test("an N descriptor with element types calls varargs") {
        groovyMethod<Vararger, String>("join", listOf(String::class, String::class))(Vararger(), "a", "b") shouldBe "a,b"
    }
})
