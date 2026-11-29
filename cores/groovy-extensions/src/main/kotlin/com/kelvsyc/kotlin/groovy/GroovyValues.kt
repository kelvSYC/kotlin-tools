package com.kelvsyc.kotlin.groovy

import groovy.lang.GString

/**
 * Converts a [value] that Groovy returned, or is about to receive, to [type]: `null` into a non-[nullable] position
 * fails with [NullPointerException] naming [describe], a `GString` into a `String` is converted with `toString()`, as
 * Groovy does, and any other value is cast, failing with [ClassCastException] on a mismatch.
 */
internal fun convertGroovyValue(value: Any?, type: Class<*>, nullable: Boolean, describe: () -> String): Any? {
    if (value == null && !nullable) {
        throw NullPointerException("${describe()} is null, but its type is not nullable")
    }
    if (type == String::class.java && value is GString) return value.toString()
    return type.cast(value)
}
