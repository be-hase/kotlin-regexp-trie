package conventions

import com.vanniktech.maven.publish.JavadocJar
import com.vanniktech.maven.publish.KotlinMultiplatform
import com.vanniktech.maven.publish.SourcesJar

plugins {
    id("com.vanniktech.maven.publish")
    id("conventions.dokka")
}

// The signing key is injected via ORG_GRADLE_PROJECT_signingInMemoryKey in CI. Skip signing when
// it is absent so that publishToMavenLocal works on a developer machine.
tasks.withType<Sign>().configureEach {
    onlyIf { providers.gradleProperty("signingInMemoryKey").isPresent }
}

mavenPublishing {
    publishToMavenCentral()
    signAllPublications()
    coordinates(
        project.group.toString(),
        project.name,
        project.version.toString(),
    )
    configure(
        KotlinMultiplatform(
            javadocJar = JavadocJar.Dokka("dokkaGeneratePublicationHtml"),
            sourcesJar = SourcesJar.Sources(),
        ),
    )
    afterEvaluate {
        pom {
            name = project.name
            description = project.description
            url = "https://github.com/be-hase/kotlin-regexp-trie"
            licenses {
                license {
                    name = "MIT License"
                    url = "https://opensource.org/license/mit"
                }
            }
            developers {
                developer {
                    id = "be-hase"
                    name = "Ryosuke Hasebe"
                    email = "hsb.1014@gmail.com"
                }
            }
            scm {
                connection.set("scm:git:git://github.com/be-hase/kotlin-regexp-trie.git")
                developerConnection.set("scm:git:ssh://github.com:be-hase/kotlin-regexp-trie.git")
                url.set("https://github.com/be-hase/kotlin-regexp-trie")
            }
        }
    }
}
