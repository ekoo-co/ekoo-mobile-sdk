plugins {
	id("com.android.library")
	id("org.jetbrains.kotlin.android")
	id("org.jetbrains.kotlin.plugin.compose")
}

group = "co.ekoo.flutter"
version = "0.5.0"

android {
	namespace = "co.ekoo.flutter"
	compileSdk = 35

	defaultConfig {
		minSdk = 26
	}

	buildFeatures {
		compose = true
	}

	compileOptions {
		sourceCompatibility = JavaVersion.VERSION_17
		targetCompatibility = JavaVersion.VERSION_17
	}

	kotlinOptions {
		jvmTarget = "17"
	}
}

// The native SDK: from Maven (`co.ekoo:sdk`, its version settable as `ekooSdkVersion` in gradle.properties), or
// the module `:ekoo-sdk` when the app's settings include it from a checkout of the SDK
val ekooSdkVersion = (findProperty("ekooSdkVersion") as String?) ?: "0.5.0"

dependencies {
	val local = rootProject.findProject(":ekoo-sdk")
	if (local != null) implementation(local) else implementation("co.ekoo:sdk:$ekooSdkVersion")

	implementation("androidx.compose.ui:ui:1.7.6")
	implementation("androidx.compose.foundation:foundation:1.7.6")
	implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
	implementation("androidx.lifecycle:lifecycle-viewmodel:2.8.7")
	implementation("androidx.savedstate:savedstate:1.2.1")
	implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
}
