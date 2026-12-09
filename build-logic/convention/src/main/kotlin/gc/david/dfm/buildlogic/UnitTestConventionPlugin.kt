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
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.project

/**
 * JUnit 5 unit tests with Mockito and coroutines-test. Apply it after the module's dfm plugin.
 *
 * Android modules also get `:support:test` and its `CoroutineExtension`. Plain JVM modules
 * (dfm.jvm.library) don't, because `:support:test` is an Android library; they have no Main
 * dispatcher to swap anyway, and dfm.jvm.library already runs their tests on JUnit Platform.
 */
class UnitTestConventionPlugin : Plugin<Project> {

    override fun apply(target: Project) = with(target) {
        val isAndroid = extensions.findByName("android") != null
        check(isAndroid || pluginManager.hasPlugin("org.jetbrains.kotlin.jvm")) {
            "$path: apply an Android or JVM dfm plugin before dfm.unit-test"
        }
        if (isAndroid) {
            android.testOptions.unitTests.all { it.useJUnitPlatform() }
        }

        dependencies {
            "testImplementation"(libs.library("coroutines-test"))
            "testImplementation"(libs.library("junit-jupiter-api"))
            "testImplementation"(libs.library("junit-jupiter-params"))
            "testImplementation"(libs.library("mockito"))
            "testImplementation"(libs.library("mockito-kotlin"))
            if (isAndroid) {
                "testImplementation"(project(TEST_SUPPORT_PATH))
            }

            "testRuntimeOnly"(libs.library("junit-jupiter-engine"))
            "testRuntimeOnly"(libs.library("junit-platform-launcher"))
        }
    }

    private companion object {
        const val TEST_SUPPORT_PATH = ":support:test"
    }
}
