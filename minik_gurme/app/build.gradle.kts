plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.services)
}

import java.util.Properties

// Yayın imzası bilgileri: proje kökündeki keystore.properties (depoya GİRMEZ) veya ortam değişkenleri
val ksProps = Properties().apply {
  val f = rootProject.file("keystore.properties")
  if (f.exists()) f.inputStream().use { load(it) }
}
fun ksValue(key: String, env: String): String? = ksProps.getProperty(key) ?: System.getenv(env)
val releaseStore: String? = ksValue("storeFile", "KEYSTORE_PATH")

android {
  namespace = "akinai.minikgurme"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "akinai.minikgurme"
    minSdk = 24
    targetSdk = 36
    versionCode = 21
    versionName = "2.2.4"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

    // AdMob (topluluk ödüllü reklamı): varsayılan Google TEST kimlikleri. Gerçek kimlikler yalnızca
    // üretim paketinde: -PprodAds=true + ADMOB_APP_ID / ADMOB_REWARDED_ID (gradle özelliği veya ortam değişkeni).
    val prodAds = (project.findProperty("prodAds") as String?) == "true"
    fun adId(name: String): String? = (project.findProperty(name) as String?) ?: System.getenv(name)
    val appId = if (prodAds) adId("ADMOB_APP_ID") ?: error("prodAds=true için ADMOB_APP_ID gerekli") else "ca-app-pub-3940256099942544~3347511713"
    val rewardedId = if (prodAds) adId("ADMOB_REWARDED_ID") ?: error("prodAds=true için ADMOB_REWARDED_ID gerekli") else "ca-app-pub-3940256099942544/5224354917"
    manifestPlaceholders["admobAppId"] = appId
    buildConfigField("String", "ADMOB_REWARDED_ID", "\"$rewardedId\"")
  }

  // Release imzası: proje kökündeki keystore.properties (depoya GİRMEZ) veya ortam değişkenleri.
  // İkisi de yoksa release derlemesi imzasız kalır (Play'e yüklenemez) — yanlışlıkla debug anahtarıyla yayın yapılmaz.
  signingConfigs {
    if (releaseStore != null) {
      create("release") {
        storeFile = rootProject.file(releaseStore)
        storePassword = ksValue("storePassword", "STORE_PASSWORD")
        keyAlias = ksValue("keyAlias", "KEY_ALIAS") ?: "upload"
        keyPassword = ksValue("keyPassword", "KEY_PASSWORD")
      }
    }
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isCrunchPngs = true
      // R8 küçültme + kullanılmayan kaynakları silme → küçük APK
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      if (releaseStore != null) signingConfig = signingConfigs.getByName("release")
    }
    debug {
      signingConfig = signingConfigs.getByName("debugConfig")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  // implementation(libs.androidx.camera.camera2)
  // implementation(libs.androidx.camera.core)
  // implementation(libs.androidx.camera.lifecycle)
  // implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  // implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  // implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.room.ktx)
  implementation(project(":shared"))
  implementation(libs.android.billing.ktx)
  implementation(libs.play.services.ads)
  implementation(libs.ump)
  // Topluluk (forum): Firebase anonim giriş + Firestore
  implementation(platform(libs.firebase.bom))
  implementation(libs.firebase.auth)
  implementation(libs.firebase.firestore)
  implementation(libs.kotlinx.coroutines.play.services)
  implementation(libs.androidx.room.runtime)
  // implementation(libs.coil.compose)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  // implementation(libs.play.services.location)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
}
