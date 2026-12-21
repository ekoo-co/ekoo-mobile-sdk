import com.vanniktech.maven.publish.AndroidSingleVariantLibrary

plugins {
	id("com.android.library")
	id("org.jetbrains.kotlin.android")
	id("org.jetbrains.kotlin.plugin.compose")
	id("com.vanniktech.maven.publish")
}

group = providers.gradleProperty("GROUP").get()
version = providers.gradleProperty("VERSION_NAME").get()

android {
	namespace = "co.ekoo.sdk"
	compileSdk = 35

	defaultConfig {
		minSdk = 26
		testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
		consumerProguardFiles("consumer-rules.pro")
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

// Every declaration says whether the apps see it: only the SDK's facade is public, so changing its inner workings
// never breaks an app's build
kotlin {
	explicitApi()
}

dependencies {
	implementation("androidx.core:core-ktx:1.15.0")
	implementation("io.coil-kt:coil-compose:2.7.0")
	// `Modifier` and `@Composable` are in the widgets' signatures
	api("androidx.compose.ui:ui:1.7.6")
	implementation("androidx.compose.foundation:foundation:1.7.6")
	implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
	implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.7")
	implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
	implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
	implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

	testImplementation("junit:junit:4.13.2")
	// The real org.json: the android.jar one is a stub that throws in local unit tests
	testImplementation("org.json:json:20240303")
	testImplementation(kotlin("test"))
	testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
}

// Maven Central, see docs/mobile-sdk/distribution.md. The coordinates and the POM come from gradle.properties
mavenPublishing {
	configure(AndroidSingleVariantLibrary(variant = "release", sourcesJar = true, publishJavadocJar = true))
	// Uploaded, checked by Central, then published by hand there: a version published can never be taken back
	publishToMavenCentral(automaticRelease = false)
	// Central wants signatures; a publication on this machine (mavenLocal) goes without the key
	if (providers.gradleProperty("signingInMemoryKey").isPresent) signAllPublications()
}
