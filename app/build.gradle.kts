import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.dremarc.juegoderitmo"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.dremarc.juegoderitmo"
        minSdk = 29 // Android 10
        targetSdk = 35
        versionCode = 5
        versionName = "0.5.0"
        resourceConfigurations += listOf("es", "en")
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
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

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.activity.compose)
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
