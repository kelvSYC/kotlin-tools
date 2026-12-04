## Release notes
<!--
One bullet per change consumers will notice, tagged with its component (the directory name under cores/):
- [groovy-extensions] `groovyProperty` reaches static properties through companions
- [groovy-extensions] **Breaking:** `groovyProperty` now takes receiver and value type parameters
A change that breaks consumers is marked **Breaking:**, needs the release:minor label (release:major from 1.0),
and needs an Upgrading bullet saying what to change:
### Upgrading
- [groovy-extensions] Drop explicit single type arguments to `groovyProperty`
Nothing for consumers to notice? Replace this section's content with: none (optionally ": reason").
-->

## Release

Add the label `release:minor` (while on 0.x) if this PR:

- removes or changes public API (CI enforces this from the `cores/*/api/*.api` dumps)
- removes or changes `kotlin-core`'s public API (it has no dump, so CI can't see it)
- breaks source compatibility without changing a dump (e.g. new type parameters on an inline function, which break explicit type arguments)
- changes documented behavior (conversions, exceptions, defaults)
- raises a consumer floor (Kotlin language/API version, `kotlin-stdlib`, Java release) or a supported library range (e.g. Groovy), or drops a target

From 1.0, a breaking API change needs `release:major` and an API addition needs `release:minor`.

Otherwise, no label.
