plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.ksp)
}

android {
  namespace = "com.dideat.app"
  compileSdk = 37
  defaultConfig {
    applicationId = "com.dideat.app"
    minSdk = 26
    targetSdk = 37
    versionCode = 1
    versionName = "1.0"
    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }
  // The release key and its passwords live outside the repo, in ~/.gradle/gradle.properties.
  // Without them the release build is left unsigned instead of failing.
  val storeFile = providers.gradleProperty("DIDEAT_STORE_FILE").orNull
  signingConfigs {
    if (storeFile != null) {
      create("release") {
        this.storeFile = file(storeFile)
        storePassword = providers.gradleProperty("DIDEAT_STORE_PASSWORD").get()
        keyAlias = providers.gradleProperty("DIDEAT_KEY_ALIAS").get()
        keyPassword = providers.gradleProperty("DIDEAT_KEY_PASSWORD").get()
      }
    }
  }
  buildTypes {
    release {
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
      if (storeFile != null) signingConfig = signingConfigs.getByName("release")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }
  buildFeatures { compose = true }
}

kotlin { jvmToolchain(17) }

// Room writes each schema version here, so future migrations can be tested against it.
ksp { arg("room.schemaLocation", "$projectDir/schemas") }

dependencies {
  implementation(platform(libs.compose.bom))
  androidTestImplementation(platform(libs.compose.bom))
  implementation(libs.core.ktx)
  implementation(libs.activity.compose)
  implementation(libs.compose.ui)
  implementation(libs.compose.material3)
  implementation(libs.compose.icons)
  // 1.0.x ships a native lib whose RELRO end is not 16 KB aligned (Android 17 compat dialog).
  implementation(libs.graphics.path)
  implementation(libs.lifecycle.viewmodel.compose)
  implementation(libs.lifecycle.runtime.compose)
  implementation(libs.room.runtime)
  implementation(libs.room.ktx)
  ksp(libs.room.compiler)
  implementation(libs.datastore)
  implementation(libs.work.runtime)
  implementation(libs.documentfile)
  implementation(libs.camera.camera2)
  implementation(libs.camera.lifecycle)
  implementation(libs.camera.view)
  implementation(libs.camera.mlkit)
  implementation(libs.mlkit.barcode)
  implementation(libs.serialization.json)
  implementation(libs.glance)
  implementation(libs.glance.material3)
  testImplementation(libs.junit)
  testImplementation(libs.coroutines.test)
  androidTestImplementation(libs.compose.test)
  androidTestImplementation(libs.test.ext)
  androidTestImplementation(libs.test.runner)
  // Compose ui-test pulls Espresso 3.5, which calls InputManager.getInstance(), gone on API 37.
  androidTestImplementation(libs.espresso)
  debugImplementation(libs.compose.test.manifest)
}
