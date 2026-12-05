plugins {
    java
    alias(libs.plugins.shadow)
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

tasks.jar {
    enabled = false
    dependsOn(tasks.shadowJar)
}

tasks.shadowJar {
    archiveClassifier.set("")
    dependencies {
        exclude(dependency("com.google.errorprone:error_prone_annotations:.*"))
    }
    relocate("net.kyori", "dev.pandadevx.core.internal.kyori")
    relocate("com.google.gson", "dev.pandadevx.core.internal.gson")
    filesMatching("META-INF/services/**") {
        duplicatesStrategy = DuplicatesStrategy.INCLUDE
    }
    mergeServiceFiles()
}
