package com.kelvsyc.kotlin.groovy

import groovy.lang.GroovySystem

class Target

class Other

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
