package com.kelvsyc.kotlin.groovy

import org.codehaus.groovy.runtime.InvokerHelper
import kotlin.reflect.KMutableProperty
import kotlin.reflect.KProperty

/**
 * What a property descriptor knows about the Groovy property it accesses: its [name] (`null` until bound to the Kotlin
 * property it is delegated to), the [receiverType] it is looked up on, and the Kotlin-side type and nullability of its
 * value. The types are captured by the factories, since a class's type parameters can't be reified.
 *
 * The constructor is inlined into callers by the public factories, so it must stay binary-stable.
 */
@PublishedApi
internal class GroovyPropertySignature(
    val name: String?,
    val receiverType: Class<*>,
    val valueType: Class<*>,
    val valueNullable: Boolean,
    val isStatic: Boolean,
) {
    /** The name of the Kotlin property this signature was bound to, if [name] is `null`. */
    @Volatile
    var boundName: String? = null
        private set

    /** Whether the Kotlin property this signature was bound to is a `var`. */
    @Volatile
    var isMutable: Boolean = false
        private set

    @Volatile
    private var bound = false

    /** The Groovy property name: [name], else the bound Kotlin property's name. */
    val effectiveName: String? get() = name ?: boundName

    /**
     * Binds this signature to the Kotlin [property] it is delegated to, recording its name (when [name] is `null`) and
     * mutability. Fails with [IllegalStateException] if it is already bound to a property with a different effective
     * name or mutability.
     */
    @Synchronized
    fun bind(property: KProperty<*>) {
        val mutable = property is KMutableProperty<*>
        val newName = name ?: property.name
        if (bound) {
            check(newName == effectiveName && mutable == isMutable) {
                "Groovy property descriptor for '$effectiveName' is already bound; " +
                    "it can't also back '${property.name}' (${if (mutable) "var" else "val"})"
            }
            return
        }
        if (name == null) boundName = property.name
        isMutable = mutable
        bound = true
    }

    private fun target(receiver: Any?): Any? = if (isStatic) receiverType else receiver

    /** Reads the property from [receiver] (ignored when static) and converts it to the value type. */
    fun read(receiver: Any?, property: KProperty<*>): Any? {
        val n = effectiveName ?: property.name
        return convertGroovyValue(InvokerHelper.getProperty(target(receiver), n), valueType, valueNullable) {
            "Groovy property '$n'"
        }
    }

    /** Writes [value] to the property of [receiver] (ignored when static). */
    fun write(receiver: Any?, property: KProperty<*>, value: Any?) {
        InvokerHelper.setProperty(target(receiver), effectiveName ?: property.name, value)
    }

    val isAvailable: Boolean
        get() = throw NotImplementedError("Implemented in a later task")

    fun check(): Unit = throw NotImplementedError("Implemented in a later task")

    fun check(sample: Any): Unit = throw NotImplementedError("Implemented in a later task")
}
