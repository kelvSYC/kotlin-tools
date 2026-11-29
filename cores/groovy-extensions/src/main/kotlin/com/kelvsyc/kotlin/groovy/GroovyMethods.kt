package com.kelvsyc.kotlin.groovy

import kotlin.reflect.KClass

/**
 * A typed handle on a Groovy method resolved dynamically at each call.
 */
sealed interface GroovyMethod {
    /**
     * The name of the Groovy method.
     */
    val name: String

    /**
     * Whether the metaclass registry currently lists a method of this name accepting the declared argument types
     * (for a static descriptor, a static one), looked up on the receiver type on every read. Static metaclass lookup
     * can't see everything that dispatch can: a method served by `methodMissing` or `invokeMethod`, or added to the
     * metaclass of a single object, makes this `false` even though a call would succeed. A method added only to a
     * subclass's metaclass isn't found through a supertype. Argument types follow Groovy's matching, so `Int` matches
     * an `int` or `long` parameter, while `Any?` matches only an `Object` parameter. Overloads that are
     * ambiguous for the argument types count as available: the method exists, though [check] fails on it.
     */
    val isAvailable: Boolean

    /**
     * Fails with [IllegalStateException] if the method isn't [isAvailable], naming the receiver type, the method and
     * its argument types. Subject to the same blind spots as [isAvailable], so it suits methods declared on a class
     * or its metaclass, and not ones served dynamically.
     *
     * Also fails when the overloads are ambiguous for the argument types (a call would fail, though the method is
     * [isAvailable]), and when the method is a real class method whose annotations (by simple name: `Nullable`,
     * `NonNull`, `Nonnull`, `NotNull`, as declaration or type-use annotations) contradict the descriptor: a `Nullable`
     * return with a non-null result type, or a non-null parameter with a nullable argument type. The message lists
     * every contradiction. Methods without a reflected counterpart (GDK or closure additions) are not checked against
     * annotations, nor are the arguments of descriptors taking an argument list.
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

private fun requireArity(name: String, arity: Int, actual: Int) {
    val noun = if (arity == 1) "argument" else "arguments"
    require(actual == arity) { "Method '$name' takes $arity $noun but got $actual" }
}

@PublishedApi
internal inline fun <reified X> javaTypeOf(): Class<*> = (X::class as KClass<*>).javaObjectType

/**
 * Describes the Groovy instance method [name] of [T] taking no arguments and returning [R], e.g. a method added
 * through a metaclass: `val shoutMethod = groovyMethod<Target, String>("shout")`, called as `shoutMethod(target)`. Each
 * call is dispatched dynamically, so the method need not exist when the descriptor is created. The type arguments must
 * be written out. A result of the wrong type fails with [ClassCastException], and `null` into a non-null [R] with
 * [NullPointerException]; with `R = Unit` the result is discarded.
 */
inline fun <reified T : Any, reified R> groovyMethod(name: String): GroovyMethod0<T, R> =
    GroovyMethod0(
        GroovyMethodSignature(
            name,
            javaTypeOf<T>(),
            emptyList(),
            // An empty list means "known: no arguments"; null would mean "unknown" (see the N factory).
            argumentNullability = emptyList(),
            returnType = javaTypeOf<R>(),
            returnNullable = null is R,
            isStatic = false,
        ),
    )

/**
 * Describes the Groovy instance method [name] of [T] taking an [A1] and returning [R]; see the no-argument overload.
 */
inline fun <reified T : Any, reified A1, reified R> groovyMethod(name: String): GroovyMethod1<T, A1, R> =
    GroovyMethod1(
        GroovyMethodSignature(
            name,
            javaTypeOf<T>(),
            listOf(javaTypeOf<A1>()),
            argumentNullability = listOf(null is A1),
            returnType = javaTypeOf<R>(),
            returnNullable = null is R,
            isStatic = false,
        ),
    )

/**
 * Describes the Groovy instance method [name] of [T] taking an [A1] and an [A2] and returning [R]; see the no-argument
 * overload.
 */
inline fun <reified T : Any, reified A1, reified A2, reified R> groovyMethod(
    name: String,
): GroovyMethod2<T, A1, A2, R> =
    GroovyMethod2(
        GroovyMethodSignature(
            name,
            javaTypeOf<T>(),
            listOf(javaTypeOf<A1>(), javaTypeOf<A2>()),
            argumentNullability = listOf(null is A1, null is A2),
            returnType = javaTypeOf<R>(),
            returnNullable = null is R,
            isStatic = false,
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
            javaTypeOf<T>(),
            listOf(
                javaTypeOf<A1>(),
                javaTypeOf<A2>(),
                javaTypeOf<A3>(),
            ),
            argumentNullability = listOf(null is A1, null is A2, null is A3),
            returnType = javaTypeOf<R>(),
            returnNullable = null is R,
            isStatic = false,
        ),
    )

/**
 * Escape-hatch descriptor of a Groovy instance method of [T] taking any number of arguments and returning [R],
 * created by [groovyMethod] with a list of argument types. Arguments are untyped; a call with the wrong number of
 * arguments fails with [IllegalArgumentException].
 */
class GroovyMethodN<T : Any, R> @PublishedApi internal constructor(
    private val signature: GroovyMethodSignature,
) : GroovyMethod {
    private val arity = signature.argumentTypes.size

    override val name: String get() = signature.name
    override val isAvailable: Boolean get() = signature.isAvailable
    override fun check() = signature.check()

    @Suppress("UNCHECKED_CAST")
    operator fun invoke(receiver: T, vararg args: Any?): R {
        requireArity(name, arity, args.size)
        return signature.call(receiver, arrayOf(*args)) as R
    }
}

/**
 * Describes the Groovy instance method [name] of [T] taking arguments of [argumentTypes] and returning [R], for
 * arities beyond the typed overloads or when types are only known at runtime. Argument nullability is not known, so
 * it is not checked; see the no-argument overload for the other semantics.
 */
inline fun <reified T : Any, reified R> groovyMethod(
    name: String,
    argumentTypes: List<KClass<*>>,
): GroovyMethodN<T, R> =
    GroovyMethodN(
        GroovyMethodSignature(
            name,
            javaTypeOf<T>(),
            argumentTypes.map { it.javaObjectType },
            argumentNullability = null,
            returnType = javaTypeOf<R>(),
            null is R,
            false,
        ),
    )

/**
 * Descriptor of a Groovy static method of [T] taking no arguments and returning [R], created by [groovyStaticMethod].
 * It is typically wrapped in an extension of a companion object.
 */
class GroovyStaticMethod0<T : Any, R> @PublishedApi internal constructor(
    private val signature: GroovyMethodSignature,
) : GroovyMethod {
    override val name: String get() = signature.name
    override val isAvailable: Boolean get() = signature.isAvailable
    override fun check() = signature.check()

    @Suppress("UNCHECKED_CAST")
    operator fun invoke(): R = signature.call(null, arrayOf()) as R
}

/**
 * Descriptor of a Groovy static method of [T] taking an [A1] and returning [R], created by [groovyStaticMethod].
 */
class GroovyStaticMethod1<T : Any, A1, R> @PublishedApi internal constructor(
    private val signature: GroovyMethodSignature,
) : GroovyMethod {
    override val name: String get() = signature.name
    override val isAvailable: Boolean get() = signature.isAvailable
    override fun check() = signature.check()

    @Suppress("UNCHECKED_CAST")
    operator fun invoke(a1: A1): R = signature.call(null, arrayOf<Any?>(a1)) as R
}

/**
 * Descriptor of a Groovy static method of [T] taking an [A1] and an [A2] and returning [R], created by
 * [groovyStaticMethod].
 */
class GroovyStaticMethod2<T : Any, A1, A2, R> @PublishedApi internal constructor(
    private val signature: GroovyMethodSignature,
) : GroovyMethod {
    override val name: String get() = signature.name
    override val isAvailable: Boolean get() = signature.isAvailable
    override fun check() = signature.check()

    @Suppress("UNCHECKED_CAST")
    operator fun invoke(a1: A1, a2: A2): R = signature.call(null, arrayOf<Any?>(a1, a2)) as R
}

/**
 * Descriptor of a Groovy static method of [T] taking an [A1], an [A2] and an [A3] and returning [R], created by
 * [groovyStaticMethod].
 */
class GroovyStaticMethod3<T : Any, A1, A2, A3, R> @PublishedApi internal constructor(
    private val signature: GroovyMethodSignature,
) : GroovyMethod {
    override val name: String get() = signature.name
    override val isAvailable: Boolean get() = signature.isAvailable
    override fun check() = signature.check()

    @Suppress("UNCHECKED_CAST")
    operator fun invoke(a1: A1, a2: A2, a3: A3): R = signature.call(null, arrayOf<Any?>(a1, a2, a3)) as R
}

/**
 * Escape-hatch descriptor of a Groovy static method of [T] taking any number of arguments and returning [R],
 * created by [groovyStaticMethod] with a list of argument types. Arguments are untyped; a call with the wrong number
 * of arguments fails with [IllegalArgumentException].
 */
class GroovyStaticMethodN<T : Any, R> @PublishedApi internal constructor(
    private val signature: GroovyMethodSignature,
) : GroovyMethod {
    private val arity = signature.argumentTypes.size

    override val name: String get() = signature.name
    override val isAvailable: Boolean get() = signature.isAvailable
    override fun check() = signature.check()

    @Suppress("UNCHECKED_CAST")
    operator fun invoke(vararg args: Any?): R {
        requireArity(name, arity, args.size)
        return signature.call(null, arrayOf(*args)) as R
    }
}

/**
 * Describes the Groovy static method [name] of [T] taking no arguments and returning [R], e.g. a static added through
 * a metaclass: `val makeMethod = groovyStaticMethod<Foo, String>("make")`, typically exposed as an extension of a
 * companion object: `fun Foo.Companion.make(): String = makeMethod()`. Each call is dispatched dynamically; see
 * [groovyMethod] for the other semantics.
 */
inline fun <reified T : Any, reified R> groovyStaticMethod(name: String): GroovyStaticMethod0<T, R> =
    GroovyStaticMethod0(
        GroovyMethodSignature(
            name,
            javaTypeOf<T>(),
            emptyList(),
            argumentNullability = emptyList(),
            returnType = javaTypeOf<R>(),
            returnNullable = null is R,
            isStatic = true,
        ),
    )

/**
 * Describes the Groovy static method [name] of [T] taking an [A1] and returning [R]; see the no-argument overload.
 */
inline fun <reified T : Any, reified A1, reified R> groovyStaticMethod(name: String): GroovyStaticMethod1<T, A1, R> =
    GroovyStaticMethod1(
        GroovyMethodSignature(
            name,
            javaTypeOf<T>(),
            listOf(javaTypeOf<A1>()),
            argumentNullability = listOf(null is A1),
            returnType = javaTypeOf<R>(),
            returnNullable = null is R,
            isStatic = true,
        ),
    )

/**
 * Describes the Groovy static method [name] of [T] taking an [A1] and an [A2] and returning [R]; see the no-argument
 * overload.
 */
inline fun <reified T : Any, reified A1, reified A2, reified R> groovyStaticMethod(
    name: String,
): GroovyStaticMethod2<T, A1, A2, R> =
    GroovyStaticMethod2(
        GroovyMethodSignature(
            name,
            javaTypeOf<T>(),
            listOf(javaTypeOf<A1>(), javaTypeOf<A2>()),
            argumentNullability = listOf(null is A1, null is A2),
            returnType = javaTypeOf<R>(),
            returnNullable = null is R,
            isStatic = true,
        ),
    )

/**
 * Describes the Groovy static method [name] of [T] taking an [A1], an [A2] and an [A3] and returning [R]; see the
 * no-argument overload.
 */
inline fun <reified T : Any, reified A1, reified A2, reified A3, reified R> groovyStaticMethod(
    name: String,
): GroovyStaticMethod3<T, A1, A2, A3, R> =
    GroovyStaticMethod3(
        GroovyMethodSignature(
            name,
            javaTypeOf<T>(),
            listOf(javaTypeOf<A1>(), javaTypeOf<A2>(), javaTypeOf<A3>()),
            argumentNullability = listOf(null is A1, null is A2, null is A3),
            returnType = javaTypeOf<R>(),
            returnNullable = null is R,
            isStatic = true,
        ),
    )

/**
 * Describes the Groovy static method [name] of [T] taking arguments of [argumentTypes] and returning [R], for arities
 * beyond the typed overloads or when types are only known at runtime. Argument nullability is not checked.
 */
inline fun <reified T : Any, reified R> groovyStaticMethod(
    name: String,
    argumentTypes: List<KClass<*>>,
): GroovyStaticMethodN<T, R> =
    GroovyStaticMethodN(
        GroovyMethodSignature(
            name,
            javaTypeOf<T>(),
            argumentTypes.map { it.javaObjectType },
            argumentNullability = null,
            returnType = javaTypeOf<R>(),
            null is R,
            true,
        ),
    )
