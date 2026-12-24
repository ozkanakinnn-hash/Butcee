plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
}

fun prop(name: String) = providers.gradleProperty(name).orNull.orEmpty().trim()
val keystorePath: String? = System.getenv("KEYSTORE_PATH")

android {
  namespace = "akin.buka"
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
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
      if (keystorePath != null) signingConfig = signingConfigs.getByName("release")
    }
  }
  // Telefonda denemek için: yayın hızında, deneme anahtarıyla imzalı
  buildTypes { create("deneme") { initWith(getByName("release")); isMinifyEnabled = false; isShrinkResources = false; signingConfig = signingConfigs.getByName("debug"); matchingFallbacks += "release" } }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures { compose = true; buildConfig = true }
  testOptions { unitTests { isIncludeAndroidResources = true; all { it.maxParallelForks = (Runtime.getRuntime().availableProcessors() - 1).coerceIn(1, 4) } } }
  lint { disable += listOf("GradleDependency", "AndroidGradlePluginVersion", "LockedOrientationActivity", "DiscouragedApi") }
}

dependencies {
  implementation(project(":shared"))
  implementation(platform(libs.androidx.compose.bom))
  implementation(libs.androidx.activity.compose)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.serialization.json)
  testImplementation(libs.robolectric)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
}
