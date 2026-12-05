plugins {
    java
}

dependencies {
    compileOnly(libs.spigot.api)
    testImplementation(libs.spigot.api)
    implementation(project(":core-api"))
    implementation(project(":core-runtime"))
    implementation(project(":core-platform"))
}

base.archivesName.set("PandaCore")

tasks.processResources {
    val pluginVersion = project.version.toString()
    val packetEventsVersion = libs.versions.packetevents.get()
    inputs.property("packetEventsVersion", packetEventsVersion)
    filesMatching("packetevents.version") {
        expand("version" to packetEventsVersion)
    }
    inputs.property("pluginVersion", pluginVersion)
    filesMatching("plugin.yml") {
        expand("version" to pluginVersion)
    }
}

val internalJars = configurations.runtimeClasspath.get().incoming.artifactView {
    componentFilter { it is ProjectComponentIdentifier }
}.files

tasks.jar {
    dependsOn(internalJars)
    from(internalJars.elements.map { jars -> jars.map { zipTree(it.asFile) } }) {
        exclude("META-INF/MANIFEST.MF")
    }
}
