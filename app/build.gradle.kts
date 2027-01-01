import java.net.URI
import java.security.MessageDigest

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Motor de voz sherpa-onnx 1.13.8. Cada arquivo só entra se a impressão digital for a conhecida. O espeak-ng embutido usa a licença GPL-3.0.
val voz: File = layout.buildDirectory.dir("voz").get().asFile
val baixarVoz by tasks.registering {
    outputs.dir(voz)
    doLast {
        fun soma(a: File) = MessageDigest.getInstance("SHA-256").digest(a.readBytes()).joinToString("") { "%02x".format(it) }
        fun pegar(caminho: String, sha: String): File {
            val a = File(voz, "baixados/" + caminho.substringAfterLast('/'))
            if (!a.exists() || soma(a) != sha) {
                a.parentFile.mkdirs()
                URI("https://github.com/k2-fsa/sherpa-onnx/releases/download/$caminho").toURL().openStream().use { e -> a.outputStream().use { e.copyTo(it) } }
                if (soma(a) != sha) { a.delete(); throw GradleException("Arquivo de voz diferente do esperado: $caminho") }
            }
            return a
        }
        val aar = pegar("v1.13.8/sherpa-onnx-1.13.8.aar", "633c24321e06b1fe79feafa03ea16cbc0f8a286641e2da3559bac91bdb13bd96")
        pegar("v1.13.8/sherpa-onnx-jvm-1.13.8.jar", "77b7b047fade4eadada96b568eb92615049aaf1dc317c7244e46c1ea38b9a63b")
        val dados = pegar("tts-models/espeak-ng-data.tar.bz2", "4135ccf82e1f40613491c0874d4945ae9e9c7840933d8e25a6f9e003d9ebf533")
        copy {
            from(zipTree(aar)); into(File(voz, "jniLibs")); includeEmptyDirs = false
            for (chip in listOf("arm64-v8a", "x86_64")) include("jni/$chip/libonnxruntime.so", "jni/$chip/libsherpa-onnx-jni.so")
            eachFile { path = path.removePrefix("jni/") }
        }
        copy {
            from(tarTree(resources.bzip2(dados))); into(File(voz, "assets/voz")); includeEmptyDirs = false
            for (n in listOf("phondata", "phonindex", "phontab", "intonations", "pt_dict", "lang/roa/pt", "lang/roa/pt-BR")) include("espeak-ng-data/$n")
        }
    }
}
tasks.named("preBuild") { dependsOn(baixarVoz) }

android {
    sourceSets.getByName("main") { assets.srcDir(File(voz, "assets")); jniLibs.srcDir(File(voz, "jniLibs")) }
    namespace = "ai.kouran.pessoal"
    compileSdk = 36
    defaultConfig {
        applicationId = "ai.kouran.pessoal"
        minSdk = 33
        targetSdk = 36
        // A prova de atualização compila uma segunda versão, só com número maior.
        versionCode = 21 + (findProperty("maisUma")?.toString()?.toInt() ?: 0)
        versionName = if (versionCode == 21) "0.20.0" else "0.20.0-prova"
    }
    buildTypes {
        create("prova") {
            // Só para o Android emulado: aceita um servidor de mentira na própria máquina. Nunca é assinado com a chave do dono nem publicado.
            initWith(getByName("release")); applicationIdSuffix = ".prova"; signingConfig = signingConfigs.getByName("debug"); matchingFallbacks += "release"
            buildConfigField("String", "SERVIDOR_DE_PROVA", "\"http://127.0.0.1:8099/v1\""); manifestPlaceholders["semCifra"] = "true"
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
    implementation(files(File(voz, "baixados/sherpa-onnx-jvm-1.13.8.jar")) { builtBy(baixarVoz) })
    implementation("com.google.ai.edge.litertlm:litertlm-android:0.21.0")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
    testImplementation("org.json:json:20240303")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
    testImplementation("junit:junit:4.13.2")
}
