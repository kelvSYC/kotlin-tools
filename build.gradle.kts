plugins {
    base
    publishing
}

group = "com.kelvsyc"

val components = file("cores").list { dir, _ -> dir.isDirectory }?.toList().orEmpty()

tasks.clean {
    components.forEach {
        dependsOn(gradle.includedBuild(it).task(":$name"))
    }
    dependsOn(gradle.includedBuild("metadata").task(":bom:$name"))
}

tasks.assemble {
    components.forEach {
        dependsOn(gradle.includedBuild(it).task(":$name"))
    }
    dependsOn(gradle.includedBuild("aggregation").task(":dokka:$name"))
}

tasks.check {
    components.forEach {
        dependsOn(gradle.includedBuild(it).task(":$name"))
    }
}

tasks.build {
    components.forEach {
        dependsOn(gradle.includedBuild(it).task(":$name"))
    }
    dependsOn(gradle.includedBuild("metadata").task(":catalog:generateCatalogAsToml"))
    dependsOn(gradle.includedBuild("aggregation").task(":dokka:$name"))
    dependsOn(gradle.includedBuild("metadata").task(":bom:$name"))
}

// Cores whose own gradle.properties turn on the shared conventions' public API validation. Cores with a native target
// (kotlin-core) are skipped by the conventions and have no checkKotlinAbi task, so they leave the switch off.
val abiComponents = components.filter {
    val properties = java.util.Properties()
    file("cores/$it/gradle.properties").takeIf { f -> f.isFile }?.reader()?.use(properties::load)
    properties.getProperty("com.kelvsyc.kotlin.abiValidation") == "true"
}

listOf("checkKotlinAbi", "updateKotlinAbi").forEach { abiTask ->
    tasks.register(abiTask) {
        abiComponents.forEach {
            dependsOn(gradle.includedBuild(it).task(":$abiTask"))
        }
    }
}

tasks.register("dokkaGenerate") {
    dependsOn(gradle.includedBuild("aggregation").task(":dokka:dokkaGeneratePublicationHtml"))
}

tasks.publish {
    components.forEach {
        dependsOn(gradle.includedBuild(it).task(":$name"))
    }
    dependsOn(gradle.includedBuild("metadata").task(":catalog:$name"))
    dependsOn(gradle.includedBuild("metadata").task(":bom:$name"))
}
