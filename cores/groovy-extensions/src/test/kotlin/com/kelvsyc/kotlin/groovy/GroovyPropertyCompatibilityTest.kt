package com.kelvsyc.kotlin.groovy

import groovy.lang.GroovyObject
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlin.properties.ReadWriteProperty

private val legacy = 0

/**
 * Pins the constructor of the binary-compatibility class that callers compiled against earlier releases of
 * `groovyProperty` still construct, by its exact JVM descriptor.
 */
class GroovyPropertyCompatibilityTest : FunSpec({
    fun target(): GroovyObject = evalGroovy("class Pojo { def a = 'x'; def n = null }; new Pojo()") as GroovyObject

    @Suppress("UNCHECKED_CAST")
    fun delegate(name: String, type: Class<*>, nullable: Boolean): ReadWriteProperty<GroovyObject, Any?> =
        Class.forName("com.kelvsyc.kotlin.groovy.GroovyPropertyDelegate")
            .getDeclaredConstructor(String::class.java, Class::class.java, Boolean::class.javaPrimitiveType)
            .apply { isAccessible = true }
            .newInstance(name, type, nullable) as ReadWriteProperty<GroovyObject, Any?>

    test("the legacy delegate reads, writes, casts and rejects null as before") {
        val o = target()
        val a = delegate("a", String::class.java, false)
        a.getValue(o, ::legacy) shouldBe "x"
        a.setValue(o, ::legacy, "y")
        a.getValue(o, ::legacy) shouldBe "y"
        shouldThrow<ClassCastException> { delegate("a", Int::class.javaObjectType, false).getValue(o, ::legacy) }
        shouldThrow<NullPointerException> { delegate("n", String::class.java, false).getValue(o, ::legacy) }
    }
})
