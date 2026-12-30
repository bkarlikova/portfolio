// Shared setup for every Kotlin module, so the five build files only state what differs:
// their dependencies.
plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.dokka")
}

repositories {
    mavenCentral()
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    testImplementation(platform("org.junit:junit-bom:5.13.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    // Runs suspend functions in tests, with virtual time instead of real waiting.
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
}

val testSummary = gradle.sharedServices.registerIfAbsent("testSummary", TestSummary::class.java) {}

tasks.test {
    useJUnitPlatform()
    // Only failures go through Gradle's own logging, which shows the error but puts an empty line before
    // every test; passed and skipped tests are printed by the listener below, one line each.
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.SHORT
    }
    // Tests are named after the rule they check ("R12 ..."), so `--tests '*R12*'` runs one rule across
    // all modules; a module without tests for that rule is skipped instead of failing the build.
    filter.isFailOnNoMatchingTests = false

    // Whoever runs `./gradlew test` wants to see the tests run, so they are never skipped as up to date
    // when nothing changed since the last run. The whole suite takes about ten seconds.
    outputs.upToDateWhen { false }

    val moduleName = project.name
    usesService(testSummary)
    addTestListener(object : TestListener {
        override fun afterTest(testDescriptor: TestDescriptor, result: TestResult) {
            val outcome = when (result.resultType) {
                TestResult.ResultType.SUCCESS -> "PASSED"
                TestResult.ResultType.SKIPPED -> "SKIPPED"
                else -> return
            }
            val testClass = testDescriptor.className?.substringAfterLast('.')
            // A parameterized test runs once per case; its parent is the test method, which names what it checks.
            val method = testDescriptor.parent?.displayName?.takeIf { it != testClass }
            println(listOfNotNull(testClass, method, testDescriptor.displayName).joinToString(" > ") + " $outcome")
        }

        override fun afterSuite(suite: TestDescriptor, result: TestResult) {
            if (suite.parent == null && result.testCount > 0) {
                testSummary.get().add(
                    moduleName,
                    TestSummary.Counts(result.testCount, result.successfulTestCount, result.failedTestCount, result.skippedTestCount),
                )
            }
        }

        override fun beforeSuite(suite: TestDescriptor) {}
        override fun beforeTest(testDescriptor: TestDescriptor) {}
    })
}
