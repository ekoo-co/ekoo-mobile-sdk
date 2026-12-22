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
		// First, an SDK published on this computer (see the README)
		mavenLocal()
		google()
		mavenCentral()
	}
}

rootProject.name = "ekoo-demo-android"
include(":app")
