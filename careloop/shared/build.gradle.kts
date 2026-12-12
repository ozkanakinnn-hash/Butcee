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
    iosTest.dependencies {
      @OptIn(org.jetbrains.compose.ExperimentalComposeLibrary::class)
      implementation(compose.uiTest)
    }
    jvmTest.dependencies {
      @OptIn(org.jetbrains.compose.ExperimentalComposeLibrary::class)
      implementation(compose.uiTest)
      implementation(libs.kotlinx.coroutines.core)
      implementation(libs.kotlinx.coroutines.test)
      implementation(compose.desktop.currentOs)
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

// Mağaza görseli üreteci (SHOTS_OUT verildiğinde): firebase-java-sdk içindeki eski androidx.savedstate sınıfları
// Compose desktop ile çakıştığı için o çalıştırmada sınıf yolundan çıkarılır. Normal testleri etkilemez.
if (System.getenv("SHOTS_FBJAR") != null) {
  configurations.matching { it.name == "jvmTestRuntimeClasspath" }.configureEach {
    exclude(group = "dev.gitlive", module = "firebase-java-sdk")
  }
  // Aynı jar'ın androidx/savedstate|activity|fragment çıkarılmış kopyası (SHOTS_FBJAR)
  System.getenv("SHOTS_FBJAR")?.let { dependencies.add("jvmTestRuntimeOnly", files(it)) }
}
