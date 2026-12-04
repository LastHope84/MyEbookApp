import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}
// Optional offline-translation build. The normal build uses a fail-closed stub;
// CI builds the Foxlet 0.5.0 AAR from pinned open-source source and passes it here.
val foxletAar = providers.gradleProperty("foxletAar").orNull

// The signing password is never in the source: it comes from a Gradle property
// or the environment, which CI fills from a repository secret. A checkout
// without either builds unsigned rather than carrying a secret in public.
val persistentKeystore = file("app/persistent.keystore")
val persistentPassword = providers.gradleProperty("persistentKeystorePassword").orNull
    ?: System.getenv("MYEBOOKAPP_KEYSTORE_PASSWORD")
    ?: ""
val usePersistentKeystore = persistentKeystore.exists() && persistentPassword.isNotBlank()
val persistentKeyAlias = providers.gradleProperty("persistentKeyAlias").orNull
    ?: System.getenv("MYEBOOKAPP_KEY_ALIAS")
    ?: "myebook"
val persistentKeyPassword = providers.gradleProperty("persistentKeyPassword").orNull
    ?: System.getenv("MYEBOOKAPP_KEY_PASSWORD")
    ?: persistentPassword

android {
    namespace = "com.example.myebookapp"
    compileSdk = if (foxletAar != null) 36 else 35
    ndkVersion = "26.1.10909125" // Uses the version pre-installed on GitHub

    // The version lives in a committed file, so a release can be prepared locally
    // and rebuilt anywhere. It used to come from GITHUB_RUN_NUMBER, which made
    // the version depend on how many times CI had run.
    val versionFile = rootProject.file("version.properties")
    val versionProps = Properties().apply {
        if (versionFile.isFile) versionFile.inputStream().use { load(it) }
    }
    val buildNum = providers.gradleProperty("versionCode").orNull?.toIntOrNull()
        ?: versionProps.getProperty("versionCode")?.toIntOrNull() ?: 1
    val buildName = providers.gradleProperty("versionName").orNull
        ?: versionProps.getProperty("versionName") ?: "0.0.0"
    // Overridable so an experimental build can install beside the stable one:
    //   gradle assembleRelease -PappId=io.github.LastHope1984.myebookapp -PappLabel="MyEbookApp (test)"
    // The Kotlin namespace stays com.example.myebookapp; only the installed
    // identity changes, which is what backup path rebasing has to cope with.
    val appId = providers.gradleProperty("appId").orNull ?: "io.github.LastHope1984.myebookapp"
    val appLabel = providers.gradleProperty("appLabel").orNull ?: "MyEbookApp"
    defaultConfig {
        applicationId = appId
        manifestPlaceholders["appLabel"] = appLabel
        minSdk = if (foxletAar != null) 28 else 24; targetSdk = 35
        versionCode = buildNum; versionName = buildName
        ndk { abiFilters += if (foxletAar != null) listOf("arm64-v8a") else listOf("arm64-v8a", "armeabi-v7a") }
    }
    externalNativeBuild { cmake { path = file("src/main/cpp/CMakeLists.txt") } }
    signingConfigs {
        // The password is never in the source. It comes from a Gradle property or
        // the environment, both of which CI fills from a repository secret; a
        // contributor without either simply gets an unsigned build instead of a
        // hardcoded secret in a public repository.
        create("persistentDebug") {
            if (usePersistentKeystore) {
                storeFile = persistentKeystore
                storePassword = persistentPassword
                keyAlias = persistentKeyAlias
                keyPassword = persistentKeyPassword
            }
        }
    }
    buildTypes {
        getByName("debug") { if (usePersistentKeystore) signingConfig = signingConfigs.getByName("persistentDebug") }
        // Same key as the debug build, so it installs over it, but not debuggable:
        // the debug runtime is a large part of the cold-start time.
        getByName("release") {
            isMinifyEnabled = false
            if (usePersistentKeystore) signingConfig = signingConfigs.getByName("persistentDebug")
        }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17; isCoreLibraryDesugaringEnabled = true }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
    if (foxletAar != null) {
        require(file(foxletAar).isFile) { "-PfoxletAar must point to a source-built Foxlet 0.5.0 AAR" }
        sourceSets.getByName("main").java.srcDir("src/foxlet/java")
    } else {
        sourceSets.getByName("main").java.srcDir("src/nofoxlet/java")
    }
}
dependencies {
    if (foxletAar != null) {
        implementation(files(foxletAar))
        implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    }
    testImplementation("junit:junit:4.13.2")
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")
    // Pinned rather than the BOM: material3 1.4.0 adds sheetGesturesEnabled,
    // and Compose 1.8 core is the line our Kotlin 2.1 compiler supports.
    implementation("androidx.compose.ui:ui:1.8.2")
    implementation("androidx.compose.material3:material3:1.4.0")
    // The Material 3 1.4.0 line no longer pulls the Material icons in.
    implementation("androidx.compose.material:material-icons-core:1.7.8")
    implementation("androidx.activity:activity-compose:1.10.0"); implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.fragment:fragment-ktx:1.8.5"); implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    val r = "3.1.2"
    implementation("org.readium.kotlin-toolkit:readium-shared:$r"); implementation("org.readium.kotlin-toolkit:readium-streamer:$r"); implementation("org.readium.kotlin-toolkit:readium-navigator:$r")
    val rm = "2.7.2"
    implementation("androidx.room:room-runtime:$rm"); implementation("androidx.room:room-ktx:$rm"); implementation("androidx.room:room-paging:$rm"); ksp("androidx.room:room-compiler:$rm")
    implementation("androidx.paging:paging-compose:3.3.5"); implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("androidx.media:media:1.7.0")
    implementation("com.tom-roush:pdfbox-android:2.0.27.0")
    implementation("com.github.junrar:junrar:8.1.2")
}
