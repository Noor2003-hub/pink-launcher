plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.noor.pinklauncher"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.noor.pinklauncher"
        minSdk = 29
        targetSdk = 35
        // رقم النسخة = رقم البناء على GitHub (نفس رقم الـ Release)
        val run = (project.findProperty("run") as String?)?.toIntOrNull() ?: 12
        versionCode = run
        versionName = run.toString()
    }

    // مفتاح توقيع ثابت، عشان كل نسخة جديدة تتسطب فوق القديمة
    signingConfigs {
        create("pink") {
            storeFile = file("pink.keystore")
            storePassword = "pinkpink"
            keyAlias = "pink"
            keyPassword = "pinkpink"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("pink")
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("pink")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
}
