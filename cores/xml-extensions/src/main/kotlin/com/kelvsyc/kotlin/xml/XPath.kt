package com.kelvsyc.kotlin.xml

import java.io.Serial
import java.io.Serializable
import javax.xml.namespace.QName

/**
 * A step in a parsed [XPath] expression.
 */
sealed class XPathStep : Serializable {
    companion object {
        @Serial
        private const val serialVersionUID: Long = 1L
    }

    /** Navigate to a child element by name. */
    data class Child(val name: String) : XPathStep() {
        companion object {
            @Serial
            private const val serialVersionUID: Long = 1L
        }
    }

    /** Navigate to a child element by qualified name. */
    data class QualifiedChild(val prefix: String, val localName: String) : XPathStep() {
        companion object {
            @Serial
            private const val serialVersionUID: Long = 1L
        }
    }

    /** Wildcard: all child elements. */
    data object Wildcard : XPathStep() {
        @Serial
        private const val serialVersionUID: Long = 1L

        @Serial
        private fun readResolve(): Any = Wildcard
    }

    /** Select text nodes. */
    data object TextNodes : XPathStep() {
        @Serial
        private const val serialVersionUID: Long = 1L

        @Serial
        private fun readResolve(): Any = TextNodes
    }

    /** Select all child nodes regardless of type. */
    data object AllNodes : XPathStep() {
        @Serial
        private const val serialVersionUID: Long = 1L

        @Serial
        private fun readResolve(): Any = AllNodes
    }

    /** Access an attribute by name. */
    data class Attribute(val name: String) : XPathStep() {
        companion object {
            @Serial
            private const val serialVersionUID: Long = 1L
        }
    }

    /** Recursive descent (from `//`): search all descendants. */
    data object RecursiveDescent : XPathStep() {
        @Serial
        private const val serialVersionUID: Long = 1L

        @Serial
        private fun readResolve(): Any = RecursiveDescent
    }
}

/**
 * A predicate that filters nodes selected by an [XPathStep].
 */
sealed class XPathPredicate : Serializable {
    companion object {
        @Serial
        private const val serialVersionUID: Long = 1L
    }

    /** Positional predicate (1-based index). */
    data class Position(val index: Int) : XPathPredicate() {
        companion object {
            @Serial
            private const val serialVersionUID: Long = 1L
        }
    }

    /** Attribute value equality predicate. */
    data class AttributeEquals(val name: String, val value: String) : XPathPredicate() {
        companion object {
            @Serial
            private const val serialVersionUID: Long = 1L
        }
    }

    /** Child element existence predicate. */
    data class ChildExists(val name: String) : XPathPredicate() {
        companion object {
            @Serial
            private const val serialVersionUID: Long = 1L
        }
    }
}

/**
 * A single location step with optional predicates.
 */
data class XPathLocation(val step: XPathStep, val predicates: List<XPathPredicate> = emptyList()) : Serializable {
    companion object {
        @Serial
        private const val serialVersionUID: Long = 1L
    }
}

/**
 * A parsed XPath expression supporting a practical subset of XPath 1.0.
 *
 * Supported syntax:
 * - `root/child/grandchild` — child element navigation
 * - `//element` — descendant search
 * - `*` — any child element
 * - `@attr` — attribute access (as terminal step)
 * - `text()` — text node selection
 * - `node()` — any node type
 * - `[n]` — positional predicate (1-based)
 * - `[@attr='value']` — attribute equality predicate
 * - `[child]` — child element existence predicate
 *
 * Notable omissions: axes syntax, functions, arithmetic, boolean operators,
 * union (`|`), and parent navigation (`..`).
 *
 * @property locations The parsed location steps.
 */
