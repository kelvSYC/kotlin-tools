plugins {
    id("com.kelvsyc.internal.dokka")
    id("com.kelvsyc.internal.github-publishing")
    id("com.kelvsyc.internal.kotlin-jvm-library")
    id("com.kelvsyc.internal.kover")
    `jvm-test-suite`
}

group = "com.kelvsyc.kotlin"

val groovy3 = libs.groovy3
// `libs.groovy` is a group accessor (the catalog also has groovy-sql entries); asProvider() is the entry itself.
val latestGroovy = libs.groovy.asProvider()

fun majorOf(groovy: Provider<MinimalExternalModuleDependency>) =
    checkNotNull(groovy.get().version) { "Groovy catalog entries must declare a version" }.substringBefore('.')

// Consumers bring their own Groovy (3.x as org.codehaus.groovy, 4+ as org.apache.groovy), so it is never published as a
// dependency: compile against the oldest supported line, and test against it and the newest.
// Real builders for the builder DSL's smoke tests (and groovy-sql for the property facades), per Groovy line.
val groovy3BuilderModules = listOf(libs.groovy.xml3, libs.groovy.json3, libs.groovy.ant3, libs.groovy.sql3)
val latestGroovyBuilderModules = listOf(libs.groovy.xml, libs.groovy.json, libs.groovy.ant, libs.groovy.sql)

dependencies {
    compileOnly(groovy3)
    testImplementation(groovy3)
    groovy3BuilderModules.forEach { testImplementation(it) }
}

val kotestModules = listOf(
    "io.kotest:kotest-assertions-core",
    "io.kotest:kotest-assertions-shared",
    "io.kotest:kotest-framework-engine",
    "io.kotest:kotest-runner-junit5",
)

testing {
    suites {
        named<JvmTestSuite>("test") {
            dependencies {
            }
            targets.configureEach {
                testTask.configure { systemProperty("groovy.expected.major", majorOf(groovy3)) }
            }
        }
        register<JvmTestSuite>("latestGroovyTest") {
            dependencies {
                implementation(project())
                implementation(latestGroovy)
                latestGroovyBuilderModules.forEach { implementation(it) }
                implementation(platform(libs.conventions.platform))
                kotestModules.forEach { implementation(it) }
            }
            targets.configureEach {
                testTask.configure { systemProperty("groovy.expected.major", majorOf(latestGroovy)) }
            }
        }
    }
}

// Both suites run the same specs.
kotlin.sourceSets.named("latestGroovyTest") {
    kotlin.srcDir("src/test/kotlin")
}

// The specs include those of @PublishedApi internal declarations, so latestGroovyTest sees main's internals as test
// does.
tasks.named<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>("compileLatestGroovyTestKotlin") {
    val mainClasses = kotlin.target.compilations.getByName("main").output.classesDirs
    compilerOptions.freeCompilerArgs.add(provider { "-Xfriend-paths=" + mainClasses.files.joinToString(",") })
}

// Kotlin emits type annotations into the class files only on request; the nullability specs read them reflectively.
tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
    if (name == "compileTestKotlin" || name == "compileLatestGroovyTestKotlin") {
        compilerOptions.freeCompilerArgs.add("-Xemit-jvm-type-annotations")
    }
}

tasks.check {
    dependsOn(testing.suites.named("latestGroovyTest"))
}

// Link Groovy types (Closure, GroovyObject, GString, ...) to Groovy's API docs. These types exist in every supported
// Groovy line, so the latest docs serve, though they may list members newer than Groovy 3.
dokka {
    dokkaSourceSets.configureEach {
        externalDocumentationLinks.register("groovy") {
            url("https://docs.groovy-lang.org/latest/html/api/")
            packageListUrl("https://docs.groovy-lang.org/latest/html/api/element-list")
        }
    }
}
