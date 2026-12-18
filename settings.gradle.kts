pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "VPlay"
include(":app")

// Patched versions of transitive dependencies flagged by Dependabot. Most come from the
// Android Gradle Plugin's build/lint tooling; Guava and friends also ship in the app via
// Media3. Both the project configurations (Android flavor) and the build-script classpath
// (JVM flavor) are pinned so the build never resolves the vulnerable releases.
val pinnedLibraries = listOf(
    "org.bouncycastle:bcprov-jdk18on" to "1.87",
    "org.bouncycastle:bcpkix-jdk18on" to "1.87",
    "org.bouncycastle:bcutil-jdk18on" to "1.87",
    "org.bitbucket.b_c:jose4j" to "0.9.7",
    "org.jdom:jdom2" to "2.0.6.1",
    "org.apache.commons:commons-lang3" to "3.22.0",
    "org.apache.httpcomponents:httpclient" to "4.5.14",
)

val projectPins = pinnedLibraries + ("com.google.guava:guava" to "33.8.0-android")
val buildscriptPins = pinnedLibraries + ("com.google.guava:guava" to "33.8.0-jre")

gradle.beforeProject {
    configurations.configureEach {
        resolutionStrategy {
            projectPins.forEach { (module, version) -> force("$module:$version") }
        }
    }
    buildscript.configurations.configureEach {
        resolutionStrategy {
            buildscriptPins.forEach { (module, version) -> force("$module:$version") }
        }
    }
}
