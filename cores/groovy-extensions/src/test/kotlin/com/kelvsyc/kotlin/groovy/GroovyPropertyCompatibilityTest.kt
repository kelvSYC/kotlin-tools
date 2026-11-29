package com.kelvsyc.kotlin.groovy

import groovy.lang.GroovyObject
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class GroovyPropertyCompatibilityTest : FunSpec({
    fun target(): GroovyObject = evalGroovy("class Pojo { def a = 'x'; def n = null }; new Pojo()") as GroovyObject

    test("the legacy delegate reads, writes, casts and rejects null as before") {
        val o = target()
        val a = GroovyPropertyDelegate<String>("a", String::class.java, false)
        a.getValue(o, ::legacy) shouldBe "x"
        a.setValue(o, ::legacy, "y")
        a.getValue(o, ::legacy) shouldBe "y"
        val wrongType = GroovyPropertyDelegate<Int>("a", Int::class.javaObjectType, false)
        shouldThrow<ClassCastException> { wrongType.getValue(o, ::legacy) }
        val nullValue = GroovyPropertyDelegate<String>("n", String::class.java, false)
        shouldThrow<NullPointerException> { nullValue.getValue(o, ::legacy) }
    }
})

private val legacy = 0
