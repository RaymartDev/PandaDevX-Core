plugins {
    `java-library`
}

dependencies {
    compileOnly(libs.spigot.api)
    compileOnly(libs.bungeecord.serializer)
    implementation(project(":core-api"))
    implementation(project(":core-common"))
    implementation(libs.adventure.minimessage)
    implementation(libs.adventure.gson)
    implementation(libs.gson)

    testImplementation(platform(libs.junit6.bom))
    testImplementation(libs.mockbukkit)
    testImplementation(libs.paper.api)
}
