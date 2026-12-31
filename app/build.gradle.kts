plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "ai.kouran.pessoal"
    compileSdk = 36
    defaultConfig {
        applicationId = "ai.kouran.pessoal"
        minSdk = 33
        targetSdk = 36
        // A prova de atualização compila uma segunda versão, só com número maior.
        versionCode = 14 + (findProperty("maisUma")?.toString()?.toInt() ?: 0)
        versionName = if (versionCode == 14) "0.13.0" else "0.13.0-prova"
    }
    buildTypes {
        create("prova") {
            // Só para o Android emulado: aceita um servidor de mentira na própria máquina. Nunca é assinado com a chave do dono nem publicado.
            initWith(getByName("release")); applicationIdSuffix = ".prova"; signingConfig = signingConfigs.getByName("debug"); matchingFallbacks += "release"
            buildConfigField("String", "SERVIDOR_DE_PROVA", "\"http://10.0.2.2:8099/v1\""); manifestPlaceholders["semCifra"] = "true"
        }
    }
    defaultConfig { buildConfigField("String", "SERVIDOR_DE_PROVA", "\"\""); manifestPlaceholders["semCifra"] = "false" }
    buildTypes { release { isMinifyEnabled = true; isShrinkResources = true; proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "regras.pro") } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    buildFeatures { compose = true; buildConfig = true }
    lint { abortOnError = true; disable += setOf("GradleDependency", "AndroidGradlePluginVersion", "NewerVersionAvailable", "OldTargetApi") }
}

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17); allWarningsAsErrors.set(true) } }

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.10.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.google.ai.edge.litertlm:litertlm-android:0.21.0")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
    testImplementation("org.json:json:20240303")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
    testImplementation("junit:junit:4.13.2")
}
