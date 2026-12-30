plugins {
    `kotlin-dsl`
}

repositories {
    mavenCentral()
    gradlePluginPortal()
}

dependencies {
    implementation("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.21")
    // Generates the JSON code for the network messages; must match the Kotlin version above.
    implementation("org.jetbrains.kotlin:kotlin-serialization:2.4.21")
    // Turns the doc comments into a website; only `./gradlew dokkaGenerate` runs it, never build or test.
    implementation("org.jetbrains.dokka:dokka-gradle-plugin:2.2.0")
}
