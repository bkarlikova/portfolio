plugins {
    id("kotlin-module")
}

dependencies {
    implementation(project(":core"))
    testImplementation(testFixtures(project(":core")))
    // Only the tests use the base game, to let bots play whole games; the bot itself knows no cards.
    testImplementation(project(":base-game"))
}
