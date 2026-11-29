package com.kelvsyc.kotlin.groovy

import kotlin.reflect.KClass

/**
 * A typed handle on a Groovy method resolved dynamically at each call.
 */
interface GroovyMethod {
    /**
     * The name of the Groovy method.
     */
    val name: String

    /**
     * Whether the method can currently be resolved.
     */
    val isAvailable: Boolean

    /**
     * Fails if the method can't currently be resolved.
     */
    fun check()
}

/**
 * Descriptor of a Groovy instance method of [T] taking no arguments and returning [R], created by [groovyMethod].
 */
class GroovyMethod0<T : Any, R> @PublishedApi internal constructor(
    private val signature: GroovyMethodSignature,
) : GroovyMethod {
    override val name: String get() = signature.name
    override val isAvailable: Boolean get() = signature.isAvailable
    override fun check() = signature.check()

    @Suppress("UNCHECKED_CAST")
    operator fun invoke(receiver: T): R = signature.call(receiver, arrayOf()) as R
}

/**
 * Descriptor of a Groovy instance method of [T] taking an [A1] and returning [R], created by [groovyMethod].
 */
class GroovyMethod1<T : Any, A1, R> @PublishedApi internal constructor(
    private val signature: GroovyMethodSignature,
) : GroovyMethod {
    override val name: String get() = signature.name
    override val isAvailable: Boolean get() = signature.isAvailable
    override fun check() = signature.check()

    @Suppress("UNCHECKED_CAST")
    operator fun invoke(receiver: T, a1: A1): R = signature.call(receiver, arrayOf<Any?>(a1)) as R
}

/**
 * Descriptor of a Groovy instance method of [T] taking an [A1] and an [A2] and returning [R], created by
 * [groovyMethod].
 */
class GroovyMethod2<T : Any, A1, A2, R> @PublishedApi internal constructor(
    private val signature: GroovyMethodSignature,
) : GroovyMethod {
    override val name: String get() = signature.name
    override val isAvailable: Boolean get() = signature.isAvailable
    override fun check() = signature.check()

    @Suppress("UNCHECKED_CAST")
    operator fun invoke(receiver: T, a1: A1, a2: A2): R = signature.call(receiver, arrayOf<Any?>(a1, a2)) as R
}

/**
 * Descriptor of a Groovy instance method of [T] taking an [A1], an [A2] and an [A3] and returning [R], created by
 * [groovyMethod].
 */
class GroovyMethod3<T : Any, A1, A2, A3, R> @PublishedApi internal constructor(
    private val signature: GroovyMethodSignature,
) : GroovyMethod {
    override val name: String get() = signature.name
    override val isAvailable: Boolean get() = signature.isAvailable
    override fun check() = signature.check()

    @Suppress("UNCHECKED_CAST")
    operator fun invoke(receiver: T, a1: A1, a2: A2, a3: A3): R =
        signature.call(receiver, arrayOf<Any?>(a1, a2, a3)) as R
}

/**
 * Describes the Groovy instance method [name] of [T] taking no arguments and returning [R], e.g. a method added
 * through a metaclass: `val shout = groovyMethod<Target, String>("shout")`, called as `shout(target)`. Each call is
 * dispatched dynamically, so the method need not exist when the descriptor is created. The type arguments must be
 * written out. A result of the wrong type fails with [ClassCastException], and `null` into a non-null [R] with
 * [NullPointerException]; with `R = Unit` the result is discarded.
 */
inline fun <reified T : Any, reified R> groovyMethod(name: String): GroovyMethod0<T, R> =
    GroovyMethod0(
        GroovyMethodSignature(
            name,
            (T::class as KClass<*>).javaObjectType,
            emptyList(),
            emptyList(),
            (R::class as KClass<*>).javaObjectType,
            null is R,
            false,
        ),
    )

/**
 * Describes the Groovy instance method [name] of [T] taking an [A1] and returning [R]; see the no-argument overload.
 */
inline fun <reified T : Any, reified A1, reified R> groovyMethod(name: String): GroovyMethod1<T, A1, R> =
    GroovyMethod1(
        GroovyMethodSignature(
            name,
            (T::class as KClass<*>).javaObjectType,
            listOf((A1::class as KClass<*>).javaObjectType),
            listOf(null is A1),
            (R::class as KClass<*>).javaObjectType,
            null is R,
            false,
        ),
    )

/**
 * Describes the Groovy instance method [name] of [T] taking an [A1] and an [A2] and returning [R]; see the no-argument
 * overload.
 */
inline fun <reified T : Any, reified A1, reified A2, reified R> groovyMethod(name: String): GroovyMethod2<T, A1, A2, R> =
    GroovyMethod2(
        GroovyMethodSignature(
            name,
            (T::class as KClass<*>).javaObjectType,
            listOf((A1::class as KClass<*>).javaObjectType, (A2::class as KClass<*>).javaObjectType),
            listOf(null is A1, null is A2),
            (R::class as KClass<*>).javaObjectType,
            null is R,
            false,
        ),
    )

/**
 * Describes the Groovy instance method [name] of [T] taking an [A1], an [A2] and an [A3] and returning [R]; see the
 * no-argument overload.
 */
inline fun <reified T : Any, reified A1, reified A2, reified A3, reified R> groovyMethod(
    name: String,
): GroovyMethod3<T, A1, A2, A3, R> =
    GroovyMethod3(
        GroovyMethodSignature(
            name,
            (T::class as KClass<*>).javaObjectType,
            listOf(
                (A1::class as KClass<*>).javaObjectType,
                (A2::class as KClass<*>).javaObjectType,
                (A3::class as KClass<*>).javaObjectType,
            ),
            listOf(null is A1, null is A2, null is A3),
            (R::class as KClass<*>).javaObjectType,
            null is R,
            false,
        ),
    )
