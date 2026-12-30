plugins {
    id("kotlin-module")
    // Shares the test fakes and the scenario builder with the tests of other modules, such as card packs.
    `java-test-fixtures`
}

// No project dependencies: core holds the rules and must not know about console, network or card packs.

dependencies {
    // Asks players in parallel during the Nope window and waits with a timeout (rule 12).
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
    testFixturesImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
}
