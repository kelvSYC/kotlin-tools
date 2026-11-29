package com.kelvsyc.kotlin.groovy

import groovy.lang.GString
import groovy.lang.GroovySystem
import groovy.lang.MetaBeanProperty
import groovy.lang.MetaProperty
import groovy.util.Expando
import java.lang.reflect.Modifier
import kotlin.reflect.KMutableProperty
import kotlin.reflect.KProperty
import org.codehaus.groovy.reflection.CachedField
import org.codehaus.groovy.runtime.InvokerHelper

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

    /**
     * Whether the property currently exists on the receiver type (and is static, for a static descriptor); computed on
     * every read. Always `false` for a `Map` or `Expando` receiver type, whose properties belong to the instance.
     */
    val isAvailable: Boolean
        get() {
            val n = requireName()
            return !isMapLike() && lookup(n) != null
        }

    private fun requireName(): String =
        checkNotNull(effectiveName) { "Groovy property has no name: pass the name or check after delegating" }

    // A static property is looked up on the type itself, so a Map type's own static properties are fine.
    private fun isMapLike() = !isStatic &&
        (Map::class.java.isAssignableFrom(receiverType) || Expando::class.java.isAssignableFrom(receiverType))

    private fun lookup(n: String): MetaProperty? =
        GroovySystem.getMetaClassRegistry().getMetaClass(receiverType).hasProperty(null, n)
            ?.takeIf { !isStatic || Modifier.isStatic(it.modifiers) }

    /**
     * Fails with a single [IllegalStateException] listing every problem found on the receiver type: the property is
     * missing (or not static), or isn't writable, of a related type, or compatible with the nullability annotations
     * it carries. A `Map` or `Expando` receiver type can only be checked against a sample.
     */
    fun check() {
        val n = requireName()
        val problems = when {
            isMapLike() -> listOf(
                "check against a sample: the properties of a ${receiverType.name} belong to the instance",
            )
            else -> {
                val found = lookup(n)
                if (found == null) {
                    listOf("no such ${if (isStatic) "static " else ""}property")
                } else {
                    problemsWith(found)
                }
            }
        }
        check(problems.isEmpty()) {
            "Groovy property '$n' of ${receiverType.name}: " + problems.joinToString("; ")
        }
    }

    /**
     * The problems of using [property] as described by this signature: not writable though a `var`, of an unrelated
     * type, or with nullability annotations contradicting [valueNullable].
     */
    private fun problemsWith(property: MetaProperty): List<String> {
        val problems = mutableListOf<String>()
        if (isMutable && isReadOnly(property)) problems += "it is read-only, but the Kotlin property is a var"
        val actual = property.type.kotlin.javaObjectType
        val related = actual.isAssignableFrom(valueType) || valueType.isAssignableFrom(actual) ||
            (actual == GString::class.java && valueType == String::class.java) // reads convert a GString
        if (actual != Any::class.java && !related) {
            problems += "its type ${actual.name} is unrelated to ${valueType.name}"
        }
        if (!valueNullable) {
            readHint(property)?.let { (where, hint) ->
                if (hint.first == Nullness.NULLABLE) {
                    problems += "the $where is annotated @${hint.second}, but the Kotlin type is not nullable"
                }
            }
        }
        if (valueNullable && isMutable) {
            writeHint(property)?.let {
                if (it.first == Nullness.NON_NULL) {
                    problems += "the setter is annotated @${it.second}, but the Kotlin type is nullable"
                }
            }
        }
        return problems
    }

    /** The nullness annotation on what reading [property] goes through, with a description of where it was found. */
    private fun readHint(property: MetaProperty): Pair<String, NamedNullness>? = when (property) {
        is MetaBeanProperty -> property.getter?.let { namedNullnessHints(it) }?.first?.let { "getter" to it }
        is CachedField -> property.cachedField.let { nullnessHint(it, it.annotatedType) }?.let { "field" to it }
        else -> null
    }

    /**
     * The nullness annotation on the value written to [property]: the setter's parameter.
     */
    private fun writeHint(property: MetaProperty): NamedNullness? {
        val setter = (property as? MetaBeanProperty)?.setter ?: return null
        return namedNullnessHints(setter)?.second?.firstOrNull()
    }

    private fun isReadOnly(property: MetaProperty) = when (property) {
        is MetaBeanProperty -> property.setter == null
        is CachedField -> Modifier.isFinal(property.modifiers)
        else -> false
    }

    fun check(sample: Any): Unit = throw NotImplementedError("Implemented in a later task")
}
