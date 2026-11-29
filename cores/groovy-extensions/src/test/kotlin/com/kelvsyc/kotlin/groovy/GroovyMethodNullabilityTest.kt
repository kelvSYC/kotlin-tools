package com.kelvsyc.kotlin.groovy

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

    test("an N descriptor with a non-null R over a Nullable return fails check") {
        shouldThrow<IllegalStateException> { groovyMethod<Annotated, String>("find", emptyList()).check() }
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

    test("an ambiguous overload is available but check fails") {
        val ambiguous = groovyMethod<Annotated, Int, Int, Int>("ambiguous")
        ambiguous.isAvailable shouldBe true
        shouldThrow<IllegalStateException> { ambiguous.check() }.message shouldContain "ambiguous"
    }

    test("N descriptors check only the return") {
        shouldNotThrowAny { groovyMethod<Annotated, String?>("take", listOf(String::class)).check() }
    }

    test("type-use annotations on the return are read") {
        val e = shouldThrow<IllegalStateException> { groovyMethod<Annotated, String>("typeUseFind").check() }
        e.message shouldContain "return"
        e.message shouldContain "Nullable"
    }

    test("type-use annotations on a parameter are read") {
        val e = shouldThrow<IllegalStateException> { groovyMethod<Annotated, String?, String>("typeUseTake").check() }
        e.message shouldContain "parameter 0"
        e.message shouldContain "NonNull"
    }
})
