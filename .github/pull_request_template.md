## Release

Add the label `release:minor` (while on 0.x) if this PR:

- removes or changes public API (CI enforces this from the `cores/*/api/*.api` dumps)
- removes or changes `kotlin-core`'s public API (it has no dump, so CI can't see it)
- breaks source compatibility without changing a dump (e.g. new type parameters on an inline function, which break explicit type arguments)
- changes documented behavior (conversions, exceptions, defaults)
- raises a consumer floor (Kotlin language/API version, `kotlin-stdlib`, Java release) or a supported library range (e.g. Groovy), or drops a target

From 1.0, a breaking API change needs `release:major` and an API addition needs `release:minor`.

Otherwise, no label.
