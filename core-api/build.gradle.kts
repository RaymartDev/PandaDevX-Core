plugins {
    `java-library`
}

base.archivesName.set("panda-core-api")

dependencies {
    compileOnly(libs.spigot.api)
}
