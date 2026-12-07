plugins {
    `java-library`
}

base.archivesName.set("panda-core-api")

dependencies {
    compileOnly(libs.spigot.api)
    testImplementation(libs.spigot.api)
}

val verifyApiBoundary by tasks.registering {
    dependsOn(tasks.named("compileJava"))
    val classesDir = layout.buildDirectory.dir("classes/java/main")
    inputs.dir(classesDir)
    doLast {
        val forbidden = listOf(
            "com/github/retrooper/packetevents",
            "io/github/retrooper/packetevents",
            "dev/pandadevx/core/runtime"
        )
        classesDir.get().asFileTree.matching { include("**/*.class") }.forEach { classFile ->
            val text = classFile.readBytes().toString(Charsets.ISO_8859_1)
            forbidden.forEach { token ->
                if (text.contains(token)) {
                    throw GradleException("core-api class ${classFile.name} must not reference $token")
                }
            }
        }
    }
}

tasks.named("check") {
    dependsOn(verifyApiBoundary)
}
