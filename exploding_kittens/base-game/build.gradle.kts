plugins {
    id("kotlin-module")
}

dependencies {
    implementation(project(":core"))
    // core's test fakes and scenario builder.
    testImplementation(testFixtures(project(":core")))
}
