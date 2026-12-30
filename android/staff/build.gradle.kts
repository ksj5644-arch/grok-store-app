plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "kr.cheong.ops.staff"
    compileSdk = 35
    defaultConfig {
        applicationId = "kr.cheong.ops.staff"
        minSdk = 26
        targetSdk = 35
        versionCode = 9
        versionName = "2.0-staff"
    }
    flavorDimensions += "env"
    productFlavors {
        create("dev") {
            dimension = "env"
            applicationIdSuffix = ".dev"
            buildConfigField("boolean", "PROD", "false")
        }
        create("prod") {
            dimension = "env"
            buildConfigField("boolean", "PROD", "true")
        }
    }
    buildTypes {
        debug {
            buildConfigField("boolean", "TEST_CAPTURE", "true")
        }
        release {
            isMinifyEnabled = false
            buildConfigField("boolean", "TEST_CAPTURE", "false")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { buildConfig = true }
}

dependencies {
    implementation(project(":core"))
    implementation("androidx.appcompat:appcompat:1.7.0")
}
