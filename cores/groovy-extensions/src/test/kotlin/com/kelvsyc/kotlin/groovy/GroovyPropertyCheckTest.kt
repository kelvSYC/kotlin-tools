package com.kelvsyc.kotlin.groovy

import groovy.lang.GroovyObject
import groovy.sql.GroovyRowResult
import groovy.util.Expando
import io.kotest.assertions.throwables.shouldNotThrowAny
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain

private val nameProp = groovyProperty<Declared, String>("name")
private var Declared.nameVar: String by nameProp
private val roAsVarProp = groovyProperty<Declared, Int>("ro")
private var Declared.roVar: Int by roAsVarProp
private val finVarProp = groovyProperty<Declared, String>("fin")
private var Declared.finVar: String by finVarProp
private val openVarProp = groovyProperty<Declared, String>("open")
private var Declared.openVar: String by openVarProp
private val roValProp = groovyProperty<Declared, Int>("ro")
private val Declared.roVal: Int by roValProp
private val sizeProp = groovyProperty<Plain, Int>("size")
private var Plain.size2: Int by sizeProp
private val strictVarProp = groovyProperty<Annotated2, String?>("strict")
private var Annotated2.strictVar: String? by strictVarProp
private val strictVarNonNullProp = groovyProperty<Annotated2, String>("strict")
private var Annotated2.strictVar2: String by strictVarNonNullProp
private val manyProp = groovyProperty<Declared, Int>("fin")
private var Declared.many: Int by manyProp

class GroovyPropertyCheckTest : FunSpec({
    val touched = listOf(Plain::class.java, Declared::class.java, Holder::class.java, WithStatic::class.java)
    afterTest { touched.forEach { removeMetaClass(it) } }

    test("a declared property is available and checks") {
        val p = groovyProperty<Declared, String>("name")
        p.isAvailable shouldBe true
        shouldNotThrowAny { p.check() }
    }

    test("a missing property is unavailable and check names it") {
        val p = groovyProperty<Declared, String>("nope")
        p.isAvailable shouldBe false
        val e = shouldThrow<IllegalStateException> { p.check() }
        e.message shouldContain "nope"
        e.message shouldContain "Declared"
    }

    test("a var facade over a getter-only property fails as read-only") {
        val e = shouldThrow<IllegalStateException> { roAsVarProp.check() }
        e.message shouldContain "read-only"
    }

    test("a var facade over a final field fails as read-only") {
        val e = shouldThrow<IllegalStateException> { finVarProp.check() }
        e.message shouldContain "read-only"
    }

    test("a var facade over a non-final field passes") {
        shouldNotThrowAny { openVarProp.check() }
    }

    test("a val facade over a read-only property passes") {
        shouldNotThrowAny { roValProp.check() }
    }

    test("a primitive int property checks against V = Int") {
        shouldNotThrowAny { groovyProperty<Declared, Int>("ro").check() }
    }

    test("an unrelated declared type fails") {
        val e = shouldThrow<IllegalStateException> { groovyProperty<Declared, Int>("name").check() }
        e.message shouldContain "type"
        e.message shouldContain "java.lang.String"
        e.message shouldContain "java.lang.Integer"
    }

    test("a related type passes") {
        shouldNotThrowAny { groovyProperty<Declared, CharSequence>("name").check() }
    }

    test("a closure getter's Object type skips the type check") {
        addMethods(Plain::class.java, "getTag = { -> 'x' }")
        shouldNotThrowAny { groovyProperty<Plain, String>("tag").check() }
    }

    test("a runtime-added value property is writable for a var facade") {
        addMethods(Plain::class.java, "size = 3")
        shouldNotThrowAny { sizeProp.check() }
    }

    test("a property declared later becomes available") {
        val p = groovyProperty<Plain, String>("late")
        p.isAvailable shouldBe false
        addMethods(Plain::class.java, "getLate = { -> 'l' }")
        p.isAvailable shouldBe true
    }

    test("static descriptors need a static property") {
        addMethods(Holder::class.java, "getInst = { -> 'i' }")
        val p = groovyStaticProperty<Holder, String>("inst")
        val e = shouldThrow<IllegalStateException> { p.check() }
        e.message shouldContain "static"
        p.isAvailable shouldBe false
    }

    test("a static descriptor over a static property checks") {
        addMethods(Holder::class.java, "static.getKind = { -> 'k' }")
        val p = groovyStaticProperty<Holder, String>("kind")
        p.isAvailable shouldBe true
        shouldNotThrowAny { p.check() }
        shouldNotThrowAny { groovyStaticProperty<WithStatic, Int>("count").check() }
    }

    test("map-type receivers point to a sample check") {
        val p = groovyProperty<GroovyRowResult, String>("x")
        p.isAvailable shouldBe false
        shouldThrow<IllegalStateException> { p.check() }.message shouldContain "check against a sample"
    }

    test("Expando receivers point to a sample check") {
        val p = groovyProperty<Expando, String>("x")
        p.isAvailable shouldBe false
        shouldThrow<IllegalStateException> { p.check() }.message shouldContain "check against a sample"
    }

    test("a static descriptor on an Expando type is not sent to a sample check") {
        val e = shouldThrow<IllegalStateException> { groovyStaticProperty<Expando, String>("x").check() }
        e.message shouldNotContain "check against a sample"
    }

    test("a declared GString property is related to String") {
        shouldNotThrowAny { groovyProperty<Greeting, String>("text").check() }
    }

    test("GroovyObject receivers fail with a clear message") {
        val e = shouldThrow<IllegalStateException> { groovyProperty<GroovyObject, String>("name").check() }
        e.message shouldContain "name"
        e.message shouldContain "GroovyObject"
    }

    test("a Nullable getter with a non-null V fails") {
        val e = shouldThrow<IllegalStateException> { groovyProperty<Annotated2, String>("maybe").check() }
        e.message shouldContain "getter"
        e.message shouldContain "Nullable"
        shouldNotThrowAny { groovyProperty<Annotated2, String?>("maybe").check() }
    }

    test("a NonNull setter with a nullable var fails") {
        val e = shouldThrow<IllegalStateException> { strictVarProp.check() }
        e.message shouldContain "setter"
        e.message shouldContain "NonNull"
        shouldNotThrowAny { strictVarNonNullProp.check() }
    }

    test("a Nullable field with a non-null V fails") {
        val e = shouldThrow<IllegalStateException> { groovyProperty<Annotated2, String>("loose").check() }
        e.message shouldContain "field"
        e.message shouldContain "Nullable"
        shouldNotThrowAny { groovyProperty<Annotated2, String?>("loose").check() }
    }

    test("check with no name known fails") {
        shouldThrow<IllegalStateException> { groovyProperty<Plain, String>().check() }
    }

    test("several problems are reported together") {
        val e = shouldThrow<IllegalStateException> { manyProp.check() }
        e.message shouldContain "read-only"
        e.message shouldContain "type"
    }
})
