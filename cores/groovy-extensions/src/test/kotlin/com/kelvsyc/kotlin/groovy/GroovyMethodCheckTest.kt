package com.kelvsyc.kotlin.groovy

import groovy.lang.GroovyObject
import groovy.lang.MissingMethodException
import io.kotest.assertions.throwables.shouldNotThrowAny
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain

class GroovyMethodCheckTest : FunSpec({
    val touched = listOf(Target::class.java, Companioned::class.java, Vararger::class.java, String::class.java)
    afterTest { touched.forEach { removeMetaClass(it) } }

    test("a runtime-added method is available and checks") {
        addMethods(Target::class.java, "pad = { int n -> 'p' + n }")
        val pad = groovyMethod<Target, Int, String>("pad")
        pad.isAvailable shouldBe true
        shouldNotThrowAny { pad.check() }
    }

    test("a missing method is unavailable and check throws") {
        val nope = groovyMethod<Target, String>("nope")
        nope.isAvailable shouldBe false
        val e = shouldThrow<IllegalStateException> { nope.check() }
        e.message shouldContain "nope"
        e.message shouldContain "Target"
    }

    test("wrong argument types are unavailable") {
        addMethods(Target::class.java, "pad = { int n -> 'p' + n }")
        groovyMethod<Target, String, String>("pad").isAvailable shouldBe false
    }

    test("boxing: an Int argument matches an int parameter") {
        addMethods(Target::class.java, "pad = { int n -> 'p' + n }")
        groovyMethod<Target, Int, String>("pad").isAvailable shouldBe true
    }

    test("widening: an Int argument matches a long parameter") {
        addMethods(Target::class.java, "takesLong = { long n -> 'L' }")
        groovyMethod<Target, Int, String>("takesLong").isAvailable shouldBe true
    }

    test("an Int? argument passes the check but null into an int parameter fails") {
        addMethods(Target::class.java, "pad = { int n -> 'p' + n }")
        val pad = groovyMethod<Target, Int?, String>("pad")
        pad.isAvailable shouldBe true
        shouldThrow<MissingMethodException> { pad(Target(), null) }
    }

    test("an Any? argument does not match a String parameter") {
        addMethods(Target::class.java, "takesStr = { String s -> s }")
        groovyMethod<Target, Any?, String>("takesStr").isAvailable shouldBe false
    }

    test("a method added only to a subclass's metaclass is not found on a supertype") {
        addMethods(String::class.java, "pad = { int n -> 'p' + n }")
        groovyMethod<CharSequence, Int, String>("pad").isAvailable shouldBe false
        groovyMethod<CharSequence, String>("reverse").isAvailable shouldBe true
    }

    test("varargs are found with element types and with the array type") {
        groovyMethod<Vararger, Array<String>, String>("join").isAvailable shouldBe true
        groovyMethod<Vararger, String>("join", listOf(String::class, String::class)).isAvailable shouldBe true
    }

    test("a method declared later becomes available") {
        val pad = groovyMethod<Target, Int, String>("pad")
        pad.isAvailable shouldBe false
        addMethods(Target::class.java, "pad = { int n -> 'p' + n }")
        pad.isAvailable shouldBe true
    }

    test("removing and re-adding the metaclass is followed") {
        val pad = groovyMethod<Target, Int, String>("pad")
        addMethods(Target::class.java, "pad = { int n -> 'p' + n }")
        pad.isAvailable shouldBe true
        removeMetaClass(Target::class.java)
        pad.isAvailable shouldBe false
        addMethods(Target::class.java, "pad = { int n -> 'p' + n }")
        pad.isAvailable shouldBe true
    }

    test("a static descriptor rejects an instance-only method") {
        addMethods(Target::class.java, "shout = { -> 'HEY' }")
        val shout = groovyStaticMethod<Target, String>("shout")
        shout.isAvailable shouldBe false
        shouldThrow<IllegalStateException> { shout.check() }.message shouldContain "static"
    }

    test("an instance descriptor accepts a static method") {
        addMethods(Companioned::class.java, "static.make = { -> 'made' }")
        groovyMethod<Companioned, String>("make").isAvailable shouldBe true
    }

    test("a static descriptor is available for a static method") {
        addMethods(Companioned::class.java, "static.make = { -> 'made' }")
        groovyStaticMethod<Companioned, String>("make").isAvailable shouldBe true
    }

    test("methodMissing is invisible to the check but the call works") {
        val d = evalGroovy("class D { def methodMissing(String n, a) { n } }; new D()") as GroovyObject
        val x = groovyMethod<GroovyObject, String>("x")
        x.isAvailable shouldBe false
        x(d) shouldBe "x"
    }
})
