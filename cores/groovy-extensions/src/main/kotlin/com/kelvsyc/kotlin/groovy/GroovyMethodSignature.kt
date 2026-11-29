package com.kelvsyc.kotlin.groovy

import groovy.lang.GString
import groovy.lang.GroovySystem
import org.codehaus.groovy.runtime.InvokerHelper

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
            val candidates = metaClass.respondsTo(null, name, argumentTypes.toTypedArray())
            return if (isStatic) candidates.any { it.isStatic } else candidates.isNotEmpty()
        }

    /**
     * Fails with [IllegalStateException] if the method isn't [isAvailable].
     */
    fun check() {
        check(isAvailable) {
            val kind = if (isStatic) "static method" else "method"
            "No Groovy $kind '$name(${argumentTypes.joinToString { it.name }})' found on ${receiverType.name}"
        }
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
