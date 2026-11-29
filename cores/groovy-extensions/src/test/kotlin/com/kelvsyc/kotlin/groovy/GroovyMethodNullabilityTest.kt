package com.kelvsyc.kotlin.groovy

import groovy.lang.GroovyObject
import io.kotest.assertions.throwables.shouldNotThrowAny
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain

class GroovyMethodNullabilityTest : FunSpec({
    afterTest { removeMetaClass(Target::class.java) }

    test("a Nullable return with a non-null R fails check") {
        val e = shouldThrow<IllegalStateException> { groovyMethod<Annotated, String>("find").check() }
        e.message shouldContain "return"
        e.message shouldContain "Nullable"
    }

    test("a Nullable return with a nullable R passes") {
        shouldNotThrowAny { groovyMethod<Annotated, String?>("find").check() }
    }

    test("a NonNull parameter with a nullable argument fails check") {
        val e = shouldThrow<IllegalStateException> { groovyMethod<Annotated, String?, String>("take").check() }
        e.message shouldContain "parameter 0"
        e.message shouldContain "NonNull"
    }

    test("NotNull is recognized") {
        val e = shouldThrow<IllegalStateException> { groovyMethod<Annotated, String?, String>("takeNotNull").check() }
        e.message shouldContain "parameter 0"
        e.message shouldContain "NotNull"
    }

    test("a NonNull parameter with a non-null argument passes") {
        shouldNotThrowAny { groovyMethod<Annotated, String, String>("take").check() }
    }

    test("a Nullable parameter with a non-null argument passes") {
        shouldNotThrowAny { groovyMethod<Annotated, String, String?>("lenient").check() }
    }

    test("all contradictions are reported in one failure") {
        val e = shouldThrow<IllegalStateException> { groovyMethod<Annotated, String?, String>("both").check() }
        e.message shouldContain "return"
        e.message shouldContain "parameter 0"
    }

    test("unannotated methods pass") {
        shouldNotThrowAny { groovyMethod<Annotated, String>("plain").check() }
    }

    test("closure-backed methods pass") {
        addMethods(Target::class.java, "maybe = { -> null }")
        val maybe = groovyMethod<Target, String>("maybe")
        shouldNotThrowAny { maybe.check() }
        shouldThrow<NullPointerException> { maybe(Target()) }
    }

    test("nullability does not affect isAvailable") {
        groovyMethod<Annotated, String>("find").isAvailable shouldBe true
    }

    test("an ambiguous overload skips the hints instead of throwing") {
        shouldNotThrowAny { groovyMethod<Annotated, Int, Int, Int>("ambiguous").check() }
    }

    test("N descriptors check only the return") {
        shouldNotThrowAny { groovyMethod<Annotated, String?>("take", listOf(String::class)).check() }
    }

    test("type-use annotations are read").config(
        enabled = System.getProperty("groovy.expected.major").toInt() >= 4,
    ) {
        val type = evalGroovy(
            """
            import java.lang.annotation.*
            @Retention(RetentionPolicy.RUNTIME) @Target(ElementType.TYPE_USE) @interface Nullable {}
            class TU { @Nullable String f() { null } }
            TU
            """.trimIndent(),
        ) as Class<*>
        val method = (type.getDeclaredConstructor().newInstance() as GroovyObject).metaClass.pickMethod("f", arrayOf())
        nullnessHints(method)!!.first shouldBe Nullness.NULLABLE
    }
})
