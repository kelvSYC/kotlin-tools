package com.kelvsyc.kotlin.groovy

import groovy.lang.GroovySystem
import groovy.lang.GroovyRuntimeException
import groovy.lang.MetaMethod
import org.codehaus.groovy.runtime.InvokerHelper

/**
 * What a method descriptor knows about the Groovy method it calls: its [name], the [receiverType] it is looked up on,
 * and the Kotlin-side types and nullability of its arguments and result. The types are captured by the factories, since
 * a class's type parameters can't be reified. [argumentNullability] is `null` when unknown.
 *
 * The constructor is inlined into callers by the public factories, so it must stay binary-stable.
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
     * (and, for a static signature, a static one). Computed on every read from the live metaclass registry. Overloads
     * that are ambiguous for the argument types count as available: the method exists, though a call would fail.
     */
    val isAvailable: Boolean
        get() {
            val candidates = candidates() ?: return true
            return if (isStatic) candidates.any { it.isStatic } else candidates.isNotEmpty()
        }

    /** The methods the metaclass offers for the argument types, or `null` if the overloads are ambiguous for them. */
    private fun candidates(): List<MetaMethod>? {
        val metaClass = GroovySystem.getMetaClassRegistry().getMetaClass(receiverType)
        return try {
            metaClass.respondsTo(null, name, argumentTypes.toTypedArray())
        } catch (_: GroovyRuntimeException) {
            null
        }
    }

    /**
     * Fails with [IllegalStateException] if the method isn't [isAvailable], if its overloads are ambiguous for the
     * argument types, or if its nullability annotations contradict the descriptor.
     */
    fun check() {
        val signature = "'$name(${argumentTypes.joinToString { it.typeName }})' on ${receiverType.typeName}"
        check(candidates() != null) {
            "Groovy method $signature is ambiguous: overloads overlap for these argument types"
        }
        check(isAvailable) { "No Groovy ${if (isStatic) "static method" else "method"} $signature" }
        val contradictions = nullnessContradictions()
        check(contradictions.isEmpty()) {
            "Groovy method $signature contradicts its nullability annotations: ${contradictions.joinToString("; ")}"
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
        return convertGroovyValue(result, returnType, returnNullable) {
            "Groovy method '$name' returned null, but its result type is not nullable"
        }
    }
}
