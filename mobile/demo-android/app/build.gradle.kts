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
		versionName = "1.0"
	}

	buildFeatures {
		compose = true
	}

	buildTypes {
		// Shrunk and obfuscated, with no rule for the SDK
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

	implementation(platform("androidx.compose:compose-bom:2024.12.01"))
	implementation("androidx.compose.material3:material3")
	implementation("androidx.activity:activity-compose:1.10.1")
}
