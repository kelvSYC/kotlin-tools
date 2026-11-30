package com.kelvsyc.kotlin.groovy

import io.kotest.core.spec.style.FunSpec
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain

private val Holder.Companion.kind: String by groovyStaticProperty<Holder, String>("kind")
private var Holder.Companion.level: Int by groovyStaticProperty<Holder, Int>("level")
private val Holder.Companion.nonNull: String by groovyStaticProperty<Holder, String>("nonNull")
private val WithStatic.Companion.countViaGroovy: Int by groovyStaticProperty<WithStatic, Int>("count")

class GroovyStaticPropertyTest : FunSpec({
    afterTest { removeMetaClass(Holder::class.java) }

    test("reads a static runtime-added getter through the companion") {
        addMethods(Holder::class.java, "static.getKind = { -> 'k' }")
        Holder.kind shouldBe "k"
    }

    test("writes a static property through the companion") {
        // A static value property isn't supported by ExpandoMetaClass; a static getter/setter pair is.
        addMethods(
            Holder::class.java,
            "def box = [v: 1]; static.getLevel = { -> box.v }; static.setLevel = { x -> box.v = x }",
        )
        Holder.level = 5
        Holder.level shouldBe 5
    }

    test("reads a real JVM static property") {
        WithStatic.countViaGroovy shouldBe 7
    }

    test("null into a non-null static facade fails naming the property") {
        addMethods(Holder::class.java, "static.getNonNull = { -> null }")
        val e = shouldThrow<NullPointerException> { Holder.nonNull }
        e.message shouldContain "nonNull"
    }
})