@JvmInline
value class XPath private constructor(val locations: List<XPathLocation>) : Serializable {

    /**
     * Evaluates this path against the given [root] element, returning all matching nodes.
     */
    fun query(root: XmlElement): List<XmlNode> {
        return evaluate(listOf(root), locations)
    }

    /**
     * Evaluates this path against the given [root] element, returning the single matching
     * node or `null` if zero or multiple nodes match.
     */
    fun queryOne(root: XmlElement): XmlNode? {
        val results = query(root)
        return results.singleOrNull()
    }

    companion object {
        @Serial
        private const val serialVersionUID: Long = 1L

        /**
         * Parses an XPath expression string.
         *
         * The whole expression must match the supported grammar: a sequence of location steps
         * separated by `/` or `//`, optionally starting with `/` or `//`. An attribute step must be
         * the last step, predicates may only follow element name and `*` steps, and attribute
         * predicate values must be quoted with `'` or `"`. Whitespace is allowed only inside
         * predicates. The expression `/` alone selects the root element itself.
         *
         * @throws IllegalArgumentException if the expression is malformed; the message names the
         * expression and the position of the error.
         */
        fun parse(expression: String): XPath = XPath(XPathParser(expression).parse())
    }
}

/**
 * Recursive-descent parser for the [XPath] grammar.
 */
private class XPathParser(private val expression: String) {
    private var pos = 0
    private val locations = mutableListOf<XPathLocation>()

    fun parse(): List<XPathLocation> {
        if (expression == "/") return emptyList()
        parseSeparator()
        parseStep()
        while (pos < expression.length) {
            if (!parseSeparator()) fail("expected '/' or end of expression")
            parseStep()
        }
        return locations
    }

    /** Consumes a `/` or `//` separator, if present, returning whether one was consumed. */
    private fun parseSeparator(): Boolean = when {
        expression.startsWith("//", pos) -> {
            pos += 2
            locations.add(XPathLocation(XPathStep.RecursiveDescent))
            true
        }
        expression.startsWith("/", pos) -> {
            pos++
            true
        }
        else -> false
    }

    private fun parseStep() {
        when {
            pos >= expression.length -> fail("expected a location step")
            expression[pos] == '@' -> {
                pos++
                locations.add(XPathLocation(XPathStep.Attribute(parseQName())))
                if (pos < expression.length) fail("an attribute step must be the last step")
            }
            expression[pos] == '*' -> {
                pos++
                locations.add(XPathLocation(XPathStep.Wildcard, parsePredicates()))
            }
            expression.startsWith(TEXT_TEST, pos) -> {
                pos += TEXT_TEST.length
                locations.add(XPathLocation(XPathStep.TextNodes))
            }
            expression.startsWith(NODE_TEST, pos) -> {
                pos += NODE_TEST.length
                locations.add(XPathLocation(XPathStep.AllNodes))
            }
            else -> {
                val prefixOrName = parseName()
                val step = if (peek() == ':') {
                    pos++
                    XPathStep.QualifiedChild(prefixOrName, parseName())
                } else {
                    XPathStep.Child(prefixOrName)
                }
                locations.add(XPathLocation(step, parsePredicates()))
            }
        }
    }

    private fun parsePredicates(): List<XPathPredicate> = buildList {
        while (peek() == '[') {
            pos++
            skipWhitespace()
            add(parsePredicate())
            skipWhitespace()
            if (peek() != ']') fail("expected ']' closing predicate")
            pos++
        }
    }

    private fun parsePredicate(): XPathPredicate {
        val c = peek()
        return when {
            c == '@' -> {
                pos++
                val name = parseQName()
                skipWhitespace()
                if (peek() != '=') fail("expected '=' in attribute predicate (only [@attr='value'] is supported)")
                pos++
                skipWhitespace()
                XPathPredicate.AttributeEquals(name, parseStringLiteral())
            }
            c != null && c in '0'..'9' -> {
                val start = pos
                while (peek()?.let { it in '0'..'9' } == true) pos++
                val index = expression.substring(start, pos).toIntOrNull()
                    ?: fail("position predicate out of range", start)
                XPathPredicate.Position(index)
            }
            else -> XPathPredicate.ChildExists(parseQName())
        }
    }

    private fun parseStringLiteral(): String {
        val quote = peek()
        if (quote != '\'' && quote != '"') fail("expected a quoted string")
        val end = expression.indexOf(quote, pos + 1)
        if (end < 0) fail("unterminated string literal")
        val value = expression.substring(pos + 1, end)
        pos = end + 1
        return value
    }

