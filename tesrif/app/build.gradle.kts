plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
}

fun prop(name: String) = providers.gradleProperty(name).orNull.orEmpty().trim()
val keystorePath: String? = System.getenv("KEYSTORE_PATH")

android {
  namespace = "akin.tesrif"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "akin.ai6" // yayından sonra değişmez
    minSdk = 24
    targetSdk = 36
    versionCode = prop("APP_VERSION_CODE").toInt()
    versionName = prop("APP_VERSION_NAME")
  }
  signingConfigs {
    if (keystorePath != null) create("release") {
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = System.getenv("KEY_ALIAS") ?: "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
  }
  buildTypes {
    release {
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      if (keystorePath != null) signingConfig = signingConfigs.getByName("release")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures { compose = true; buildConfig = true }
  testOptions { unitTests { isIncludeAndroidResources = true
    // Maven Central sık sık 429 veriyor; Robolectric Android imajını Google'ın resmî aynasından alır
    all { it.systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2"); it.systemProperty("robolectric.dependency.repo.id", "google-maven-central"); it.maxHeapSize = "3g" }
  } }
  lint { disable += "GradleDependency"; disable += "AndroidGradlePluginVersion" }
}

dependencies {
  implementation(project(":shared"))
  implementation(platform(libs.androidx.compose.bom))
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.core.ktx)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.ktor.client.core)
  testImplementation(libs.junit)
  testImplementation(libs.robolectric)
  testImplementation(libs.androidx.test.core)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.kotlinx.serialization.json)
  testImplementation(libs.kotlinx.datetime)
  testImplementation(libs.ktor.client.mock)
  testImplementation(libs.ktor.client.okhttp)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
}
