plugins {
    id("kotlin-module")
    id("org.jetbrains.kotlin.plugin.serialization")
}

dependencies {
    implementation(project(":core"))
    // Messages are typed classes turned into JSON, so no side reads keywords out of text (requirement 17).
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
    testImplementation(testFixtures(project(":core")))
    // Only the tests use these, to play whole games through the network layer.
    testImplementation(project(":base-game"))
    testImplementation(project(":bots"))
}