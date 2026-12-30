plugins {
    id("kotlin-module")
    application
}

dependencies {
    implementation(project(":core"))
    implementation(project(":bots"))
    implementation(project(":network"))
    // Runtime only: app finds card packs through ServiceLoader and cannot reference their classes in code,
    // so the compiler itself stops app from depending on one particular pack.
    runtimeOnly(project(":base-game"))
    // The console reads the keyboard through a channel, so a question can be cancelled (the Nope window).
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
    testImplementation(testFixtures(project(":core")))
}

application {
    mainClass = "explodingkittens.app.MainKt"
}

tasks.named<JavaExec>("run") {
    // Gradle does not pass the keyboard on to the program it runs unless told to.
    standardInput = System.`in`
}
