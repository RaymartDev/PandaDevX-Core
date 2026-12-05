rootProject.name = "PandaCore"

include("core-api", "core-common", "core-platform", "core-runtime", "core-plugin")
include("test-consumer")

dependencyResolutionManagement {
    repositories {
        mavenCentral()
        exclusiveContent {
            forRepository { maven("https://hub.spigotmc.org/nexus/repository/snapshots/") }
            filter { includeModule("org.spigotmc", "spigot-api") }
        }
        exclusiveContent {
            forRepository { maven("https://repo.codemc.io/repository/maven-releases/") }
            filter { includeGroup("com.github.retrooper") }
        }
    }
}
