pluginManagement {
  repositories {
    google()
    maven("https://maven-central.storage-download.googleapis.com/maven2") // Maven Central 429 verirse yedek (resmî Google aynası)
    mavenCentral()
    gradlePluginPortal()
  }
}

dependencyResolutionManagement {
  repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
  repositories {
    google()
    maven("https://maven-central.storage-download.googleapis.com/maven2") // Maven Central 429 verirse yedek (resmî Google aynası)
    mavenCentral()
  }
}

rootProject.name = "Tesrif"

include(":app")
include(":shared")
