# Agent Guidance

Guidance for coding agents (and humans) working in this Gradle composite build: requirements, build commands, conventions, architecture and gotchas. This file is written to be model-neutral; `CLAUDE.md` only imports it (plus any Claude-specific setup). Keep tool- or vendor-specific instructions out of it.

## Requirements

- **Tests must pass.** All code changes must pass `./gradlew :check` before completing a task.
- **Tests must exist.** New public API surface requires corresponding tests in `cores/*/src/jvmTest/kotlin/` (JVM-only) or `cores/*/src/commonTest/kotlin/` (multiplatform). Follow the Kotest `FunSpec` style used in existing tests.
- **README must stay current.** Any change that adds or significantly modifies a public type, interface, factory function, or trait instance must include a corresponding update to the component's `README.md`.
- **Root README must stay current.** When adding a new core, add it to the Components table in the root `README.md`.
- **Be concise.** Avoid unnecessary explanation or narrative.
- **No unsolicited explanations.** Only explain what you're doing if explicitly asked.

## Build Commands

**Always invoke Gradle from the repository root.** Never `cd` into a component directory (`cores/*`, `gradle/*`) to run Gradle — each component is an included build and does not have its own wrapper. Running Gradle from a component directory will fail or produce incorrect results.

```bash
./gradlew :build          # Build all cores
./gradlew :check          # Run tests across all cores (includes each core's checkKotlinAbi)
./gradlew :checkKotlinAbi # Public-API dump check of every core with dumps (:updateKotlinAbi rewrites them)
./gradlew :publish        # Publish to GitHub Packages (requires `GitHubPackagesUsername`/`GitHubPackagesPassword` Gradle properties)
./gradlew dokkaGenerate   # Generate HTML API docs for all cores
```

Single core (included build form, from repository root):
```bash
./gradlew :kotlin-core:build
./gradlew :kotlin-core:allTests
```

## Kotlin Style Guidelines

No detekt is configured yet, so these are not enforced by the build. Follow them as conventions:

- No wildcard imports (only `java.util.*` is allowed).
- Do not catch `Exception`, `RuntimeException`, `Error`, `Throwable`, `NullPointerException`, `IndexOutOfBoundsException`, or `IllegalMonitorStateException`.
- Do not throw `Exception`, `RuntimeException`, `Error`, or `Throwable`.
- No `TODO:`, `FIXME:`, or `STOPSHIP:` markers.
- No unexplained numeric literals in non-test, non-`.kts` source; extract to named constants.
- Remove unused private declarations.

## Architecture

This is a **composite build** of Kotlin Multiplatform libraries, published to GitHub Packages (`maven.pkg.github.com/kelvSYC/kotlin-tools`).

### Build Hierarchy

The root `settings.gradle.kts` composes:

1. **`gradle/`** — Internal build infrastructure (not published):
   - `gradle/libs.versions.toml` — Pins the shared build conventions version (see Shared Build Conventions)
   - `gradle/settings` — Thin local settings plugin (`com.kelvsyc.internal.kotlin-tools.settings`): applies the shared settings plugin to every build

   The Kotlin and Dokka convention plugins are shared; this repository has no convention plugins of its own.

2. **`cores/`** — Published Kotlin Multiplatform libraries (group `com.kelvsyc.kotlin`). Each is an independent included build.

### Shared Build Conventions

