import java.io.File
import java.util.concurrent.TimeUnit

import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "com.dremarc.juegoderitmo"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.dremarc.juegoderitmo"
        minSdk = 29 // Android 10
        targetSdk = 35
        versionCode = 24
        versionName = "0.10.8.1"
        resourceConfigurations += listOf("es", "en")
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    val rutaDeLlave = System.getenv("JUEGO_KEYSTORE_PATH")
    signingConfigs {
        if (rutaDeLlave != null) {
            create("juego") {
                storeFile = file(rutaDeLlave)
                storeType = "PKCS12"
                storePassword = System.getenv("JUEGO_KEYSTORE_PASSWORD")
                keyAlias = "juego"
                keyPassword = System.getenv("JUEGO_KEYSTORE_PASSWORD")
            }
        }
    }
    buildTypes {
        debug {
            if (rutaDeLlave != null) signingConfig = signingConfigs.getByName("juego")
        }
    }

    sourceSets["main"].jniLibs.srcDir(layout.buildDirectory.dir("gdx-nativos"))
    sourceSets["main"].jniLibs.srcDir(layout.buildDirectory.dir("rust-jniLibs"))
}

val gdxVersion = "1.12.1"
val nativos by configurations.creating

val abisNativos = listOf("arm64-v8a", "armeabi-v7a")

val copiarNativos = tasks.register<Sync>("copiarNativos") {
    into(layout.buildDirectory.dir("gdx-nativos"))
    abisNativos.forEach { abi ->
        from({ nativos.files.filter { it.name.endsWith("natives-$abi.jar") }.map { zipTree(it) } }) {
            include("*.so")
            into(abi)
        }
    }
}

tasks.named("preBuild") { dependsOn(copiarNativos) }

tasks.matching { it.name.startsWith("merge") && it.name.endsWith("JniLibFolders") }.configureEach {
    dependsOn(copiarNativos)
}

val dirRust = rootProject.layout.projectDirectory.dir("rust/memoria")
val salidaRust = layout.buildDirectory.dir("rust-jniLibs")

val compilarRust = tasks.register("compilarRust") {
    val sinRust = System.getenv("JUEGO_SIN_RUST") == "1"
    val exigirRust = System.getenv("JUEGO_EXIGIR_RUST") == "1"
    val destino = salidaRust.get().asFile
    val fuente = dirRust.asFile
    inputs.dir(fuente.resolve("src"))
    inputs.file(fuente.resolve("Cargo.toml"))
    inputs.file(fuente.resolve("Cargo.lock"))
    inputs.property("sinRust", sinRust)
    inputs.property("exigirRust", exigirRust)
    outputs.dir(destino)
    outputs.upToDateWhen { false }
    doLast {
        fun comando(vararg args: String): Boolean = try {
            val p = ProcessBuilder(*args).redirectErrorStream(true).start()
            p.inputStream.readBytes()
            p.waitFor() == 0
        } catch (e: Exception) {
            false
        }
        fun omitir(motivo: String) {
            if (exigirRust) throw GradleException("Rust es obligatorio en este build (JUEGO_EXIGIR_RUST=1) y falta algo: $motivo")
            logger.warn("Rust omitido: $motivo. El juego usara el codigo Kotlin.")
        }
        destino.deleteRecursively()
        if (sinRust) {
            logger.warn("Rust omitido: JUEGO_SIN_RUST=1. El juego usara el codigo Kotlin.")
            return@doLast
        }
        if (!fuente.resolve("Cargo.toml").isFile) {
            omitir("no existe rust/memoria")
            return@doLast
        }
        if (!comando("cargo", "--version")) {
            omitir("no hay cargo")
            return@doLast
        }
        if (!comando("cargo", "ndk", "--version")) {
            omitir("no hay cargo-ndk (cargo install cargo-ndk --locked)")
            return@doLast
        }
        val hayNdk = listOf("ANDROID_NDK_HOME", "ANDROID_NDK_ROOT", "ANDROID_NDK").any { nombre ->
            System.getenv(nombre)?.let { File(it).isDirectory } == true
        } || listOf("ANDROID_HOME", "ANDROID_SDK_ROOT").any { nombre ->
            System.getenv(nombre)?.let { File(it, "ndk").list()?.isNotEmpty() } == true
        }
        if (!hayNdk) {
            omitir("no hay Android NDK")
            return@doLast
        }
        val registro = File.createTempFile("cargo-ndk", ".log")
        val proceso = ProcessBuilder(
            "cargo", "ndk", "-t", "arm64-v8a", "-t", "armeabi-v7a", "--platform", "29",
            "-o", destino.absolutePath, "build", "--release", "--locked",
        ).directory(fuente).redirectErrorStream(true).redirectOutput(registro).start()
        if (!proceso.waitFor(15, TimeUnit.MINUTES)) {
            proceso.destroyForcibly()
            throw GradleException("cargo ndk build tardo mas de 15 minutos en rust/memoria")
        }
        val salida = registro.readText()
        registro.delete()
        if (proceso.exitValue() != 0) {
            throw GradleException("Fallo cargo ndk build en rust/memoria (si falta un objetivo: rustup target add aarch64-linux-android armv7-linux-androideabi; para saltar Rust: JUEGO_SIN_RUST=1):\n$salida")
        }
        logger.lifecycle("Rust compilado en $destino")
    }
}

tasks.named("preBuild") { dependsOn(compilarRust) }

tasks.matching { it.name.startsWith("merge") && it.name.endsWith("JniLibFolders") }.configureEach {
    dependsOn(compilarRust)
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation("androidx.core:core:1.13.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("com.badlogicgames.gdx:gdx:$gdxVersion")
    implementation("com.badlogicgames.gdx:gdx-backend-android:$gdxVersion")
    implementation("com.badlogicgames.gdx:gdx-freetype:$gdxVersion")
    nativos("com.badlogicgames.gdx:gdx-platform:$gdxVersion:natives-arm64-v8a")
    nativos("com.badlogicgames.gdx:gdx-platform:$gdxVersion:natives-armeabi-v7a")
    nativos("com.badlogicgames.gdx:gdx-freetype-platform:$gdxVersion:natives-arm64-v8a")
    nativos("com.badlogicgames.gdx:gdx-freetype-platform:$gdxVersion:natives-armeabi-v7a")
    testImplementation(libs.junit)
    testImplementation("org.json:json:20240303")
}
