plugins {
  alias(libs.plugins.android.test)
}

android {
  namespace = "com.example.benchmark"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    minSdk = 24
    targetSdk = 36
    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }

  buildTypes {
    // Non-debuggable target app is paired with this benchmark test buildType.
    create("benchmark") {
      isDebuggable = true
      signingConfig = getByName("debug").signingConfig
      matchingFallbacks += listOf("release")
    }
  }

  targetProjectPath = ":app"
  experimentalProperties["android.experimental.self-instrumenting"] = true
}

androidComponents {
  beforeVariants(selector().all()) { variantBuilder ->
    variantBuilder.enable = variantBuilder.buildType == "benchmark"
  }
}

dependencies {
  implementation(libs.androidx.benchmark.macro.junit4)
  implementation(libs.androidx.uiautomator)
  implementation(libs.androidx.junit)
  implementation(libs.androidx.espresso.core)
}
