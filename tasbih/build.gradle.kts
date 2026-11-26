plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.noor.tasbih"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.noor.tasbih"
        minSdk = 29
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    // نفس مفتاح الشاشة الوردية، عشان كل نسخة تتسطب فوق القديمة
    signingConfigs {
        create("pink") {
            storeFile = file("pink.keystore")
            storePassword = "pinkpink"
            keyAlias = "pink"
            keyPassword = "pinkpink"
        }
    }
    buildTypes {
        debug { signingConfig = signingConfigs.getByName("pink") }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("pink")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
