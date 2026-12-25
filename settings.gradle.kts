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
        // cacah, our JaCoCo fork: the tooling is pinned to a tag below, and JitPack is where
        // that tag is published.
        maven { url = uri("https://jitpack.io") }
    }
}
rootProject.name = "kemas"
include(":app")
