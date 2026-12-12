import java.util.Properties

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
        versionCode = 31
        versionName = "0.12.2"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Chave de release: fica FORA do git, em .signing/release.properties (no PC do Peter,
    // com cópia de segurança). Sem esse arquivo o release sai sem assinatura.
    // Formato: storeFile, storePassword, keyAlias, keyPassword, lineageFile
    // (caminhos relativos à raiz do projeto).
    val releaseProps = rootProject.file(".signing/release.properties")
    val rel = Properties().apply { if (releaseProps.exists()) releaseProps.inputStream().use { load(it) } }
    signingConfigs {
        if (releaseProps.exists()) create("linha") {
            storeFile = rootProject.file(rel.getProperty("storeFile"))
            storePassword = rel.getProperty("storePassword")
            keyAlias = rel.getProperty("keyAlias")
            keyPassword = rel.getProperty("keyPassword")
            // minSdk 29: só o esquema v3, que leva a prova de troca de chave (lineage).
            enableV1Signing = false
            enableV2Signing = false
            enableV3Signing = true
        }
    }

    buildTypes {
        release {
            // R8 encolhe o APK de dezenas de MB para poucos MB.
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.findByName("linha")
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

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

// Troca de chave (dez/2026): a 0.10.3 passou da chave antiga "Android Debug" para a chave
// nova "Linha". O Gradle não sabe assinar com a prova de troca (lineage), então depois do
// assembleRelease o apksigner reassina o APK com a chave nova + lineage. Assim o Android
// aceita a versão nova por cima das antigas, sem desinstalar.
val signingProps = rootProject.file(".signing/release.properties")
if (signingProps.exists()) {
    val p = Properties().apply { signingProps.inputStream().use { load(it) } }
    val lineage = p.getProperty("lineageFile")?.let { rootProject.file(it) }
    if (lineage != null) {
        val apkDir = layout.buildDirectory.dir("outputs/apk/release")
        val rotate = tasks.register("rotateReleaseSignature") {
            doLast {
                val apk = apkDir.get().file("app-release.apk").asFile
                check(apk.exists()) { "APK de release não encontrado: $apk" }
                val tools = android.sdkDirectory.resolve("build-tools/${android.buildToolsVersion}")
                val win = System.getProperty("os.name").lowercase().contains("win")
                val apksigner = tools.resolve(if (win) "apksigner.bat" else "apksigner")
                val tmp = File(apk.parentFile, "app-release-rotated.apk")
                val proc = ProcessBuilder(
                    apksigner.absolutePath, "sign",
                    "--ks", rootProject.file(p.getProperty("storeFile")).absolutePath,
                    "--ks-pass", "env:LINHA_KS_PASS",
                    "--ks-key-alias", p.getProperty("keyAlias"),
                    "--key-pass", "env:LINHA_KEY_PASS",
                    "--lineage", lineage.absolutePath,
                    "--rotation-min-sdk-version", "28",
                    "--v1-signing-enabled", "false",
                    "--v2-signing-enabled", "false",
                    "--v3-signing-enabled", "true",
                    "--out", tmp.absolutePath, apk.absolutePath
                ).inheritIO().apply {
                    environment()["LINHA_KS_PASS"] = p.getProperty("storePassword")
                    environment()["LINHA_KEY_PASS"] = p.getProperty("keyPassword")
                }.start()
                check(proc.waitFor() == 0) { "apksigner falhou ao assinar com a lineage" }
                apk.delete()
                check(tmp.renameTo(apk)) { "não consegui substituir $apk" }
                File(apk.parentFile, "app-release-rotated.apk.idsig").delete()
            }
        }
        tasks.matching { it.name == "assembleRelease" }.configureEach { finalizedBy(rotate) }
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
