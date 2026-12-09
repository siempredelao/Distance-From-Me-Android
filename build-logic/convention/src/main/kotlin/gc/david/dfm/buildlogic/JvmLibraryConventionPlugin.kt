/*
 * Copyright (c) 2026 David Aguiar Gonzalez
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package gc.david.dfm.buildlogic

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension

/**
 * A plain Kotlin JVM module with the shared JVM targets and JUnit 5.
 *
 * It also gets a `testDebugUnitTest` task that runs `test`, so `./gradlew testDebugUnitTest`
 * still runs every module's unit tests, Android and JVM alike.
 */
class JvmLibraryConventionPlugin : Plugin<Project> {

    override fun apply(target: Project) = with(target) {
        pluginManager.apply("org.jetbrains.kotlin.jvm")

        extensions.configure<JavaPluginExtension> {
            sourceCompatibility = JAVA_VERSION
            targetCompatibility = JAVA_VERSION
        }
        extensions.configure<KotlinJvmProjectExtension> {
            compilerOptions.jvmTarget.set(JVM_TARGET)
        }
        tasks.withType<Test>().configureEach { useJUnitPlatform() }
        dependencies {
            // Gradle 9 no longer loads the JUnit Platform launcher itself
            "testRuntimeOnly"(libs.library("junit-platform-launcher"))
        }
        tasks.register("testDebugUnitTest") {
            group = "verification"
            description = "Runs the unit tests, like testDebugUnitTest in the Android modules."
            dependsOn("test")
        }
        Unit
    }
}
