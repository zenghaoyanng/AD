import java.util.Properties
import java.io.FileInputStream
plugins {
    alias(libs.plugins.android.application)
}

fun loadDotEnv(file: File): Map<String, String> {
    if (!file.exists()) return emptyMap()
    return file.readLines()
        .asSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("#") }
        .mapNotNull { line ->
            val idx = line.indexOf('=')
            if (idx <= 0) return@mapNotNull null
            val key = line.substring(0, idx).trim()
            var value = line.substring(idx + 1).trim()
            if ((value.startsWith("\"") && value.endsWith("\"")) || (value.startsWith("'") && value.endsWith("'"))) {
                value = value.substring(1, value.length - 1)
            }
            key to value
        }
        .toMap()
}

fun javaStringLiteral(value: String): String {
    val escaped = value.replace("\\", "\\\\").replace("\"", "\\\"")
    return "\"$escaped\""
}

val dotEnv = loadDotEnv(rootProject.file(".env"))

fun envValue(key: String): String = dotEnv[key] ?: System.getenv(key) ?: ""

android {
    namespace = "com.example.idacard"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.example.idacard"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        
        buildConfigField("String", "TENCENT_SECRET_ID", javaStringLiteral(envValue("TENCENT_SECRET_ID")))
        buildConfigField("String", "TENCENT_SECRET_KEY", javaStringLiteral(envValue("TENCENT_SECRET_KEY")))
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    // 网络请求（OkHttp）
    implementation("com.squareup.okhttp3:okhttp:3.12.13")

    // JSON 解析（Gson）
    implementation("com.google.code.gson:gson:2.10.1")
    implementation(libs.appcompat)
    implementation(libs.material)
    implementation(libs.activity)
    implementation(libs.constraintlayout)
    testImplementation(libs.junit)
    androidTestImplementation(libs.ext.junit)
    androidTestImplementation(libs.espresso.core)
}