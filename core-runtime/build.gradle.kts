plugins {
    `java-library`
}

dependencies {
    implementation(project(":core-api"))
    implementation(project(":core-common"))
    implementation(project(":core-platform"))
    implementation(libs.gson)
    compileOnly(libs.spigot.api)
    compileOnly(libs.packetevents.spigot)
    testImplementation(platform(libs.junit6.bom))
    testImplementation(libs.mockbukkit)
    testImplementation(libs.paper.api)
    testImplementation(libs.packetevents.spigot)
    testImplementation(libs.netty.buffer)
}
