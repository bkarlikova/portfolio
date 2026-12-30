// Collects the documentation of every module into one website: `./gradlew dokkaGenerate` writes it to
// build/dokka/html, with index.html as the start page.
plugins {
    id("org.jetbrains.dokka")
}

repositories {
    mavenCentral()
}

dokka {
    moduleName = "Exploding Kittens"
}

dependencies {
    dokka(project(":core"))
    dokka(project(":base-game"))
    dokka(project(":bots"))
    dokka(project(":network"))
    dokka(project(":app"))
}