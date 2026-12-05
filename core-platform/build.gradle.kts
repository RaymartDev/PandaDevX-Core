plugins {
    `java-library`
}

dependencies {
    compileOnly(libs.spigot.api)
    implementation(project(":core-api"))
    implementation(project(":core-common"))
}
