plugins {
    java
}

dependencies {
    compileOnly(project(":core-api"))
    compileOnly(libs.spigot.api)
}

// Exercise the published artifact, including the API JAR's packaging.
configurations.compileClasspath {
    attributes.attribute(LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE, objects.named(LibraryElements.JAR))
}

tasks.processResources {
    val pluginVersion = project.version.toString()
    inputs.property("pluginVersion", pluginVersion)
    filesMatching("plugin.yml") {
        expand("version" to pluginVersion)
    }
}
