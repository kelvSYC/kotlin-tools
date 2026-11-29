package com.kelvsyc.kotlin.groovy

import groovy.lang.MissingPropertyException
import groovy.lang.ReadOnlyPropertyException
import groovy.sql.GroovyRowResult
import groovy.util.Expando
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import java.io.File

val Plain.color: String by groovyProperty()
var Plain.size: Int by groovyProperty()
var Plain.color2: String by groovyProperty()
val Plain.missing: String by groovyProperty()
val Plain.nonNull: String by groovyProperty()
val Plain.wrongType: Int by groovyProperty("color")
val GroovyRowResult.firstName: String by groovyProperty("first_name")
val Map<String, Any?>.title: String? by groovyProperty()
val Expando.nick: String by groovyProperty()
val File.text: String by groovyProperty()
private val unnamed = groovyProperty<Plain, String>()
val Plain.label: String by unnamed

val alpha = 1
val beta = 2
var gamma = 1
val gammaVal = 1

class GroovyPropertyAccessTest : FunSpec({
    afterTest { removeMetaClass(Plain::class.java) }

    test("reads a runtime-added getter on a plain class") {
        addMethods(Plain::class.java, "getColor = { -> 'red' }")
        Plain().color shouldBe "red"
    }

    test("writes a runtime-added value property, per object") {
        addMethods(Plain::class.java, "size = 3")
        val a = Plain()
        a.size = 4
        a.size shouldBe 4
        Plain().size shouldBe 3
    }

    test("reads a GroovyRowResult column regardless of case") {
        GroovyRowResult(mapOf("FIRST_NAME" to "Ada")).firstName shouldBe "Ada"
    }

    test("reads a map key, and a missing key as null") {
        mapOf("title" to "T").title shouldBe "T"
        emptyMap<String, Any?>().title.shouldBeNull()
    }

    test("reads an Expando property") {
        Expando(mutableMapOf<Any?, Any?>("nick" to "x")).nick shouldBe "x"
    }

    test("reads a GDK property") {
        val file = File.createTempFile("groovy-property", ".txt")
        try {
            file.writeText("hi")
            file.text shouldBe "hi"
        } finally {
            file.delete()
        }
    }

    test("converts a GString value to String") {
        addMethods(Plain::class.java, "getColor = { -> \"r\${1}\" }")
        Plain().color shouldBe "r1"
    }

    test("a missing property fails with MissingPropertyException") {
        shouldThrow<MissingPropertyException> { Plain().missing }
    }

    test("writing a read-only property fails with ReadOnlyPropertyException") {
        addMethods(Plain::class.java, "getColor2 = { -> 'x' }")
        shouldThrow<ReadOnlyPropertyException> { Plain().color2 = "y" }
    }

    test("null into a non-null property fails with NullPointerException naming it") {
        addMethods(Plain::class.java, "getNonNull = { -> null }")
        shouldThrow<NullPointerException> { Plain().nonNull }.message shouldContain "nonNull"
    }

    test("a value of the wrong type fails with ClassCastException") {
        addMethods(Plain::class.java, "getColor = { -> 'red' }")
        shouldThrow<ClassCastException> { Plain().wrongType }
    }

    test("a descriptor without a name binds the Kotlin property's name") {
        addMethods(Plain::class.java, "getLabel = { -> 'L' }")
        Plain().label shouldBe "L"
        unnamed.name shouldBe "label"
    }

    test("rebinding a descriptor to a different property fails") {
        val d = groovyProperty<Plain, String>()
        d.provideDelegate(null, ::alpha)
        shouldThrow<IllegalStateException> { d.provideDelegate(null, ::beta) }
    }

    test("binding records a var") {
        val d = groovyProperty<Plain, String>("gamma")
        d.provideDelegate(null, ::gamma)
        shouldThrow<IllegalStateException> { d.provideDelegate(null, ::gammaVal) }
    }
})
