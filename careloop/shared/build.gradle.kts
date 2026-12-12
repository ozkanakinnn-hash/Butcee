// CareLoop ortak modülü: iPhone (iOS) uygulaması bu Kotlin kodunu kullanır.
// Android hedefi yalnız testlerin bu ortamda (Linux) JVM'de çalışabilmesi için var; Android uygulaması :app modülüdür.
plugins {
  alias(libs.plugins.kotlin.multiplatform)
  alias(libs.plugins.android.kotlin.multiplatform.library)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.compose.multiplatform)
  alias(libs.plugins.kotlin.compose)
}

kotlin {
  android {
    namespace = "com.careloop.shared"
    compileSdk = 36
    minSdk = 26
    withHostTest {}
  }

  // JVM hedefi yalnız testler için: veri katmanı Firestore emülatörüne karşı bu ortamda denenir.
  jvm()

  listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
    target.binaries.framework {
      baseName = "Shared"
      isStatic = true
    }
  }

  sourceSets {
    commonMain.dependencies {
      implementation(libs.kotlinx.coroutines.core)
      api(libs.kotlinx.datetime)
      implementation(libs.kotlinx.serialization.json)
      api(libs.gitlive.firebase.firestore)
      api(libs.gitlive.firebase.functions)
      api(libs.gitlive.firebase.auth)
      api(compose.runtime)
      api(compose.foundation)
      api(compose.material3)
      api(compose.materialIconsExtended)
      api(compose.components.resources)
      api(libs.jb.lifecycle.viewmodel.compose)
      api(libs.jb.lifecycle.runtime.compose)
    }
    commonTest.dependencies {
      implementation(kotlin("test"))
    }
    jvmTest.dependencies {
      implementation(libs.kotlinx.coroutines.core)
      implementation(libs.kotlinx.coroutines.test)
    }
  }
}

compose.resources {
  publicResClass = true
  packageOfResClass = "careloop.shared.generated.resources"
  generateResClass = always
}

// Emülatör testleri yalnız FIRESTORE_EMULATOR_HOST tanımlıyken (firebase emulators:exec içinde) çalışır.
tasks.withType<Test>().configureEach {
  System.getenv("FIRESTORE_EMULATOR_HOST")?.let { environment("FIRESTORE_EMULATOR_HOST", it) }
  System.getenv("FIREBASE_AUTH_EMULATOR_HOST")?.let { environment("FIREBASE_AUTH_EMULATOR_HOST", it) }
}
