plugins {
    // Load the Kotlin plugin once so all subprojects share the same plugin classloader.
    alias(libs.plugins.kotlin.multiplatform) apply false
    id("conventions.kover")
    id("conventions.dokka")
}

dependencies {
    kover(projects.regexpTrie)

    dokka(projects.regexpTrie)
}

dokka {
    moduleName = "Kotlin Regexp Trie"
}
