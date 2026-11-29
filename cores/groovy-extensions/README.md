# groovy-extensions

Kotlin adapters for Groovy APIs that take `groovy.lang.Closure`, and for Groovy's dynamic objects, usable without Gradle.
Gradle's Kotlin DSL has similar adapters (`closureOf`, `delegateClosureOf`, `KotlinClosure0`–`KotlinClosure3`), but only
inside Gradle's API; Gradle plugin authors should keep using those, since Gradle bundles its own Groovy.

---

## Requirements

Supports Groovy 3.0 and later. It is tested against Groovy 3.0, the oldest supported line, and against the newest Groovy
release (currently 6.0); the lines in between are expected to work but are not tested separately. Groovy is **not** a
dependency of this library: add it yourself, under the coordinates of your Groovy line.

```kotlin
dependencies {
    implementation("com.kelvsyc.kotlin:groovy-extensions:<version>")
    implementation("org.apache.groovy:groovy:<4.x, 5.x or 6.x>") // or org.codehaus.groovy:groovy:3.0.x
}
```

## Kotlin lambdas as closures

`closureOf` turns a Kotlin lambda of up to three parameters into a `Closure`. Groovy APIs that inspect a closure's
parameter count see the lambda's: `Map.each` passes an entry to a one-parameter closure, but key and value to a
two-parameter one.

```kotlin
val answer = closureOf { -> 42 }                       // no parameters: write the arrow
val double = closureOf { x: Int -> x * 2 }             // name and type each parameter
val entries = closureOf { key: String, value: Int -> println("$key=$value") }
```

Declare parameters explicitly: `closureOf { 42 }` and `closureOf { it }` are ambiguous between the overloads. A lambda
returning `Unit` returns `null` to Groovy, so `[1, 2].collect(closureOf { x: Int -> println(x) })` gives `[null, null]`.

## Delegate closures

`delegateClosureOf<T>` turns a Kotlin receiver lambda into a closure for configuration-style Groovy APIs: it resolves
against its delegate first and runs the lambda with the delegate, which must be a `T`, as receiver. It works whether the
API calls it with no arguments or passes the target, as Groovy's `with` does. If the API passes the target without setting
a delegate (`[server].each(configure)`), the target is the receiver.

```kotlin
class Server { var port = 0 }

val configure = delegateClosureOf<Server> { port = 8080 }
// Groovy: server.with(configure)
```

A non-reified overload, `delegateClosureOf(Server::class.java) { … }`, takes the type explicitly.

## Calling closures from Kotlin

A `Closure` handed back by Groovy can be called like a Kotlin function, or converted to a Kotlin function type of up to
three parameters.

```kotlin
val sum: Closure<Int> = …
sum(1, 2)                                        // closure.call(1, 2)
val f: (Int, Int) -> Int = sum.toFunction2()
```

## Dynamic Groovy objects

Properties and methods of a `GroovyObject` (any Groovy class, and dynamic types such as `groovy.sql.GroovyResultSet`)
can be reached by name:

```kotlin
person["name"]                       // obj.name
person["name"] = "Grace"             // obj.name = "Grace"
person.callMethod("greet", "hello")  // obj.greet("hello")
```

The method call is `callMethod`, not `invoke`, because a `Closure` is itself a `GroovyObject` and `invoke` calls the
closure. Types that also implement `Map`, such as `groovy.sql.GroovyRowResult`, resolve `obj["key"]` to their own
`Map.get`, not to this extension.

### Property facades

A Kotlin property can be delegated to a Groovy object's property of the same name:

```kotlin
val name: String by person           // person.getProperty("name")
var age: Int by person               // writes go to person.setProperty("age", …)
```

