plugins {
	id("com.android.application")
	id("org.jetbrains.kotlin.android")
	id("org.jetbrains.kotlin.plugin.compose")
}

android {
	namespace = "co.ekoo.demo"
	compileSdk = 35

	defaultConfig {
		applicationId = "co.ekoo.demo"
		minSdk = 26
		targetSdk = 35
		versionCode = 1
		versionName = "0.1.0"
	}

	buildFeatures {
		compose = true
	}

	// The demo reads a local server: plain http allowed in both
	sourceSets.getByName("release").setRoot("src/debug")

	buildTypes {
		// Shrunk and obfuscated, as a client ships it: what the SDK needs kept must hold by itself
		release {
			isMinifyEnabled = true
			isShrinkResources = true
			proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
			signingConfig = signingConfigs.getByName("debug")
		}
	}

	compileOptions {
		sourceCompatibility = JavaVersion.VERSION_17
		targetCompatibility = JavaVersion.VERSION_17
	}

	kotlinOptions {
		jvmTarget = "17"
	}
}

dependencies {
	implementation("co.ekoo:sdk:${providers.gradleProperty("EKOO_SDK_VERSION").get()}")
	implementation("androidx.core:core-ktx:1.15.0")
	implementation("androidx.activity:activity-compose:1.10.1")
	implementation("androidx.compose.ui:ui:1.7.6")
	implementation("androidx.compose.foundation:foundation:1.7.6")
	implementation("androidx.compose.material3:material3:1.3.1")
	implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
	implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
}
