package com.kelvsyc.kotlin.groovy

import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/**
 * What every Groovy property descriptor can report: the Groovy property [name] it accesses (the Kotlin property's own
 * name when none was given, once bound to one), whether it is currently [isAvailable], and a [check] of it.
 */
sealed interface GroovyPropertyDescriptor {
    /** The effective Groovy property name, or `null` while unnamed and unbound. */
    val name: String?

    /**
     * Whether the Groovy property currently exists on the receiver type (and is static, for a static descriptor).
     * Always `false` for an instance descriptor over a `Map` or `Expando` receiver type, whose properties belong to
     * the instance, so those are only checked against a sample; a static descriptor uses the class lookup. Fails with
     * [IllegalStateException] while the descriptor has no name.
     */
    val isAvailable: Boolean

    /**
     * Fails with a single [IllegalStateException] listing every way the property isn't usable as described: it doesn't
     * exist (or isn't static), it is read-only though the Kotlin property is a `var`, its type is unrelated to the
     * value type (a declared type of `Object`, as closure getters report, is not checked), or its getter, field or
     * setter carries a `Nullable` or `NonNull` annotation contradicting the value type's nullability. The check is on
     * the receiver type, so an instance descriptor over a `Map` or `Expando` receiver type fails it; check those
     * against a sample.
     */
    fun check()
}

/**
 * A delegate for extension properties over any receiver [T], reading and writing the Groovy property of the receiver
 * with a value of type [V]. Create it with [groovyProperty]. It holds no per-receiver state, so one instance serves
 * every receiver, but it binds to the first Kotlin property it is delegated to.
 */
class GroovyProperty<T : Any, V> @PublishedApi internal constructor(
    private val signature: GroovyPropertySignature,
) : ReadWriteProperty<T, V>, GroovyPropertyDescriptor {
    override val name: String? get() = signature.effectiveName

    override val isAvailable: Boolean get() = signature.isAvailable

    @Suppress("UNCHECKED_CAST")
    override fun getValue(thisRef: T, property: KProperty<*>): V = signature.read(thisRef, property) as V

    override fun setValue(thisRef: T, property: KProperty<*>, value: V) = signature.write(thisRef, property, value)

    /** Binds this descriptor to [property] as it is delegated; fails if it is already bound to another. */
    operator fun provideDelegate(thisRef: Any?, property: KProperty<*>): GroovyProperty<T, V> {
        signature.bind(property)
        return this
    }

    override fun check() = signature.check()

    /**
     * Like [check], but against the [sample] receiver instead of the receiver type, resolved in this order:
     * - a `Map` sample must contain the property name as a key (a `GroovyRowResult` matches it case-insensitively);
     * - an `Expando` sample must have it among its properties;
     * - any other sample must have it in its own metaclass, which finds per-object properties as well; then
     *   writability, type and nullness are checked as in [check].
     *
     * For a `Map` or `Expando`, the value is also checked: `null` needs a nullable value type, and any other value
     * must be an instance of the value type (a `GString` counts for `String`). Writability is assumed there. The
     * check never calls getters, `propertyMissing` or reads a missing `ConfigObject` key, so a sample proves only
     * what it contains: another instance of the type may still lack the property. Fails with
     * [IllegalStateException] listing every problem.
     */
    fun check(sample: T) = signature.check(sample)
}

/**
 * Returns a delegate for extension properties over [T], reading and writing the receiver's Groovy property [name], or
 * the Kotlin property's own name when [name] is `null`:
 * `val GroovyRowResult.firstName: String by groovyProperty("first_name")`.
 * Access is dispatched dynamically, as Groovy's `obj.name` is. Reads are converted to [V]: a value of the wrong type
 * fails with [ClassCastException], and `null` into a non-null [V] with [NullPointerException].
 */
inline fun <reified T : Any, reified V> groovyProperty(name: String? = null): GroovyProperty<T, V> =
    GroovyProperty(
        GroovyPropertySignature(
            name = name,
            receiverType = javaTypeOf<T>(),
            valueType = javaTypeOf<V>(),
            valueNullable = null is V,
            isStatic = false,
        ),
    )

/**
 * A delegate for extension properties over the companion object of [T], reading and writing the static Groovy property
 * of [T] with a value of type [V]. The receiver is ignored; the property is looked up on [T] itself. Create it with
 * [groovyStaticProperty]. Like [GroovyProperty] it binds to the first Kotlin property it is delegated to.
 */
class GroovyStaticProperty<T : Any, V> @PublishedApi internal constructor(
    private val signature: GroovyPropertySignature,
) : ReadWriteProperty<Any?, V>, GroovyPropertyDescriptor {
    override val name: String? get() = signature.effectiveName

    override val isAvailable: Boolean get() = signature.isAvailable

    @Suppress("UNCHECKED_CAST")
    override fun getValue(thisRef: Any?, property: KProperty<*>): V = signature.read(thisRef, property) as V

    override fun setValue(thisRef: Any?, property: KProperty<*>, value: V) = signature.write(thisRef, property, value)

    /** Binds this descriptor to [property] as it is delegated; fails if it is already bound to another. */
    operator fun provideDelegate(thisRef: Any?, property: KProperty<*>): GroovyStaticProperty<T, V> {
        signature.bind(property)
        return this
    }

    override fun check() = signature.check()
}

/**
 * Returns a delegate for extension properties over the companion object of [T], reading and writing the static Groovy
 * property [name] of [T]: `val Holder.Companion.kind: String by groovyStaticProperty<Holder, String>("kind")`.
 * Values are converted as for [groovyProperty].
 */
inline fun <reified T : Any, reified V> groovyStaticProperty(name: String): GroovyStaticProperty<T, V> =
    GroovyStaticProperty(
        GroovyPropertySignature(
            name = name,
            receiverType = javaTypeOf<T>(),
            valueType = javaTypeOf<V>(),
            valueNullable = null is V,
            isStatic = true,
        ),
    )
