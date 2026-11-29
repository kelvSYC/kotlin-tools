package com.kelvsyc.kotlin.groovy

import groovy.lang.GString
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
     * Whether the method can currently be resolved on the receiver type.
     */
    val isAvailable: Boolean
        get() = throw NotImplementedError("Implemented in a later task")

    /**
     * Fails if the method can't currently be resolved on the receiver type.
     */
    fun check(): Unit = throw NotImplementedError("Implemented in a later task")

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
