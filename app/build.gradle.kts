plugins {
  alias(libs.plugins.android.application)
}

kotlin {
  jvmToolchain(21)
}

android {
  namespace = "ws.xsoh.etar"
  testNamespace = "com.android.calendar.tests"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "ws.xsoh.etar"
    minSdk = 24
    targetSdk = 36
    versionCode = 58
    versionName = "1.0.58"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  // Do not remove or modify these signingConfigs. They are necessary for building, installing,
  // and updating Android apps in AI Studio.
  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    val useLunarSuffix = findProperty("etarLunarSuffix")?.toString()?.toBoolean() == true
    val lunarSuffix = if (useLunarSuffix) ".lunar" else ""

    release {
      isCrunchPngs = false
      isMinifyEnabled = false
      if (lunarSuffix.isNotEmpty()) {
        applicationIdSuffix = lunarSuffix
      }
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      resValue(
        "string",
        "search_authority",
        defaultConfig.applicationId + lunarSuffix + ".CalendarRecentSuggestionsProvider"
      )
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
      isMinifyEnabled = false
      applicationIdSuffix = "$lunarSuffix.debug"
      resValue(
        "string",
        "search_authority",
        defaultConfig.applicationId + lunarSuffix + ".debug.CalendarRecentSuggestionsProvider"
      )
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("debugConfig")
    }
  }

  buildFeatures {
    buildConfig = true
    viewBinding = true
    resValues = true
  }

  lint {
    lintConfig = file("lint.xml")
    abortOnError = false
  }

  compileOptions {
    isCoreLibraryDesugaringEnabled = true
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
  }

  useLibrary("android.test.base")
  useLibrary("android.test.mock")

  androidResources {
    generateLocaleConfig = true
  }

  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

dependencies {
  // Core
  implementation(libs.androidx.core)
  implementation(libs.androidx.preference)
  implementation(libs.androidx.appcompat)
  implementation(libs.androidx.constraintlayout)
  implementation(libs.google.android.material)
  implementation(libs.androidx.work.runtime)
  implementation(libs.androidx.concurrent.futures)
  coreLibraryDesugaring(libs.android.tools.desugar)

  // Coroutines
  implementation(libs.kotlinx.coroutines.android)

  // Recurrence
  implementation(libs.dmfs.lib.recur)

  // Lifecycle
  implementation(libs.androidx.lifecycle.livedata)

  // Tests
  testImplementation(libs.junit)
  testImplementation(libs.androidx.test.runner)
  testImplementation(libs.robolectric)
  androidTestImplementation(libs.androidx.test.runner)
}