`groovyProperty()` goes further: it works on **any receiver** (Java and Kotlin classes, `GroovyObject`s, maps), reading
and writing the receiver's Groovy property, optionally under another name. This gives typed facades over dynamic
objects, with the receiver type inferred from the extension property. Like method facades (see [Method
facades](#method-facades)), it returns a descriptor that is the delegate and can also be checked:

```kotlin
val GroovyRowResult.firstName: String by groovyProperty("first_name")
val Plain.color: String by groovyProperty()                      // Groovy: Plain.metaClass.getColor = { … }

private val ageProperty = groovyProperty<GroovyRowResult, Int?>("age")
val GroovyRowResult.age: Int? by ageProperty

ageProperty.check(sampleRow)                                     // in a test
```

The descriptor is a standard `ReadWriteProperty<T, V>`, so it can also be stored, passed around or wrapped. Access is
dispatched dynamically, as Groovy's `obj.name` is, and Groovy's exceptions (`MissingPropertyException`,
`ReadOnlyPropertyException`, `UnsupportedOperationException` from an unmodifiable map) propagate unchanged.

Values are cast to the property's type when read: a value of the wrong type fails with `ClassCastException`, and `null`
read into a non-null property fails with `NullPointerException`. A `GString` read for a `String` property is converted
with `toString()`. For types that also implement `Map`, such as `GroovyRowResult`, `val x by row` resolves to the
`GroovyObject` delegate rather than the standard library's `Map` delegate whenever this library's `getValue` is imported
(imports take precedence over Kotlin's default imports). Groovy reads a map's properties as its keys, so the result is
the same, except that a missing key reads as `null` instead of throwing `NoSuchElementException`.

**Source change:** `groovyProperty` now has two type parameters, receiver and value. Code that wrote the single type
argument explicitly (`groovyProperty<String>()`) no longer compiles. At `by` sites drop it, as the types are inferred;
a stored descriptor (`val d = groovyProperty<String>()`) must become `groovyProperty<Receiver, String>()`. A second
break: a generic-receiver extension such as `private val <R : GroovyObject> R.genName: String by groovyProperty("name")`
compiled before but now fails ("Cannot use 'R' as reified type parameter"); write
`by groovyProperty<GroovyObject, String>("name")` instead, which works because `ReadWriteProperty` is contravariant in
its receiver. Other call sites without type arguments are unchanged, and code compiled against the old version keeps
working.

#### One descriptor per facade

The descriptor binds to the Kotlin property it is delegated to: it takes that property's name when none was passed, and
records whether it is a `val` or a `var`, which the checks use. Delegating one descriptor to a second property with a
different effective Groovy name (the given name, else the Kotlin property's) or a different `val`/`var` fails with
`IllegalStateException`. One explicitly named descriptor may therefore back several Kotlin properties of the same
mutability; otherwise write one descriptor per facade. A check before
binding with no name known fails the same way; pass the name, or check after the delegation.

#### Static property facades

`groovyStaticProperty` reads and writes the static property of a class, through an extension of its companion. The type
arguments are written out, since the receiver is the companion, not the class. It has the same binding and class-level
checks as `groovyProperty`, but no sample check:

```kotlin
class Holder { companion object }
val Holder.Companion.kind: String by groovyStaticProperty<Holder, String>("kind")
// Groovy: Holder.metaClass.static.getKind = { … }
```

It reaches what Groovy sees as a static property of the class: static getters and setters (including ones added at
runtime as `static.getX` and `static.setX`) and real JVM statics. Groovy's own static value form,
`Foo.metaClass.static.x = 1`, isn't supported by Groovy itself, so there is nothing to wrap. The lookup is always on the
class, even when the class is a `Map` or `Expando` type. A Kotlin extension property is shadowed by a real member of the
same name (a companion member, for example), so a facade must not reuse the name of a real member. Following Groovy, when the class has no static property of the
name, a name that is a property of `java.lang.Class` itself (such as `name`) reads that of the `Class` object;
`check()` catches this, as the class has no such static property.

#### Checking against the class

`isAvailable` asks the receiver type's metaclass whether it has a property of this name (a static one, for a static
descriptor), and is recomputed on every read, so properties declared later are picked up. `check()` fails with a single
`IllegalStateException` listing every problem:

- the property doesn't exist (or isn't static);
- the facade is a `var` but the property has no setter or is a final field;
- the property's declared type is unrelated to the facade's type, neither being assignable to the other. The comparison
  is skipped for `Object`, which is what a closure getter reports. A `GString` property counts as related to a `String`
  facade;
- a nullability annotation contradicts the facade: a `Nullable` getter or field with a non-null type, or, for a `var`, a
  `NonNull` setter parameter with a nullable type. Annotations are matched by simple name and read as described under
  [Nullability](#nullability); a setter's hint comes from its parameter's annotation (in Kotlin, `@setparam:`), not from
  one on the setter itself.

When the receiver type is a `Map` or an `Expando` (or a subtype), the class has no say in which keys an instance holds:
`isAvailable` is always `false` and `check()` fails, telling you to check against a sample. Broader receivers that merely
could hold a map, such as `GroovyObject` or `Any`, go through the ordinary lookup, which mostly finds nothing: check
those against a sample too.

#### Checking against a sample

`check(sample)` runs the same checks on an instance, resolved by the sample's kind, and never runs user code:

- **A `Map`** (`GroovyRowResult`, JSON maps, `ConfigObject`) must contain the name as a key, by the map's own
  `containsKey`, so a `GroovyRowResult` matches case-insensitively. A key whose value is `null` counts as present.
  Groovy reads a map's properties as its keys, so bean properties are not considered.
- **An `Expando`** must have the name among its properties.
- **Anything else** must have the property in its own metaclass, which also finds properties added to that one object;
  then writability, type and nullness are checked as for the class.

For a map or `Expando` the value is checked too: `null` needs a nullable type, and any other value must be an instance of
the facade's type (a `GString` counts for `String`). Writability is assumed there. Getters, `propertyMissing` and missing
`ConfigObject` keys, which a read would create, are never touched.

**A sample proves only what it contains.** Another instance of the same type may still lack the property or hold another
type of value, and a sample can't show that a setter exists on a map.

#### Out of reach

Properties served by `propertyMissing`, builder-style access and GPath results (`doc.missing` is an empty node list, so
presence needs a read) can't be checked, since checking them would mean running code. Facades over them work; only the
check can't vouch for them.

## Method facades

`groovyMethod` describes a Groovy method, typically one added through a metaclass, and calls it with typed arguments and
result. Wrap the descriptor in an ordinary Kotlin function to get a typed facade. Name descriptors apart from their
facades: inside `fun String.shout()`, a call `shout()` would resolve to the extension itself.

```kotlin
private val shoutMethod = groovyMethod<String, String>("shout")        // Groovy: String.metaClass.shout = { … }
fun String.shout(): String = shoutMethod(this)

private val padMethod = groovyMethod<String, Int, String>("pad")
fun String.pad(n: Int): String = padMethod(this, n)

class Foo { companion object }
private val makeMethod = groovyStaticMethod<Foo, Foo>("make")          // Groovy: Foo.metaClass.static.make = { … }
fun Foo.Companion.make(): Foo = makeMethod()

shoutMethod.check()                                                    // in a test or at startup
if (padMethod.isAvailable) …
```

### Calling

Every call is dispatched dynamically, so the method need not exist when the descriptor is created, and Groovy's
exceptions, `MissingMethodException` included, propagate unchanged. The type arguments (receiver, up to three
arguments, result) must be written out.

- **Results** are cast to `R`: a value of the wrong type fails with `ClassCastException` (an `Int` is not a `Long`), and
  `null` into a non-null `R` with `NullPointerException`, naming the method. A `GString` returned for a `String` result
  is converted with `toString()`. `R = Unit` means "ignore the result", not "the method returns nothing": whatever comes
  back is discarded.
- **Named arguments** are a leading `Map<String, Any?>` argument: `groovyMethod<Target, Map<String, Any?>, String>("m")`.
- **Four or more arguments** use the escape hatch, which takes the argument types as a list and untyped arguments:
  `groovyMethod<T, R>("m", listOf(String::class, Int::class, Int::class, Int::class))`, called as `m(t, a, b, c, d)`.
  A call with the wrong number of arguments fails with `IllegalArgumentException`.
- Arguments are passed exactly as given, never spread: a single array argument reaches a varargs method as one
  argument.

### Static facades

`groovyStaticMethod` has the same shape without a receiver. It reaches what Groovy sees as static on the class:
statics added Groovy-side and real JVM statics (including `@JvmStatic` companion members). Plain companion members live
on `Foo.Companion` and are callable from Kotlin directly, so they need no facade. Expose the descriptor as an extension
of the companion, as above.

### Checking

`isAvailable` asks the receiver type's metaclass whether it lists a method of this name accepting the declared argument
types (for a static descriptor, a static one), and is recomputed on every read, so methods declared later are picked
up. `check()` fails with `IllegalStateException` naming the type, the method and its argument types if it isn't. Calls
never check first.

A check passes when Groovy has a method that every `T` can be called with, given any values of the declared types, so:

- Declare precise argument types. An argument declared `Any?` doesn't match a `String` parameter, though a call passing a
  `String` would work. Widening and boxing are handled: an `Int` matches an `int` or `long` parameter.
- Declare `T` as the class the method is added to, or a subclass. A method added to `String` isn't found on
  `CharSequence`, and a facade on a supertype over a method only some subtypes have fails the check.
- Overloads that are ambiguous for the declared types leave the method available, but `check()` fails, as a call would.

Blind spots: a method served by `methodMissing` or `invokeMethod`, or added to the metaclass of a single object, makes
the check fail though a call succeeds. The check says nothing about return types. Use it for methods declared on a class
or its metaclass, not ones served dynamically.

### Nullability

Groovy has no nullable types, so a descriptor's type arguments are promises the Kotlin side makes, and only some are
enforced.

- **Results are enforced at the call.** Declare `R` nullable whenever the Groovy method can return `null`; Groovy code
  rarely says, so when in doubt, choose nullable.
- **Argument nullability only constrains Kotlin callers.** Groovy accepts `null` for any reference parameter, so `String`
  makes the Groovy side no safer than `String?`, and `String?` no less safe.
- **The metaclass lookup can't tell `String` from `String?`:** both erase to the same type, so passing says nothing
  about `null` handling; only the annotations described below can.
- **`null` into a primitive parameter fails with `MissingMethodException`**, not `NullPointerException`, because Groovy
  finds no method accepting it. An `Int?` argument passes the check but fails at a call with `null`; declare `Int`.
- **Named-argument maps** are `Map<String, Any?>`: a missing key and a `null` value look the same to Groovy, unless the
  method checks `containsKey`.

`check()` also reads nullability annotations on the method it would call, and fails on unsafe contradictions: a
`Nullable` return with a non-null `R`, or a non-null parameter with a nullable argument. It reports every contradiction
at once. The safe directions pass.

- Annotations are matched by simple name, with no annotation library needed: `Nullable`, and `NonNull`, `Nonnull` and
  `NotNull`, as declaration or type-use annotations (Groovy 3's compiler emits only declaration annotations; Java and newer Groovy
  also emit type-use ones).
- Only runtime-retained annotations are visible (JSpecify, JSR-305, Jakarta, Checker Framework). JetBrains annotations,
  which is how Kotlin emits its own nullability (`String?`), are class-retained and give no hints; runtime-retained
  annotations on Kotlin methods do.
- Package or class-level defaults (`@NullMarked`, `@ParametersAreNonnullByDefault`) are ignored: only explicit
  annotations can fail a check.
- Hints come from real class methods only. GDK, extension-module and closure-backed methods give none, and the
  escape-hatch descriptors carry no argument nullability, so they check only the return.
- Annotations never affect `isAvailable` or calls.

## Building GStrings

A Kotlin string template is a plain `String`: the values are pasted into the text. Some Groovy APIs treat a `GString`'s
values differently from its text. `gstring` builds a real `GString` from a Kotlin template, with `value(x)` marking each
value:

```kotlin
val g = gstring { "Hello, ${value(name)}! You have ${value(count)} new messages." }
g.strings   // ["Hello, ", "! You have ", " new messages."]
g.values    // [name, count]
g.toString() // "Hello, Ada! You have 3 new messages."
```

A recorded value whose marker is missing from the returned text, used twice, or taken from another `gstring` block
throws `IllegalStateException`.

**Not for SQL.** Don't pass a `gstring` to `groovy.sql.Sql`: `Sql` doesn't bind every value of a GString. Before
Groovy 6, a value written between quotes (`where name = '${value(name)}'`) is pasted into the SQL text, which is an
injection risk (Groovy 6 rejects it unless `groovy.sql.injection.lenient` is set), and `= ${value(null)}` is rewritten
to `is null`, so it matches `NULL` rows. For database access use
[groovy-sql-extensions](../groovy-sql-extensions/README.md), which always binds parameters.

## Groovy builders

`withGroovyBuilder` drives any Groovy builder with Groovy's calling conventions; it is tested against `NodeBuilder`,
`ObjectGraphBuilder`, `MarkupBuilder`, `JsonBuilder` and `AntBuilder`. Builder code translates line by line:

```kotlin
// Groovy: repository(url: "scp://repos.example.com/releases") { authentication(userName: "me", password: "secret") }
builder.withGroovyBuilder {
    "repository"("url" to "scp://repos.example.com/releases") {
        "authentication"("userName" to "me", "password" to "secret")
    }
    "a"("href" to "https://example.com", "link text")   // Groovy: a(href: "https://example.com", "link text")
    this["title"] = "Report"                              // property access on the builder
}
```

- **Named arguments.** Every `"key" to value` argument (a `Pair` with a `String` key), wherever it is written, is gathered
  in order into one map passed first, then the other arguments, then the nested block. Such a `Pair` therefore can't be
  passed as an ordinary value.
- **Nested blocks** run against the delegate the builder sets on them (some builders, such as `JsonBuilder`, use an
  internal object rather than themselves). When the builder sets none, they run against the argument it passes if that
  is a `GroovyObject`, else against the enclosing scope, as a Groovy closure would. Builders and their delegates must be
  `GroovyObject`s.
- A call returns what the builder returns (for example `NodeBuilder`'s nodes), and a block's result is returned to the
  builder, `Unit` as `null`.
- `withGroovyBuilder` is inline, so its outermost block can `return` from the enclosing function. Nested blocks can't:
  the builder runs them as Groovy closures.
- Write a nested block after the parentheses: `"m"("a") { … }`. A lambda inside them, `"m"("a", { … })`, is passed to
  the builder as a plain value and never run as a block.
- Builders based on Groovy's `BuilderSupport` (`NodeBuilder`, `MarkupBuilder`, `AntBuilder`, …) wrap an exception
  thrown inside a block in `groovy.lang.GroovyRuntimeException`; the original is its cause.

### Iterating

Iterate the Kotlin way. Build a collection with `map` where the builder takes one, or loop inside a block to produce
one element per item:

```kotlin
json.withGroovyBuilder {
    "authors"(authors.map { mapOf("name" to it.name, "born" to it.born) })   // a JSON array of objects
}
markup.withGroovyBuilder {
    "authors" { authors.forEach { "author"("name" to it.name) } }            // one element per author
}
```

A builder's own collection-plus-block form, Groovy's `authors(list) { a -> … }`, isn't available: the builder passes
each item to the block as its argument, which the block doesn't receive.

### Typed scopes for specific builders

`GroovyBuilderScope` is an interface, so a builder-specific layer can add typed functions by delegation:

```kotlin
// A typed scope for NodeBuilder trees: branch(name) instead of "branch"("name" to name)
class TreeScope(scope: GroovyBuilderScope) : GroovyBuilderScope by scope {
    fun branch(name: String, block: TreeScope.() -> Unit = {}) = "branch"("name" to name) { TreeScope(this).block() }
}

val tree = NodeBuilder().withGroovyBuilder {
    "root" { TreeScope(this).run { branch("a") { branch("b") } } }
}
```

`GroovyBuilderScope`'s members are kept stable for such implementations: this library adds new capabilities as
extension functions, not members. Such scopes inherit the `@GroovyBuilderDsl` marker from `GroovyBuilderScope`, which
stops a nested block from implicitly calling an outer scope's functions (that would send them to the wrong delegate).
Annotate any other receiver type used inside builder blocks with it.
