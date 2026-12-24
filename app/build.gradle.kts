plugins {
    id("com.android.application")
}

android {
    namespace = "io.github.laythsaddam.hurr"
    compileSdk = 37
    defaultConfig {
        applicationId = "io.github.laythsaddam.hurr"
        minSdk = 26
        targetSdk = 36
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionName = "1.0.$versionCode"
        ndk { abiFilters += "arm64-v8a" }
    }
    // النسخة تنوقع بعدين بـ apksigner (خطوة Sign بملف البناء)
    lint { checkReleaseBuilds = false }
    packaging { jniLibs { useLegacyPackaging = true } }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin { jvmToolchain(17) }

dependencies {
    implementation("org.mozilla.geckoview:geckoview-arm64-v8a:160.0.20261116130455")
    implementation("io.github.junkfood02.youtubedl-android:library:0.18.1")
    implementation("io.github.junkfood02.youtubedl-android:ffmpeg:0.18.1")
}
