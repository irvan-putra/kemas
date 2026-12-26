pluginManagement {
    repositories {
        google()
        // Mirror of Maven Central, tried before the origin, for the same reason menit carries one:
        // a flaky repo1.maven.org fails a build that has nothing wrong with it. Robolectric fetches
        // its android-all jar at test time and was the first to go red on that flake here (119 of
        // 187 tests, MavenArtifactFetcher: IOException). mavenCentral() stays as the fallback for
        // anything the mirror does not carry.
        maven { url = uri("https://maven-central.storage-download.googleapis.com/maven2/") }
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        maven { url = uri("https://maven-central.storage-download.googleapis.com/maven2/") }
        mavenCentral()
    }
}
rootProject.name = "kemas"
include(":app")
