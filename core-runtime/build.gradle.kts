plugins {
    `java-library`
}

dependencies {
    implementation(project(":core-api"))
    implementation(project(":core-common"))
    implementation(project(":core-platform"))
    testImplementation(libs.spigot.api)
}
