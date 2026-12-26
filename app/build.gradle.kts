plugins {
    id("com.android.application")
    jacoco
    kotlin("android")
    kotlin("plugin.compose")
    kotlin("plugin.serialization")
    id("app.cash.paparazzi")
}

// The native ABIs the APK carries. arm64-v8a is what the phones run, and it stays the default.
// A campaign on the emulator has to install the app on x86_64, so it asks for its own list:
// -Pkemas.abis=arm64-v8a,x86_64 (see .github/workflows/bombadil-android.yml).
val apkAbis: List<String> =
    providers.gradleProperty("kemas.abis").orNull
        ?.split(',')
        ?.map { it.trim() }
        ?.filter { it.isNotEmpty() }
        ?: listOf("arm64-v8a")

android {
    namespace = "com.vanipy.kemas"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.vanipy.kemas"
        minSdk = 26
        targetSdk = 35
        versionCode = 9
        versionName = "0.3.3"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        ndk {
            abiFilters += apkAbis
        }
    }

    buildTypes {
        debug {
            // The instrumented run measures the app's own code on a device, which is where the
            // model, the camera binding and the Compose-generated lambdas can only run. Both of
            // these are needed: enableAndroidTestCoverage alone makes the device run write
            // nothing, because it is the androidTest APK that has to be built for coverage.
            enableAndroidTestCoverage = true
            isTestCoverageEnabled = true
        }
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.systemProperty("robolectric.graphicsMode", "NATIVE")
                // One JVM per test class. On CI the whole suite in one JVM ends with every Compose
                // test failing "Compose did not get idle ... infinite composition loop", while the
                // same classes pass when they run in small groups on the same runner: App* green,
                // Camera* green, either alone. Robolectric keeps a sandbox per class, and something
                // about a long-lived worker stops Compose settling after a few of them. The classes
                // no longer share a JVM rather than the failure being excused, and nothing any test
                // asserts changes. It costs JVM startups, which is the slower, honest version.
                it.forkEvery = 1
                // Robolectric fetches the android-all jar it runs against at test time, with its own
                // downloader, which does not read the mirrors in settings.gradle.kts: on 2026-12-26
                // the unit job went red with MavenArtifactFetcher AssertionError while every mirror
                // Gradle uses was fine. Point that downloader at the same mirror so one flaky origin
                // cannot fail a run whose code is sound.
                it.systemProperty(
                    "robolectric.dependency.repo.url",
                    "https://maven-central.storage-download.googleapis.com/maven2/",
                )
                // Robolectric defines the app's classes in its own sandbox classloader, which
                // reports no source location; without this every class a Robolectric test
                // exercises is measured as if it never ran. jdk.internal.* is out because the JDK's
                // loader is not this app's code.
                it.extensions.configure<org.gradle.testing.jacoco.plugins.JacocoTaskExtension> {
                    setIncludeNoLocationClasses(true)
                    setExcludes(listOf("jdk.internal.*"))
                }
            }
        }
    }
}

dependencies {
    val camerax = "1.3.4"
    implementation(platform("androidx.compose:compose-bom:2024.09.03"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.6")
    implementation("androidx.camera:camera-core:$camerax")
    implementation("androidx.camera:camera-camera2:$camerax")
    implementation("androidx.camera:camera-lifecycle:$camerax")
    implementation("androidx.camera:camera-view:$camerax")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("org.tensorflow:tensorflow-lite:2.17.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1") // test-only, not in the APK
    // CameraX's ProcessCameraProvider is final with a package-private constructor, so the inline
    // mock maker is the only way a JVM test can hand the binding a provider to forward to.
    testImplementation("org.mockito:mockito-core:5.14.2") // test-only, not in the APK
    // Compose screens are driven the way a person drives them: find by text, press it.
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("androidx.test.ext:junit:1.2.1")
    testImplementation("androidx.test:core:1.6.1")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation(platform("androidx.compose:compose-bom:2024.09.03"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test:runner:1.6.2")
}

// ---- coverage ------------------------------------------------------------------------------
// The measured classes are the ones the build actually writes, read from the directories rather
// than a guessed single path: Kotlin puts its output under tmp/kotlin-classes, Java under
// intermediates/javac. R and BuildConfig are generated from the manifest and resources, not
// written in this repo, so they are the only classes left out.
jacoco { toolVersion = "0.8.12" }

val appClasses = files(
    fileTree(layout.buildDirectory.dir("tmp/kotlin-classes/debug")) {
        include("com/vanipy/kemas/**")
        exclude("**/R.class", "**/R\$*.class", "**/BuildConfig.class")
    },
    fileTree(layout.buildDirectory.dir("intermediates/javac/debug/compileDebugJavaWithJavac/classes")) {
        include("com/vanipy/kemas/**")
        exclude("**/R.class", "**/R\$*.class", "**/BuildConfig.class")
    }
)

// Both layouts AGP has used for the unit-test execution data, listed together: an empty
// executionData set makes the report task skip silently, which reads as "nothing to report".
val unitData = fileTree(layout.buildDirectory) {
    include("outputs/unit_test_code_coverage/debugUnitTest/**/*.exec")
    include("jacoco/testDebugUnitTest.exec")
}

tasks.register<JacocoReport>("jacocoTestReport") {
    dependsOn("testDebugUnitTest")
    classDirectories.setFrom(appClasses)
    sourceDirectories.setFrom(files("src/main/java"))
    // This box cannot always finish the whole suite inside one shell window, so the tests can be
    // run in parts and their exec files merged here: anything copied into build/jacoco-parts is
    // read alongside the ordinary unit-test data.
    executionData.setFrom(
        unitData,
        fileTree(layout.buildDirectory.dir("jacoco-parts")) { include("*.exec") },
    )
    reports {
        xml.required.set(true)
        html.required.set(true)
        csv.required.set(true)
    }
}
