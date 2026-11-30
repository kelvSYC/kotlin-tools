package com.kelvsyc.kotlin.groovy

import org.codehaus.groovy.runtime.GStringImpl

class Plain

class Bean {
    var name: String = "n"
    val ro: Int = 1
}

class Holder {
    companion object
}

class WithStatic {
    companion object {
        @JvmStatic
        var count: Int = 7
    }
}

class Declared {
    var name: String = "n"
    val ro: Int = 1

    @JvmField
    val fin: String = "f"

    @JvmField
    var open: String = "o"
}

class Annotated2 {
    @get:Nullable
    val maybe: String? = null

    @setparam:NonNull
    var strict: String = "s"

    @JvmField
    @Nullable
    var loose: String? = null
}

class Greeting {
    val text: groovy.lang.GString = GStringImpl(emptyArray(), arrayOf(""))
}
