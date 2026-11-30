package com.kelvsyc.kotlin.groovy

import groovy.lang.GroovySystem

class Target

class Companioned {
    companion object
}

class Vararger {
    fun join(vararg xs: String) = xs.joinToString(",")
}

/**
 * Adds methods to the metaclass of [type] by running [body] inside `T.metaClass.with { ... }`.
 */
fun addMethods(type: Class<*>, body: String) {
    evalGroovy("T.metaClass.with { $body }", "T" to type)
}

/**
 * Discards the metaclass of [type], and with it the methods [addMethods] added.
 */
fun removeMetaClass(type: Class<*>) {
    GroovySystem.getMetaClassRegistry().removeMetaClass(type)
}

@Retention(AnnotationRetention.RUNTIME)
@kotlin.annotation.Target(
    AnnotationTarget.FUNCTION,
    AnnotationTarget.VALUE_PARAMETER,
    AnnotationTarget.TYPE,
    AnnotationTarget.PROPERTY_GETTER,
    AnnotationTarget.PROPERTY_SETTER,
    AnnotationTarget.FIELD,
)
annotation class Nullable

@Retention(AnnotationRetention.RUNTIME)
@kotlin.annotation.Target(
    AnnotationTarget.FUNCTION,
    AnnotationTarget.VALUE_PARAMETER,
    AnnotationTarget.TYPE,
    AnnotationTarget.PROPERTY_GETTER,
    AnnotationTarget.PROPERTY_SETTER,
    AnnotationTarget.FIELD,
)
annotation class NonNull

@Retention(AnnotationRetention.RUNTIME)
@kotlin.annotation.Target(AnnotationTarget.FUNCTION, AnnotationTarget.VALUE_PARAMETER)
annotation class NotNull

class Annotated {
    @Nullable
    fun find(): String? = null

    fun take(@NonNull s: String) = s

    fun takeNotNull(@NotNull s: String) = s

    @Nullable
    fun both(@NonNull s: String): String? = s

    fun typeUseFind(): @Nullable String? = null

    fun typeUseTake(s: @NonNull String) = s

    fun plain(): String = ""

    @Nullable
    fun lenient(@Nullable s: String?): String? = s

    fun ambiguous(a: Int, b: Any?) = 1

    fun ambiguous(a: Any?, b: Int) = 2
}