The catalog, platform BOM, semver versioning, repositories, toolchain resolver and publishing convention come from [gradle-build-conventions](https://github.com/kelvSYC/gradle-build-conventions) (group `com.kelvsyc.internal`, published to GitHub Packages). The settings plugin `com.kelvsyc.internal.settings` provides:

- the foojay toolchain resolver and the repositories (Maven Central, GitHub Packages for gradle-build-conventions and kotlin-tools, Gradle `libs-releases` for `org.gradle.experimental`)
- the `libs` version catalog (`com.kelvsyc.internal:catalog`) and the platform BOM (`libs.conventions.platform`), whose dependency versions are therefore not declared in this repository
- project versions from git tags (`com.kelvsyc.internal.semver`) and default group handling
- versionless resolution of plugin IDs in exactly the `com.kelvsyc.internal` namespace (not the longer `com.kelvsyc.internal.kotlin-tools.*` IDs, such as the thin settings plugin, which resolve from the included `gradle/settings` build), e.g. `com.kelvsyc.internal.github-publishing` (Maven publication to GitHub Packages; strips the internal platform BOM from published POM and Gradle module metadata, and fails module metadata generation if a published dependency lacks a version)

`gradle/settings` applies it with `apply(plugin = "com.kelvsyc.internal.settings")` rather than a `plugins {}` block: generating a precompiled settings plugin's accessors applies its `plugins {}` block to a stand-in `Settings` after settings evaluation, where Gradle rejects the repositories the shared plugin declares.

The shared version is pinned once, as `gradle-build-conventions` in `gradle/libs.versions.toml`; the thin settings plugin depends on `com.kelvsyc.internal:settings-plugin` at that version, which in turn selects the catalog and platform versions. Dependabot bumps it: `.github/dependabot.yml` gives it the GitHub Packages registry of gradle-build-conventions, with the `DEPENDABOT_PACKAGES_TOKEN` Dependabot secret (a token with `read:packages`) as credentials. A manual bump is that one line.

A bump PR from Dependabot completes itself (`.github/workflows/conventions-bump.yml`): it moves the Gradle wrapper to the Gradle version the new release is built for (`.github/scripts/follow-conventions-gradle.sh`, reading the release's catalog), pushes that to the PR, and enables GitHub auto-merge, so the PR merges once the required checks pass. Dependabot's release-age cooldown (`cooldown` in `.github/dependabot.yml`) exempts `com.kelvsyc.internal:*`, so a conventions release gets its PR on the next run. Other Dependabot PRs are left alone, and Dependabot does not propose standalone Gradle wrapper updates: the wrapper follows the conventions. The push and the auto-merge use the `CONVENTIONS_TOKEN` personal access token, stored in both the Dependabot and Actions secrets (a run started by Dependabot sees only the former, one started by the token's own push only the latter); only those two steps get it, not the Gradle build. A push or merge made with `GITHUB_TOKEN` triggers no workflows, so neither CI on the wrapper change nor the snapshot publish after the merge would run. The shared catalog's `gradle` and `kotlin` versions apply here: keep the wrapper and the Kotlin Gradle plugin in step with them.

GitHub Actions are pinned to a full commit SHA with the full version as a trailing comment (`uses: actions/checkout@<sha> # v7.0.1`), which lets Dependabot classify an update as minor or patch. `.github/workflows/actions-bump.yml` enables auto-merge on a Dependabot Actions PR when the update is minor or patch and every bumped action is from `actions/*`, `github/*`, `dependabot/*`, `gradle/actions`, `anthropics/claude-code-action` or gradle-build-conventions' shared release actions (exempt from Dependabot's cooldown), so the PR merges once the required checks pass. Major bumps and other actions stay manual. It uses the same `CONVENTIONS_TOKEN`, which must be allowed to merge workflow-file changes (a classic token needs the `workflow` scope; a fine-grained token needs Workflows read/write).

Resolving the shared plugin requires GitHub Packages credentials even to configure the build (see Building Requires GitHub Packages Credentials). The Kotlin and Dokka convention plugins are shared too (`com.kelvsyc.internal:kotlin-plugin` and `com.kelvsyc.internal:dokka-plugin`, same version as the rest); cores apply them by their `com.kelvsyc.internal.<name>` IDs, resolved versionless at the pinned version.

### Dependencies Between Cores

All cores share one version, derived from the same repository git tag, so a core's own `version` is always the version of every sibling core it depends on. Declare sibling dependencies with it explicitly — `api("com.kelvsyc.kotlin:kotlin-core:$version")` — and the root composite build substitutes the included build regardless of the version. A versionless declaration would be published versionless (Kotlin Multiplatform target publications ignore `versionMapping`); the shared `github-publishing` convention fails module metadata generation if any published dependency lacks a version (`RequireDependencyVersions`).

### Component Settings Pattern

Every core's `settings.gradle.kts` (as do `metadata` and `aggregation`, with the matching relative path) starts with:
```kotlin
pluginManagement {
    includeBuild("../../gradle/settings")
    // Gradle resolves the included settings plugin's external dependencies with this build's plugin repositories.
    repositories {
        gradlePluginPortal()
        maven("https://maven.pkg.github.com/kelvSYC/gradle-build-conventions") {
            name = "GitHubPackagesBuildConventions"
            credentials {
                username = providers.gradleProperty("gpr.user").orNull ?: System.getenv("GITHUB_ACTOR")
                password = providers.gradleProperty("gpr.key").orNull ?: System.getenv("GITHUB_TOKEN")
            }
        }
    }
}

plugins { id("com.kelvsyc.internal.kotlin-tools.settings") }
```
The `repositories` block is needed because the included settings plugin depends on the shared settings plugin from GitHub Packages, and Gradle resolves those dependencies with the applying build's plugin repositories. Keep the block byte-identical in every settings file.

### Convention Plugins

Shared (from gradle-build-conventions; see its README for details):

- `com.kelvsyc.internal.kotlin-multiplatform-base` — Applies `kotlin("multiplatform")`, the Kotlin consumer-compatibility floors, Kotlin Gradle plugin version and toolchain alignment checks, platform BOM in `commonMain`, Kotest engine/assertions in `commonTest`, `commonMain` platform-import check, Dependency Analysis
- `com.kelvsyc.internal.kotlin-multiplatform-library` — Applies base; enables sources JAR for publication
- `com.kelvsyc.internal.kotlin-multiplatform-jvm` — Applies base; adds JVM target released for Java 17 and compiled with JDK 25, `kotest-runner-junit5` in `jvmTest`, JUnit Platform test task; with `com.kelvsyc.internal.dokka` applied, a javadoc JAR on the `jvm` publication: Dokka Javadoc when every target of the core is JVM, Dokka HTML when it also has JS or native targets (so `kotlin-core` and `dice-core` publish HTML, and a JVM-only KMP core would publish Javadoc)
- `com.kelvsyc.internal.kotlin-multiplatform-native` — Applies base, the KSP and Kotest Gradle plugins (Kotest needs both to run native tests); adds the native target of the build host (`linuxX64`, `macosArm64` or `mingwX64`) and opts native compilations into `ExperimentalForeignApi`. Each host builds and publishes only its own native target
- `com.kelvsyc.internal.kotlin-multiplatform-js` — Applies base; adds JS IR target with Node.js (pinned, overridable with `kelvsycKotlin { nodeVersion }`), KSP and the Kotest Gradle plugin; raises the JS stdlib back to the compiler version. JS-only cores apply `-library` together with `-js`
- `com.kelvsyc.internal.kotlin-jvm-library` — Kotlin JVM library with the same floors and checks, sources jar, Kotest and a `maven` publication; with `com.kelvsyc.internal.dokka` applied, a Dokka Javadoc JAR
- `com.kelvsyc.internal.dokka` — Dokka HTML generation with GitHub source links resolved from git HEAD and JDK/Kotlin standard library links; wires `assemble` → `dokkaGeneratePublicationHtml`
- `com.kelvsyc.internal.github-publishing` — Applies `maven-publish`; configures the GitHub Packages repository, deriving its URL from the `origin` git remote and taking its credentials lazily from the `GitHubPackagesUsername`/`GitHubPackagesPassword` Gradle properties; strips the internal platform BOM (`com.kelvsyc.internal:platform`) from published POM and Gradle module metadata so that consumers don't see an unresolvable dependency. The convention plugins still declare the platform for local resolution. It also applies `com.kelvsyc.internal.publishing-metadata`, which writes name, description, url and scm (from the `origin` remote), the developer and the licenses into every POM. The license comes from the `com.kelvsyc.publishing.license` Gradle property (`Apache-2.0`), which is read per build, so every core's and `metadata`'s own `gradle.properties` sets it (included builds do not inherit the root's), and a new core must set it too. A core licensed differently sets its own value there, or `kelvsycPublishing { license(...) }` in its build script, which replaces the default.
- `com.kelvsyc.internal.kover` — Applies `org.jetbrains.kotlinx.kover` and turns off `kover.reports.total.verify.onCheck`; defines no rules and no CI gate, so coverage is a report on demand and is not part of `check`: `./gradlew :<core>:koverHtmlReport` or `koverXmlReport`. Kover measures common and JVM source only (JS-only builds get empty reports; native and JS code is not measured, Kover #293). Apply it in every core build, as with the other shared plugins, so plugin classpaths stay identical.

Per-core settings go through the shared conventions' extensions rather than raw compiler options, e.g. `luxon-extensions` sets `kelvsycKotlin { languageVersion = KotlinVersion.KOTLIN_2_3 }`.

Dokka external documentation links for third-party libraries are declared in the cores that use them (`guava-extensions`, `commons-lang-extensions`, `commons-numbers-extensions`) with `dokka { dokkaSourceSets.configureEach { externalDocumentationLinks.register(...) } }`; the Guava link takes its version from the `guava` catalog entry.

### Public-API Dumps

Every core but `kotlin-core` sets the shared conventions' public API validation switch, `com.kelvsyc.kotlin.abiValidation=true`, in its own `gradle.properties` (read per build; a new core must set it too, unless it has a native target). Each such core's public API is committed in `cores/<core>/api/`: `<core>.api` for the JVM target, `<core>.klib.api` for JS (`dice-core` has both). The core's `check` runs `checkKotlinAbi`, which fails when the API differs from the dumps; after an intended API change, run `./gradlew :<core>:updateKotlinAbi` (or root `:updateKotlinAbi` for every core) and commit the dumps. The dumps are generated, never edited by hand: `checkKotlinAbi` fails on any byte that differs from what `updateKotlinAbi` writes, and `.gitattributes` marks them `linguist-generated`, so GitHub collapses them in pull requests. The root `checkKotlinAbi`/`updateKotlinAbi` tasks cover the cores whose `gradle.properties` turn the switch on.

The conventions skip projects with a Kotlin/Native target (each host declares only its own native target, so a klib dump would differ between hosts), so `kotlin-core` has no dump and no `checkKotlinAbi` task, and its API changes are not checked. Turning the switch on there has no effect, and the root tasks would then fail looking for its missing `checkKotlinAbi`, so it stays off until the conventions support native targets.

### Dependency License Check

Every core sets the shared conventions' dependency license check switch, `com.kelvsyc.licenseCheck=true`, in its own `gradle.properties` (read per build; a new core must set it too). The core's `check` then runs licensee (`app.cash.licensee`), which fails when a runtime dependency of any target has a license the shared policy does not allow, or none, and `checkLicenseExceptions`, which fails on a core's own exception that no dependency uses. The shared policy lives in gradle-build-conventions; npm dependencies of JS targets are not checked. A core that needs an exception declares it in its own build script with a reason, e.g. `licensee { allowDependency("group", "module", "version") { because("…") } }`; prefer `allowDependency` pinned to the verified version over `ignoreDependencies`. No core needs one yet.

### Testing

Tests use [Kotest](https://kotest.io/) with JUnit Platform (JVM target only).

### Kotlin Consumer Compatibility

The Kotlin Gradle plugin version (catalog `kotlin`) only selects the compiler. What consumers need is set by the `kelvsycKotlin` extension of the shared Kotlin conventions, whose defaults are the floors (deliberately outside the version catalog so Dependabot leaves them alone):

- `languageVersion` (also the API version) = 2.2, and `coreLibrariesVersion` = 2.2.x, so the `kotlin-stdlib` declared in published metadata is 2.2.x. JVM consumers can use Kotlin 2.1+ (compilers read metadata one version ahead).
- Klibs (JS, native) carry the compiler's ABI version, so JS/native consumers need a compiler at least as new as the Kotlin Gradle plugin, whatever the language version is.
- Cores needing newer APIs override per core (e.g. `luxon-extensions` uses 2.3 for stable `kotlin.time.Instant`).

The applied Kotlin Gradle plugin can be silently raised above the catalog version by Gradle's embedded Kotlin (via `kotlin-dsl`) or another build plugin's stdlib requirement. The shared conventions fail the build when the applied plugin version differs from the compiler version they were released for, and when any other `org.jetbrains.kotlin` artifact on the build script classpath differs from the plugin (`checkKotlinToolchainAlignment`): a build plugin depending on a newer `kotlin-bom` can raise e.g. `kotlin-daemon-client` alone, which surfaces as "Could not connect to Kotlin compile daemon" followed by `OutOfMemoryError: Metaspace`. A Metaspace error without that message is more likely the daemon's limit (`org.gradle.jvmargs` in `gradle.properties` sets 1 GiB, as headroom). Gradle shares one plugin classloader between builds whose plugin classpaths are identical, whatever plugin IDs they apply, so the cores share one copy of the shared plugins; a build with a different classpath loads a second copy of the whole Kotlin/KSP/Dokka/Dependency Analysis/Kotest stack, about 70 MiB. Do not apply a repository-local convention plugin next to the shared ones in only some builds: that build's classpath differs. If a convention is needed, add it to gradle-build-conventions. A Gradle bump that raises embedded Kotlin is fixed by a gradle-build-conventions release, then bumping the single `gradle-build-conventions` pin.

### Versioning

Driven by git tags via the shared semver settings plugin (`com.kelvsyc.internal.semver`), applied through the shared settings plugin.

### JDK Constraints

Published JVM artifacts require Java 17, and the cores are compiled with JDK 25. The shared Kotlin conventions set both through `kelvsycKotlin` (`jvmRelease` = 17, `jvmToolchain` = 25), and do three things:

- Compile with `jvmTarget = 17` and `-Xjdk-release=17`, so only the Java 17 API is available. Lowering `jvmTarget` alone is not enough: against a JDK 21+ class library, `MutableList.removeFirst()` compiles to `java.util.List.removeFirst`, which fails with `NoSuchMethodError` on Java 17.
- Set `options.release = 17` on Java compilation, which makes the published `org.gradle.jvm.version` 17.
- Run tests on JDK 17, which Gradle provisions automatically.

The Kotlin Gradle plugin does not set `org.gradle.jvm.version` on Kotlin Multiplatform JVM targets, so `kotlin-multiplatform-jvm` sets it itself. That covers both the published variants and the JVM classpaths, so a dependency whose Gradle metadata declares a newer JVM fails resolution.

Use LTS JDKs only. Raise the release only if a library needs it. The shared convention plugins and `gradle/settings` are built for Java 21, so Gradle itself runs on JDK 21 or later; the JDK 25 that compiles the cores is a toolchain, provisioned on demand. CI runs Gradle on JDK 25.

## Releasing

Every core, the BOM and the catalog are released together under one version, the `vX.Y.Z` git tag (see Versioning). A release is made by the `Release` workflow (see Running a release); every push to `main` publishes `-SNAPSHOT`s (`publish-snapshot` in `gradle-build.yml`).

**Labels.** A PR's release bump comes from its labels: `release:major`, `release:minor`, none for patch. The rule depends on the latest release tag's major version:

| Change | 0.x | ≥ 1.0 |
|---|---|---|
| API removed or changed (a removed or changed line in a `cores/*/api/*.api` or `*.klib.api` dump) | `release:minor` | `release:major` |
| API added only | none (patch) | `release:minor` |
| Non-API break (`kotlin-core` API removed or changed, which has no dump; source breaks a dump can't show, such as new type parameters on an inline function; documented behavior changed; a consumer floor raised or a target dropped) | `release:minor` (by hand; the PR template's checklist) | `release:major` |
| Fixes, docs, build, dependencies | none (patch) | none (patch) |

While 0.x, `release:major` counts as minor; only the release workflow's `bump: major` input leaves 0.x. A higher label than required is allowed.

**API dumps.** The API rule reads the dumps in `cores/<core>/api/` (see Public-API Dumps). After an intended API change, run `./gradlew :updateKotlinAbi` (or `./gradlew :<core>:updateKotlinAbi`) and commit the dumps with the change.

**Release notes.** A release's notes are a core-by-core breakdown assembled from its PRs' descriptions, so every PR has a "Release notes" section (the PR template has it, with an example in a comment): one bullet per change a consumer will notice, tagged with its core (`- [groovy-extensions] …`), `**Breaking:**` on breaking changes, an "Upgrading" sub-section saying what to change for each breaking change, or just `none` (optionally `: reason`) when nothing changes for consumers. New cores need no bullet; the notes list every core added since the previous release. The `release-notes` job of `release-label.yml` (gradle-build-conventions' shared `release-notes-check` action) fails a PR with no section, a tag that names no core, a breaking label without a Breaking bullet or the reverse, or a breaking change without an Upgrading bullet; a core whose sources change without a bullet only gets a warning. Dependabot's PRs are exempt and appear on one "Dependency updates" line. The description is read when the release runs, so notes can be fixed after merging. The format and syntax are documented in gradle-build-conventions' AGENTS.md (Consumer guidance: release notes).

**Label check.** `.github/workflows/release-label.yml` (job `release-label`) runs gradle-build-conventions' shared `release-label` action, which fails a PR whose labels are below what its own API change (diffed from the merge base) requires, naming the dumps and the required label. It re-runs on labelling, so adding the label fixes it. The bump rules and their tests live in gradle-build-conventions (`.github/actions/`); this repository pins the action by SHA with the release tag as a comment, and Dependabot's `github-actions` updates bump the pin (exempt from the cooldown, and auto-merged by `actions-bump.yml`).

**Conventions bumps.** `conventions-bump.yml` runs gradle-build-conventions' shared `conventions-moves` action, which labels a gradle-build-conventions bump PR `release:minor` when a library in the new release's platform or catalog moves across a breaking version (major changed, or minor changed while 0.x or from a pre-release), since such a move can reach the published POMs. It considers every library of the platform and catalog, including ones no core uses, so a label may be conservative; remove it if no published dependency moved. Otherwise the PR stays unlabelled. Other Dependabot PRs are labelled by the maintainer at merge.

**Repository prerequisites (owner, once).**

- Create the labels `release:major` and `release:minor` (`gh label create release:major`, `gh label create release:minor`). They must exist before `conventions-bump.yml`'s labelling step runs or a PR can use them (both exist).
- Add the `release-label` and `release-notes` checks to the main branch's required status checks. Until then they are advisory; the release workflow applies the API rule again regardless, and assembles whatever notes the PRs have.
- Enable GitHub private vulnerability reporting (repository Settings, Code security), which is the reporting route `SECURITY.md` names.

**Running a release.** Run the `Release` workflow (`.github/workflows/release.yml`, `workflow_dispatch`, from `main` only) with `bump` (`auto`, `patch`, `minor`, `major`) and `dry-run`. Run it with `dry-run: true` first and read the plan in the run summary.

1. It releases the commit `main` pointed at when dispatched, and fails unless that commit's `build` check (the `build` job of `gradle-build.yml`) concluded `success`.
2. gradle-build-conventions' shared `release-plan` action computes the version from the latest `vX.Y.Z` tag: the largest bump of the labels of the PRs merged since (first-parent commits of `main`; labels are read at dispatch, so a label added after merge counts), raised to what the API change over that range requires (`raised=` in the plan). Commits with no PR (direct pushes) count as patch and are listed as `direct=`. A `bump` input other than `auto` overrides the result but fails if it is lower. No commits since the latest tag fails. `dry-run` stops here.
3. gradle-build-conventions' shared `release-notes` action assembles the notes from the released PRs' Release notes sections (see **Release notes** above) and writes them to the run summary, so a dry run shows them too.
4. It tags `HEAD` locally (annotated), runs `./gradlew :publish` on Linux, and only after a successful publish pushes the tag and creates the GitHub Release with the assembled notes.

The release runs on one Linux runner, and the native convention publishes only the build host's native target, so `kotlin-core`'s only published native target is `linuxX64` (as with every release so far); macOS and Windows native consumers cannot resolve it.

The first release after the release automation must be at least a minor (`v0.8.0`): v0.7.0 has no API dumps, so the API diff from it sees only added files, and #234 (property facades on any receiver) is a source break that predates the labels. Label #234 `release:minor` or run with `bump: minor`.

**Partial publish.** GitHub Packages refuses to republish a version, so a release that failed during `:publish` leaves some packages published at that version. Delete that version from every package that has it (repository Packages, or `gh api -X DELETE /user/packages/maven/<package>/versions/<id>`), delete the remote tag if it was pushed (`git push origin :refs/tags/vX.Y.Z`) and any GitHub Release, then re-run the workflow.

**Publish and tag succeeded, release creation failed.** If `:publish` and the tag push succeeded but `gh release create` failed, the packages are fine: do not delete them or the tag. Create the release by hand with `gh release create vX.Y.Z --verify-tag --generate-notes`.

## Critical Gotchas

### Never `cd` Into Components ⚠️

This is a composite build. All Gradle commands must run from the repository root using the root wrapper (`./gradlew`). Do **not** `cd cores/kotlin-core && ./gradlew build` — the components do not have their own Gradle wrapper and rely on the root build for resolution of included builds, convention plugins, and the version catalog.

### Publishing Requires Credentials ⚠️

`./gradlew :publish` requires credentials: the `GitHubPackagesUsername`/`GitHubPackagesPassword` Gradle properties (for example in `~/.gradle/gradle.properties`, or as `ORG_GRADLE_PROJECT_GitHubPackagesUsername`/`ORG_GRADLE_PROJECT_GitHubPackagesPassword` environment variables). The publishing repository reads them at execution, which keeps the publish tasks configuration-cache compatible. Without them, it fails. Resolving dependencies from GitHub Packages is separate and still uses the `gpr.user`/`gpr.key` Gradle properties, else `GITHUB_ACTOR`/`GITHUB_TOKEN` (see Building Requires GitHub Packages Credentials). The publish repository URL is derived from the `origin` git remote, so `origin` must point at the GitHub repository.

### Building Requires GitHub Packages Credentials ⚠️

The shared build conventions are resolved from GitHub Packages when the build is configured, so every Gradle invocation needs credentials with `read:packages`: the `gpr.user`/`gpr.key` Gradle properties (e.g. in `~/.gradle/gradle.properties`), else the `GITHUB_ACTOR`/`GITHUB_TOKEN` environment variables. CI jobs that run Gradle need `packages: read` permission and both variables set.

### Core Settings Pattern ⚠️

Do not modify the `pluginManagement`/`plugins` blocks in each core's `settings.gradle.kts` (see Component Settings Pattern under Architecture) — they wire up the composite build and must stay identical across settings files.

## Quick Navigation

- **Architecture & build hierarchy**: see Architecture above
- **Shared conventions pin**: `gradle/libs.versions.toml` (the catalog itself comes from gradle-build-conventions)
- **Convention plugins**: shared, in gradle-build-conventions
- **Source code**: `cores/*/src/commonMain/kotlin/`
- **Tests**: `cores/*/src/commonTest/kotlin/` and `cores/*/src/jvmTest/kotlin/`
