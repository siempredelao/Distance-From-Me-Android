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
import com.google.firebase.crashlytics.buildtools.gradle.CrashlyticsExtension
import java.io.FileInputStream
import java.util.Properties

plugins {
	alias(libs.plugins.dfm.android.application)
	alias(libs.plugins.dfm.android.compose)
	alias(libs.plugins.dfm.unit.test)
	alias(libs.plugins.google.services)
	alias(libs.plugins.crashlytics)
}

val keystorePropertiesFile: File = rootProject.file("keystore.properties")

android {

	namespace = "gc.david.dfm"

	// The release key, from the gitignored keystore.properties. A clone without it still builds debug, tests and lint
	val releaseSigning = keystorePropertiesFile.takeIf { it.exists() }?.let { propertiesFile ->
		val keystoreProperties = Properties().apply { FileInputStream(propertiesFile).use(::load) }
		fun property(name: String): String =
			keystoreProperties.getProperty(name) ?: throw GradleException("keystore.properties has no $name")

		signingConfigs.create("release") {
			keyAlias = property("keyAlias")
			keyPassword = property("keyPassword")
			storeFile = file(property("storeFile"))
			storePassword = property("storePassword")
		}
	}

	defaultConfig {
		applicationId = "gc.david.dfm"
		versionName = libs.versions.appVersionName.get()
		versionCode = libs.versions.appVersionCode.get().toInt()
		androidResources.localeFilters.addAll(listOf("en", "ca", "de", "el", "es", "fr", "it", "pl", "pt", "ro"))
	}

	// Lists the app under Settings › Apps › Language on Android 13+, so a user can pick its language there
	androidResources {
		generateLocaleConfig = true
	}

	buildTypes {
		debug {
			versionNameSuffix = "-dev"

			configure<CrashlyticsExtension> {
				mappingFileUploadEnabled = false
			}
		}

		release {
			isMinifyEnabled = true
			isShrinkResources = true
			signingConfig = releaseSigning
			val proguards = fileTree("proguard") {
				include("*.pro")
			}
			proguardFiles(*proguards.toList().toTypedArray())
		}

		// The release app with canned addresses and elevation, for the Play Store pictures. Never uploaded
		create("screenshots") {
			initWith(getByName("release"))
			matchingFallbacks += "release"

			configure<CrashlyticsExtension> {
				mappingFileUploadEnabled = false
			}
		}
	}

	sourceSets {
		// The release Maps key
		getByName("screenshots").res.directories += "src/release/res"
	}

	buildFeatures {
		buildConfig = true
	}
}

// Without the key, a build that signs the release stops before it starts instead of leaving an unsigned APK or bundle
if (!keystorePropertiesFile.exists()) {
	val signingTasks = listOf("Release", "Screenshots").flatMap { variant ->
		listOf("package$variant", "package${variant}Bundle")
	}
	gradle.taskGraph.whenReady {
		val blocked = allTasks.filter { it.project == project && it.name in signingTasks }
		if (blocked.isNotEmpty()) {
			throw GradleException(
				"keystore.properties is missing from the repository root, so ${blocked.joinToString { it.path }} " +
					"can't sign the app. Add it with storeFile, storePassword, keyAlias and keyPassword, " +
					"or build the debug variant."
			)
		}
	}
}

dependencies {

	implementation(libs.androidx.activity.compose)
	implementation(libs.androidx.activity.ktx)
	implementation(libs.androidx.core.ktx)
	implementation(libs.androidx.preference)
	implementation(libs.splashscreen)
	implementation(libs.coroutines)
	implementation(libs.crashlytics)
	implementation(libs.koin)
	implementation(libs.koin.android)
	implementation(libs.kotlinx.collections.immutable)
	debugImplementation(libs.leakcanary)
	implementation(libs.lifecycle.runtime)
	implementation(libs.lifecycle.viewmodel)
	implementation(libs.lottie.compose)
	implementation(libs.maps.compose)
	implementation(libs.playservices.location)
	implementation(libs.playservices.maps)
	implementation(libs.timber)
	implementation(libs.compose.material.icons)
	implementation(libs.compose.material3)
	implementation(libs.compose.material3.adaptive)
	implementation(libs.compose.ui)
    implementation(project(":core:address"))
    implementation(project(":core:coordinates"))
    implementation(project(":core:design-system"))
    implementation(project(":core:distances"))
    implementation(project(":core:geocoding"))
    implementation(project(":core:settings"))
    implementation(project(":core:units"))
    implementation(project(":features:about"))
    implementation(project(":features:address"))
    implementation(project(":features:app-update"))
    implementation(project(":features:elevation"))
    implementation(project(":features:faq"))
    implementation(project(":features:feedback"))
    implementation(project(":features:opensource"))
    implementation(project(":features:settings"))
    implementation(project(":features:show-info"))
    implementation(project(":support:android"))
    implementation(project(":support:coroutines"))
    implementation(project(":support:navigation"))
	implementation(project(":support:performance"))
	implementation(project(":support:remote-config"))
}
