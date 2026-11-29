package com.kelvsyc.kotlin.groovy

import groovy.lang.GString
import groovy.lang.GroovySystem
import groovy.lang.GroovyRuntimeException
import groovy.lang.MetaMethod
import org.codehaus.groovy.reflection.CachedMethod
import org.codehaus.groovy.runtime.InvokerHelper
import java.lang.reflect.AnnotatedElement

/**
 * What a method descriptor knows about the Groovy method it calls: its [name], the [receiverType] it is looked up on,
 * and the Kotlin-side types and nullability of its arguments and result. The types are captured by the factories, since
 * a class's type parameters can't be reified. [argumentNullability] is `null` when unknown.
 */
@PublishedApi
internal class GroovyMethodSignature(
    val name: String,
    val receiverType: Class<*>,
    val argumentTypes: List<Class<*>>,
    val argumentNullability: List<Boolean>?,
    val returnType: Class<*>,
    val returnNullable: Boolean,
    val isStatic: Boolean,
) {
    /**
     * Whether the metaclass of the receiver type currently has a method of this name accepting the argument types
     * (and, for a static signature, a static one). Computed on every read from the live metaclass registry.
     */
    val isAvailable: Boolean
        get() {
            val metaClass = GroovySystem.getMetaClassRegistry().getMetaClass(receiverType)
            val candidates = try {
                metaClass.respondsTo(null, name, argumentTypes.toTypedArray())
            } catch (_: GroovyRuntimeException) {
                // Overloads that overlap for these argument types: the method exists, though calling it is ambiguous.
                return true
            }
            return if (isStatic) candidates.any { it.isStatic } else candidates.isNotEmpty()
        }

    /**
     * Fails with [IllegalStateException] if the method isn't [isAvailable], or if its nullability annotations
     * contradict the descriptor.
     */
    fun check() {
        check(isAvailable) {
            val kind = if (isStatic) "static method" else "method"
            "No Groovy $kind '$name(${argumentTypes.joinToString { it.name }})' found on ${receiverType.name}"
        }
        val contradictions = nullnessContradictions()
        check(contradictions.isEmpty()) {
            "Groovy method '$name(${argumentTypes.joinToString { it.name }})' on ${receiverType.name} contradicts " +
                "its nullability annotations: ${contradictions.joinToString("; ")}"
        }
    }

    private fun nullnessContradictions(): List<String> {
        val metaClass = GroovySystem.getMetaClassRegistry().getMetaClass(receiverType)
        val method = try {
            metaClass.pickMethod(name, argumentTypes.toTypedArray())
        } catch (_: GroovyRuntimeException) {
            null
        } ?: return emptyList()
        val (returned, parameters) = namedNullnessHints(method) ?: return emptyList()
        val problems = mutableListOf<String>()
        if (returned?.first == Nullness.NULLABLE && !returnNullable) {
            problems += "return is @${returned.second} but the descriptor's result is not nullable"
        }
        parameters.forEachIndexed { i, hint ->
            if (hint?.first == Nullness.NON_NULL && argumentNullability?.getOrNull(i) == true) {
                problems += "parameter $i is @${hint.second} but the descriptor's argument is nullable"
            }
        }
        return problems
    }

    /**
     * Calls the method on [receiver] (ignored for static methods) with [args], dispatched dynamically, and converts
     * the result to the return type: `Unit` discards it, `null` into a non-null result fails with
     * [NullPointerException], a `GString` into a `String` result is converted with `toString()`, as Groovy does, and
     * any other value is cast, failing with [ClassCastException] on a mismatch.
     */
    fun call(receiver: Any?, args: Array<Any?>): Any? {
        val result = if (isStatic) {
            InvokerHelper.invokeStaticMethod(receiverType, name, args)
        } else {
            InvokerHelper.invokeMethod(receiver, name, args)
        }
        if (returnType == Unit::class.java) return Unit
        if (result == null && !returnNullable) {
            throw NullPointerException("Groovy method '$name' returned null, but its result is not nullable")
        }
        if (returnType == String::class.java && result is GString) return result.toString()
        return returnType.cast(result)
    }
}

/**
 * What a nullability annotation says about a method's return value or a parameter.
 */
internal enum class Nullness { NULLABLE, NON_NULL }

private typealias NamedNullness = Pair<Nullness, String>

private val NULLABLE_NAMES = setOf("Nullable")
private val NON_NULL_NAMES = setOf("NonNull", "Nonnull", "NotNull")

private fun nullnessAnnotations(vararg elements: AnnotatedElement): List<NamedNullness> =
    elements.flatMap { it.annotations.asList() }.mapNotNull {
        val simpleName = it.annotationClass.java.simpleName
        when (simpleName) {
            in NULLABLE_NAMES -> Nullness.NULLABLE to simpleName
            in NON_NULL_NAMES -> Nullness.NON_NULL to simpleName
            else -> null
        }
    }

/**
 * The hint for an element from its nullability annotations, by simple name, with the annotation's name. An element
 * carrying both kinds of annotation has no hint.
 */
internal fun nullnessHint(vararg elements: AnnotatedElement): NamedNullness? {
    val found = nullnessAnnotations(*elements)
    return if (found.map { it.first }.distinct().size == 1) found.first() else null
}

/**
 * The nullability hints of [method]'s return value and parameters, read from declaration and type-use annotations of
 * the underlying `java.lang.reflect.Method`, or `null` if it has none (a GDK method or a closure addition).
 */
internal fun nullnessHints(method: MetaMethod): Pair<Nullness?, List<Nullness?>>? =
    namedNullnessHints(method)?.let { (returned, parameters) -> returned?.first to parameters.map { it?.first } }

private fun namedNullnessHints(method: MetaMethod): Pair<NamedNullness?, List<NamedNullness?>>? {
    val reflected = (method as? CachedMethod)?.cachedMethod ?: return null
    val parameters = reflected.parameters.indices.map {
        nullnessHint(reflected.parameters[it], reflected.annotatedParameterTypes[it])
    }
    return nullnessHint(reflected, reflected.annotatedReturnType) to parameters
}
