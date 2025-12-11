plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "com.example.sdk"
    compileSdk {
        version = release(36)
    }

    defaultConfig {
        minSdk = 24

        targetSdk = 34 // 添加

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        consumerProguardFiles("consumer-rules.pro")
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
    kotlinOptions {
        jvmTarget = "11"
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)


    implementation (androidx.core:core-ktx:1.12.0)
    implementation (androidx.appcompat:appcompat:1.6.1)

    testImplementation (junit:junit:4.13.2)
    androidTestImplementation (androidx.test.ext:junit:1.1.5)
    androidTestImplementation (androidx.test.espresso:espresso-core:3.5.1)
}