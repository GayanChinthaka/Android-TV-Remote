import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("kotlin-parcelize")
//    id("com.google.protobuf") version "0.9.4"  // Add this line
}

android {
    namespace = "com.out.androidtvremote"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.out.androidtvremote"
        minSdk = 24
        targetSdk = 35
        versionCode = 200
        versionName = "2.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Release signing reads STORE_PASSWORD, STORE_ALIAS and KEY_PASSWORD from local.properties (git-ignored),
    // or from environment variables with the same names (GitHub Actions). Without them, release builds are unsigned.
    val localProps = Properties().apply {
        val f = rootProject.file("local.properties")
        if (f.exists()) f.inputStream().use { load(it) }
    }
    fun signingValue(name: String): String? =
        localProps.getProperty(name)?.takeIf { it.isNotBlank() }
            ?: System.getenv(name)?.takeIf { it.isNotBlank() }
    val releaseKeystore = rootProject.file("app/keystore/release.keystore")

    signingConfigs {
        if (releaseKeystore.exists() && signingValue("STORE_PASSWORD") != null) {
            create("release") {
                storeFile = releaseKeystore
                storePassword = signingValue("STORE_PASSWORD")
                keyAlias = signingValue("STORE_ALIAS")
                keyPassword = signingValue("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            signingConfigs.findByName("release")?.let { signingConfig = it }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
    kotlinOptions {
        jvmTarget = "1.8"
    }
    buildFeatures {
        viewBinding = true
        buildConfig = true
    }

    // FIXED: Proper sourceSets configuration for Kotlin DSL
//    sourceSets {
//        getByName("main") {
//            java.srcDirs("src/main/java")
//        }
//    }


    packagingOptions {
        resources {
            excludes.add("/META-INF/{AL2.0,LGPL2.1}")
            excludes.add("META-INF/DEPENDENCIES")
            excludes.add("META-INF/LICENSE")
            excludes.add("META-INF/LICENSE.txt")
            excludes.add("META-INF/license.txt")
            excludes.add("META-INF/NOTICE")
            excludes.add("META-INF/NOTICE.txt")
            excludes.add("META-INF/notice.txt")
            excludes.add("META-INF/ASL2.0")
            excludes.add("META-INF/ASL2.0")
            excludes.add("META-INF/*.kotlin_module")
            excludes.add("META-INF/org/apache/commons/codec/language/bm/gen_approx_greeklatin.txt")
        }
    }

}
// Protobuf configuration
//protobuf {
//    protoc {
//        artifact = "com.google.protobuf:protoc:3.24.4"
//    }
//    generateProtoTasks {
//        all().forEach { task ->
//            task.builtins {
//                maybeCreate("java")  // full java, no lite
//            }
//        }
//    }
//}



dependencies {
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.core:core:1.17.0")
    implementation("androidx.appcompat:appcompat:1.7.1")
    implementation("com.google.android.material:material:1.13.0")
    implementation("androidx.constraintlayout:constraintlayout:2.2.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.10.0")
    implementation("androidx.lifecycle:lifecycle-livedata-ktx:2.10.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.10.0")
    implementation("androidx.navigation:navigation-fragment-ktx:2.9.7")
    implementation("androidx.navigation:navigation-ui-ktx:2.9.7")
    implementation("androidx.preference:preference-ktx:1.2.1")
    // Scalable dp sizes
    implementation("com.intuit.sdp:sdp-android:1.1.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("com.jakewharton.timber:timber:5.0.1")

    // TV discovery, volume and connection state
    implementation(project(mapOf("path" to ":ConnectSDK")))

    // Android TV remote protocol (pairing and remote messages)
    implementation("com.google.protobuf:protobuf-java:3.24.4")
    implementation("org.bouncycastle:bcprov-jdk15on:1.70")

    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
}
