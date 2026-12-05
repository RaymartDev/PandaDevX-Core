plugins {
    `java-library`
}

dependencies {
    compileOnly(libs.spigot.api)
    implementation(project(":core-api"))
    implementation(project(":core-common"))

    testImplementation(platform(libs.junit6.bom))
    testImplementation(libs.mockbukkit)
    testImplementation(libs.paper.api)
}
