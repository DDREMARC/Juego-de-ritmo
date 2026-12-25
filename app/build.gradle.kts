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
        versionCode = 2
        versionName = "0.2.0"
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

    sourceSets["main"].jniLibs.srcDir(layout.buildDirectory.dir("gdx-nativos"))
}

val gdxVersion = "1.12.1"
val nativos by configurations.creating

val copiarNativos = tasks.register("copiarNativos") {
    val salida = layout.buildDirectory.dir("gdx-nativos")
    inputs.files(nativos)
    outputs.dir(salida)
    doLast {
        nativos.files.forEach { jar ->
            val abi = Regex("natives-(.+)\\.jar").find(jar.name)!!.groupValues[1]
            copy {
                from(zipTree(jar))
                into(salida.get().dir(abi))
                include("*.so")
            }
        }
    }
}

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
    nativos("com.badlogicgames.gdx:gdx-platform:$gdxVersion:natives-arm64-v8a")
    nativos("com.badlogicgames.gdx:gdx-platform:$gdxVersion:natives-armeabi-v7a")
    testImplementation(libs.junit)
}
