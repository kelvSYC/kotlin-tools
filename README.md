# kotlin-tools

A composite build of Kotlin Multiplatform libraries, published to GitHub Packages.

## Components

| Library | Targets | Description |
|---|---|---|
| `kotlin-core` | JVM, JS, Native | Core utilities: property composition and converters |
| `lodash-extensions` | JS | Lodash extensions: function decorators and string utilities |
| `luxon-extensions` | JS | Luxon date/time extensions: Kotlin/kotlinx-datetime interop |
| `decimal-extensions` | JS | Decimal.js extensions: arbitrary-precision decimal arithmetic |
| `immutable-extensions` | JS | Immutable.js extensions: persistent List, Map, and Set with Kotlin idioms |
| `guava-extensions` | JVM | Google Guava extensions |
| `moshi-extensions` | JVM | Moshi JSON serialization extensions |
| `xml-extensions` | JVM | XML tree API and XPath query engine using StAX |
| `snakeyaml-extensions` | JVM | YAML tree API and typed navigation using snakeyaml-engine |
| `commons-lang-extensions` | JVM | Apache Commons Lang 3 extensions |
| `commons-numbers-extensions` | JVM | Apache Commons Numbers extensions |
| `commons-collections-extensions` | JVM | Apache Commons Collections 4 extensions |
| `groovy-extensions` | JVM | Kotlin adapters for Groovy closures and dynamic objects |
| `groovy-sql-extensions` | JVM | Safe, Kotlin-idiomatic database access through groovy.sql |

All libraries are published under the group `com.kelvsyc.kotlin`.

A BOM (`kotlin-tools-bom`) and a Gradle version catalog are also published.

## Consuming these libraries

### Authentication

GitHub Packages requires authentication even for public repositories. You need a GitHub
Personal Access Token (PAT) with the `read:packages` scope.

**In CI (GitHub Actions):** If your repository is under the same GitHub owner, the built-in
`GITHUB_TOKEN` works automatically. Otherwise, store a PAT as a repository secret.

**For local development:** Add credentials to `~/.gradle/gradle.properties`:

```properties
gpr.user=YOUR_GITHUB_USERNAME
gpr.key=ghp_YOUR_PERSONAL_ACCESS_TOKEN
```

### Gradle setup

Add the GitHub Packages repository and version catalog to your `settings.gradle.kts`:

```kotlin
dependencyResolutionManagement {
    repositories {
        mavenCentral()
        maven("https://maven.pkg.github.com/kelvSYC/kotlin-tools") {
            credentials {
                username = providers.gradleProperty("gpr.user").orNull
                    ?: System.getenv("GITHUB_ACTOR")
                password = providers.gradleProperty("gpr.key").orNull
                    ?: System.getenv("GITHUB_TOKEN")
            }
        }
    }

    versionCatalogs {
        create("kotlinTools") {
            from("com.kelvsyc.kotlin:catalog:VERSION")
        }
    }
}
```

Replace `VERSION` with the desired release version from the
[Releases](https://github.com/kelvSYC/kotlin-tools/releases) page.

Every library, the BOM and the catalog are released together under one version. The released versions and their
notes (breaking changes first) are listed on the Releases page. While the version is 0.x, a minor release may break
compatibility and a patch release does not. `-SNAPSHOT` versions of the next release are published from every commit
to `main`.

Then use the catalog aliases in your build:

```kotlin
dependencies {
    implementation(kotlinTools.kotlin.core)
    implementation(kotlinTools.guava.extensions)
}
```

### CI setup (GitHub Actions)

```yaml
- name: Build
  run: ./gradlew build
  env:
    GITHUB_ACTOR: ${{ github.actor }}
    GITHUB_TOKEN: ${{ secrets.GITHUB_TOKEN }}
```

## Contributing

Building this repository requires GitHub Packages credentials, because the shared build
conventions ([gradle-build-conventions](https://github.com/kelvSYC/gradle-build-conventions))
are resolved from GitHub Packages when Gradle configures the build. Use a PAT with the
`read:packages` scope, supplied as the `gpr.user`/`gpr.key` Gradle properties (see
[Authentication](#authentication)) or the `GITHUB_ACTOR`/`GITHUB_TOKEN` environment variables.
Run Gradle from the repository root with JDK 25: `./gradlew :check`.

## License

Apache-2.0. See [LICENSE](LICENSE) for details.
