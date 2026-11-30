package com.kelvsyc.kotlin.groovy

import groovy.lang.GroovyObject
import groovy.sql.GroovyRowResult
import groovy.util.ConfigObject
import groovy.util.Expando
import io.kotest.assertions.throwables.shouldNotThrowAny
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.codehaus.groovy.runtime.GStringImpl
import org.codehaus.groovy.runtime.InvokerHelper

private val roPerObjectProp = groovyProperty<Plain, Int>("extra")
// Binding-only: delegating here makes the descriptor a var, which the sample checks need.
private var Plain.extraVar: Int by roPerObjectProp

class GroovyPropertySampleCheckTest : FunSpec({
    afterTest { removeMetaClass(Plain::class.java) }

    test("a sample check never runs a getter or propertyMissing") {
        val counters = evalGroovy(
            """
            class Counting {
                static int getterCalls = 0
                static int missingCalls = 0
                def getWatched() { getterCalls++; 'x' }
                def propertyMissing(String n) { missingCalls++; 'm' }
            }
            Counting
            """.trimIndent(),
        ) as Class<*>
        val sample = counters.getDeclaredConstructor().newInstance() as GroovyObject
        shouldNotThrowAny { groovyProperty<GroovyObject, String>("watched").check(sample) }
        shouldThrow<IllegalStateException> { groovyProperty<GroovyObject, String>("absent").check(sample) }
        InvokerHelper.getProperty(counters, "getterCalls") shouldBe 0
        InvokerHelper.getProperty(counters, "missingCalls") shouldBe 0
    }

    test("a GroovyRowResult sample with the column passes, regardless of case") {
        val sample = GroovyRowResult(mapOf("FIRST_NAME" to "Ann"))
        shouldNotThrowAny { groovyProperty<GroovyRowResult, String>("first_name").check(sample) }
    }

    test("a misspelled column fails") {
        val sample = GroovyRowResult(mapOf("FIRST_NAME" to "Ann"))
        val e = shouldThrow<IllegalStateException> {
            groovyProperty<GroovyRowResult, String>("first_nmae").check(sample)
        }
        e.message shouldContain "no key"
    }

    test("a null value with a non-null V fails, and passes with a nullable V") {
        val sample = GroovyRowResult(mapOf("NAME" to null))
        val e = shouldThrow<IllegalStateException> { groovyProperty<GroovyRowResult, String>("name").check(sample) }
        e.message shouldContain "null"
        shouldNotThrowAny { groovyProperty<GroovyRowResult, String?>("name").check(sample) }
    }

    test("a column present with a null value counts as present") {
        val sample = GroovyRowResult(mapOf("NAME" to null))
        val e = shouldThrow<IllegalStateException> { groovyProperty<GroovyRowResult, String?>("zip").check(sample) }
        e.message shouldContain "no key"
        shouldNotThrowAny { groovyProperty<GroovyRowResult, String?>("name").check(sample) }
    }

    test("a wrong value type fails") {
        val sample = mapOf("age" to "x")
        val e = shouldThrow<IllegalStateException> { groovyProperty<Map<String, Any?>, Int>("age").check(sample) }
        e.message shouldContain "type"
    }

    test("a GString value passes for String") {
        val sample = mapOf("greeting" to GStringImpl(emptyArray(), arrayOf("hi")))
        shouldNotThrowAny { groovyProperty<Map<String, Any?>, String>("greeting").check(sample) }
    }

    test("an Expando sample is checked by its properties") {
        val sample = Expando().apply { setProperty("here", 1) }
        shouldNotThrowAny { groovyProperty<Expando, Int>("here").check(sample) }
        val e = shouldThrow<IllegalStateException> { groovyProperty<Expando, Int>("gone").check(sample) }
        e.message shouldContain "no key"
    }

    test("a per-object runtime property is found through the sample's metaclass") {
        val p = Plain()
        evalGroovy("p.metaClass.extra = 5", "p" to p)
        shouldNotThrowAny { groovyProperty<Plain, Int>("extra").check(p) }
        shouldThrow<IllegalStateException> { groovyProperty<Plain, Int>("extra").check() }
    }

    test("a ConfigObject sample is not mutated by the check") {
        val sample = ConfigObject()
        shouldThrow<IllegalStateException> { groovyProperty<ConfigObject, Any?>("zz").check(sample) }
        sample.isEmpty() shouldBe true
    }

    test("a GroovyObject sample whose class declares the property passes") {
        val sample = evalGroovy("class G { String name = 'n' }; new G()") as GroovyObject
        shouldNotThrowAny { groovyProperty<GroovyObject, String>("name").check(sample) }
    }

    test("a var facade over a getter-only per-object property fails as read-only") {
        val p = Plain()
        evalGroovy("p.metaClass.getExtra = { -> 5 }", "p" to p)
        val e = shouldThrow<IllegalStateException> { roPerObjectProp.check(p) }
        e.message shouldContain "read-only"
    }
})