    /** Parses `name` or `prefix:name`, returning it as written. */
    private fun parseQName(): String {
        val start = pos
        parseName()
        if (peek() == ':') {
            pos++
            parseName()
        }
        return expression.substring(start, pos)
    }

    private fun parseName(): String {
        val start = pos
        if (peek()?.let(::isNameStart) != true) fail("expected a name")
        pos++
        while (peek()?.let(::isNameChar) == true) pos++
        return expression.substring(start, pos)
    }

    private fun skipWhitespace() {
        while (peek()?.isWhitespace() == true) pos++
    }

    private fun peek(): Char? = expression.getOrNull(pos)

    private fun fail(message: String, at: Int = pos): Nothing =
        throw IllegalArgumentException("Malformed XPath expression '$expression' at position $at: $message")

    private companion object {
        const val TEXT_TEST = "text()"
        const val NODE_TEST = "node()"

        fun isNameStart(c: Char): Boolean = c.isLetter() || c == '_'

        fun isNameChar(c: Char): Boolean =
            c.isLetterOrDigit() || c == '-' || c == '.' || c == '_' || c == '\u00B7' ||
                Character.getType(c).let {
                    it == Character.NON_SPACING_MARK.toInt() || it == Character.COMBINING_SPACING_MARK.toInt()
                }
    }
}

private fun evaluate(nodes: List<XmlNode>, locations: List<XPathLocation>): List<XmlNode> {
    if (locations.isEmpty()) return nodes

    val location = locations.first()
    val rest = locations.subList(1, locations.size)

    val selected = when (location.step) {
        is XPathStep.Child -> nodes.flatMap { node ->
            when (node) {
                is XmlElement -> node.children.filterIsInstance<XmlElement>()
                    .filter { it.name.localPart == location.step.name }
                else -> emptyList()
            }
        }
        is XPathStep.QualifiedChild -> nodes.flatMap { node ->
            when (node) {
                is XmlElement -> node.children.filterIsInstance<XmlElement>()
                    .filter { it.name.prefix == location.step.prefix && it.name.localPart == location.step.localName }
                else -> emptyList()
            }
        }
        is XPathStep.Wildcard -> nodes.flatMap { node ->
            when (node) {
                is XmlElement -> node.children.filterIsInstance<XmlElement>()
                else -> emptyList()
            }
        }
        is XPathStep.TextNodes -> nodes.flatMap { node ->
            when (node) {
                is XmlElement -> node.children.filterIsInstance<XmlText>()
                else -> emptyList()
            }
        }
        is XPathStep.AllNodes -> nodes.flatMap { node ->
            when (node) {
                is XmlElement -> node.children
                else -> emptyList()
            }
        }
        is XPathStep.Attribute -> nodes.mapNotNull { node ->
            when (node) {
                is XmlElement -> {
                    val value = node.attr(location.step.name)
                    value?.let { XmlAttribute(QName(location.step.name), it) }
                }
                else -> null
            }
        }
        is XPathStep.RecursiveDescent -> nodes.flatMap { node ->
            collectAllElements(node)
        }
    }

    val filtered = applyPredicates(selected, location.predicates)
    return evaluate(filtered, rest)
}

private fun applyPredicates(nodes: List<XmlNode>, predicates: List<XPathPredicate>): List<XmlNode> {
    var result = nodes
    for (predicate in predicates) {
        result = when (predicate) {
            is XPathPredicate.Position -> {
                val index = predicate.index - 1
                if (index in result.indices) listOf(result[index]) else emptyList()
            }
            is XPathPredicate.AttributeEquals -> result.filter { node ->
                node is XmlElement && node.attr(predicate.name) == predicate.value
            }
            is XPathPredicate.ChildExists -> result.filter { node ->
                node is XmlElement && node.element(predicate.name) != null
            }
        }
    }
    return result
}

private fun collectAllElements(node: XmlNode): List<XmlNode> = buildList {
    add(node)
    if (node is XmlElement) {
        node.children.forEach { addAll(collectAllElements(it)) }
    }
}
