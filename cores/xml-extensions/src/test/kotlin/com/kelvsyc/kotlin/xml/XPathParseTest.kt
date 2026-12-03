package com.kelvsyc.kotlin.xml

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain

class XPathParseTest : FunSpec({
    fun child(name: String, vararg predicates: XPathPredicate) =
        XPathLocation(XPathStep.Child(name), predicates.toList())

    val valid = mapOf(
        "a" to listOf(child("a")),
        "a/b" to listOf(child("a"), child("b")),
        "/a" to listOf(child("a")),
        "/" to emptyList(),
        "//a" to listOf(XPathLocation(XPathStep.RecursiveDescent), child("a")),
        "a//b" to listOf(child("a"), XPathLocation(XPathStep.RecursiveDescent), child("b")),
        "ns:a" to listOf(XPathLocation(XPathStep.QualifiedChild("ns", "a"))),
        "my-app.v_2" to listOf(child("my-app.v_2")),
        "*" to listOf(XPathLocation(XPathStep.Wildcard)),
        "*[2]" to listOf(XPathLocation(XPathStep.Wildcard, listOf(XPathPredicate.Position(2)))),
        "a[1][@t='x'][sub]" to listOf(
            child(
                "a",
                XPathPredicate.Position(1),
                XPathPredicate.AttributeEquals("t", "x"),
                XPathPredicate.ChildExists("sub"),
            )
        ),
        "a[@t=\"x\"]" to listOf(child("a", XPathPredicate.AttributeEquals("t", "x"))),
        "a[@t='']" to listOf(child("a", XPathPredicate.AttributeEquals("t", ""))),
        "a[@t='x]y']" to listOf(child("a", XPathPredicate.AttributeEquals("t", "x]y"))),
        "a[@t=\"it's\"]" to listOf(child("a", XPathPredicate.AttributeEquals("t", "it's"))),
        "a[ @t = 'x' ]" to listOf(child("a", XPathPredicate.AttributeEquals("t", "x"))),
        "a[p:sub]" to listOf(child("a", XPathPredicate.ChildExists("p:sub"))),
        "@id" to listOf(XPathLocation(XPathStep.Attribute("id"))),
        "a/@id" to listOf(child("a"), XPathLocation(XPathStep.Attribute("id"))),
        "@p:id" to listOf(XPathLocation(XPathStep.Attribute("p:id"))),
        "//@id" to listOf(XPathLocation(XPathStep.RecursiveDescent), XPathLocation(XPathStep.Attribute("id"))),
        "text()" to listOf(XPathLocation(XPathStep.TextNodes)),
        "a/text()" to listOf(child("a"), XPathLocation(XPathStep.TextNodes)),
        "node()/a" to listOf(XPathLocation(XPathStep.AllNodes), child("a")),
    )

    valid.forEach { (expression, expected) ->
        test("parses '$expression'") {
            XPath.parse(expression).locations shouldBe expected
        }
    }

    val malformed = listOf(
        "",
        "version[",
        "a[1",
        "a]",
        "a[1]]",
        "a[]",
        "a[[1]]",
        "a[1 2]",
        "a[-1]",
        "a[99999999999]",
        "a[@b]",
        "a[@b=c]",
        "a[@b='c",
        "a[@b='c'd]",
        "a[@='c']",
        "@",
        "@*",
        "a/@",
        "@a/b",
        "@a[1]",
        "text(",
        "text()[1]",
        "foo()",
        "a::b",
        "a:",
        ":a",
        "a/",
        "a//",
        "//",
        "a///b",
        "a b",
        ".",
        "..",
        "a|b",
        "1a",
    )

    malformed.forEach { expression ->
        test("rejects malformed '$expression'") {
            val e = shouldThrow<IllegalArgumentException> { XPath.parse(expression) }
            e.message shouldContain "'$expression'"
        }
    }
})
