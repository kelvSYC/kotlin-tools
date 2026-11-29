package com.kelvsyc.kotlin.groovy

import groovy.lang.MetaMethod
import org.codehaus.groovy.reflection.CachedMethod
import java.lang.reflect.AnnotatedElement

/**
 * What a nullability annotation says about a method's return value or a parameter.
 */
internal enum class Nullness { NULLABLE, NON_NULL }

internal typealias NamedNullness = Pair<Nullness, String>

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

internal fun namedNullnessHints(method: MetaMethod): Pair<NamedNullness?, List<NamedNullness?>>? {
    val reflected = (method as? CachedMethod)?.cachedMethod ?: return null
    val parameters = reflected.parameters.indices.map {
        nullnessHint(reflected.parameters[it], reflected.annotatedParameterTypes[it])
    }
    return nullnessHint(reflected, reflected.annotatedReturnType) to parameters
}
