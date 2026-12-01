plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "dev.javaijafoi.linha"
    compileSdk = 35

    defaultConfig {
        applicationId = "dev.javaijafoi.linha"
        minSdk = 29
        targetSdk = 35
        versionCode = 5
        versionName = "0.4.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Todas as versões saem com a mesma chave (.signing/debug.keystore, fora do git),
    // para cada APK novo instalar por cima do anterior.
    val linhaKey = rootProject.file(".signing/debug.keystore")
    signingConfigs {
        if (linhaKey.exists()) create("linha") {
            storeFile = linhaKey
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        release {
            // R8 encolhe o APK de dezenas de MB para poucos MB.
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.findByName("linha") ?: signingConfigs.getByName("debug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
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
        buildConfig = true
    }

    // "completo": tudo, inclusive o toque duplo que apaga a tela (acessibilidade).
    // "leve": sem serviço de acessibilidade e sem QUERY_ALL_PACKAGES, para o
    // HyperOS/Play Protect não bloquear a instalação.
    flavorDimensions += "perms"
    productFlavors {
        create("completo") {
            dimension = "perms"
            buildConfigField("boolean", "HAS_LOCK", "true")
        }
        create("leve") {
            dimension = "perms"
            buildConfigField("boolean", "HAS_LOCK", "false")
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    testImplementation("junit:junit:4.13.2")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
