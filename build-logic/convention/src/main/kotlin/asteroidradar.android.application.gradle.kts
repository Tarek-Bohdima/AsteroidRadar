/*
 * MIT License Copyright (c) 2021. Tarek Bohdima
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy of
 * this software and associated documentation files (the "Software"), to deal in
 * the Software without restriction, including without limitation the rights to
 * use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies
 * of the Software, and to permit persons to whom the Software is furnished to do
 * so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */

import com.android.build.api.dsl.ApplicationExtension

// Composed conventions for any Android application module. SDK / JVM / plugin
// application lives here so feature module #2 can opt in with
// `plugins { id("asteroidradar.android.application") }` and skip 30 lines of
// boilerplate. Module-specific config (namespace, applicationId, version,
// signing, buildTypes) stays in the consuming script.
//
// Phase 9c retired Data Binding + `androidx.navigation.safeargs.kotlin`
// (replaced by Nav-Compose typed routes). Phase 13a retired `kotlin-kapt` —
// Hilt 2.59+ uses Palantir's javapoet fork (no JavaPoet 1.10 leak) and its
// compiler now runs through KSP. The kotlinx-serialization compiler plugin
// stays — required by the @Serializable Asteroid that Nav-Compose encodes
// into route arguments.
// AGP 9.0 has built-in Kotlin support — `org.jetbrains.kotlin.android` is no
// longer applied (and would error out if it were). The Kotlin compile tasks
// are still configured via the Kotlin Gradle plugin types, since AGP's built-in
// support uses the same task classes.
plugins {
    id("com.android.application")
    id("com.autonomousapps.dependency-analysis")
    id("org.jetbrains.kotlin.plugin.parcelize")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
}

extensions.configure<ApplicationExtension> {
    // Compile-time API floor. Raised to the 37.1 minor platform release because
    // Compose 1.13.0 (Compose BOM 2026.11.01) AAR metadata requires compiling
    // against API 37.1+. `compileSdkMinor = 1` is AGP 9's minor-SDK selector.
    // targetSdk stays 36 and minSdk stays 26 (no breaking-for-users bump per the
    // SemVer table in CLAUDE.md) — this only raises the compile-time API floor.
    compileSdk = 37
    compileSdkMinor = 1

    defaultConfig {
        minSdk = 26
        targetSdk = 36
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        buildConfig = true
    }

    // Android Lint runs on every release build and is gated in CI. Existing
    // warnings live in each module's `lint-baseline.xml` (regenerate via
    // `./gradlew :<module>:updateLintBaseline`); new warnings fail the build.
    lint {
        baseline = file("lint-baseline.xml")
        checkReleaseBuilds = true
        abortOnError = true
    }
}

// JVM target on the Kotlin compile tasks. The legacy `kotlinOptions { }` DSL
// was promoted from deprecation to error in Kotlin 2.3; configure via the
// Provider-based `compilerOptions` API instead.
tasks.withType(org.jetbrains.kotlin.gradle.tasks.KotlinCompile::class.java).configureEach {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}
