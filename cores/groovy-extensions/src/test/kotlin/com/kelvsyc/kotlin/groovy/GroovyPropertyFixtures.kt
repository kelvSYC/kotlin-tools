package com.kelvsyc.kotlin.groovy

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
