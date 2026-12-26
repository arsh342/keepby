import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room3)
}

val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use(::load)
}

val website = "https://keepbyapp.vercel.app"

// Only the four formats with placements are compiled into the app.
val sampleAds = mapOf(
    "ADMOB_APP_ID" to "ca-app-pub-3940256099942544~3347511713",
    "AD_UNIT_BANNER" to "ca-app-pub-3940256099942544/9214589741",
    "AD_UNIT_INTERSTITIAL" to "ca-app-pub-3940256099942544/1033173712",
    "AD_UNIT_REWARDED" to "ca-app-pub-3940256099942544/5224354917",
    "AD_UNIT_APP_OPEN" to "ca-app-pub-3940256099942544/9257395921",
)
val reservedUnits = setOf("AD_UNIT_REWARDED_INTERSTITIAL", "AD_UNIT_NATIVE")
val configuredAds = (sampleAds.keys + reservedUnits).mapNotNull { key ->
    val value = providers.environmentVariable(key).orNull ?: localProps.getProperty(key)
    value?.trim()?.takeIf { it.isNotEmpty() }?.let { key to it }
}.toMap()
val releaseAds = if (configuredAds.isEmpty()) sampleAds else configuredAds

// Keep clean checkouts buildable with samples. Reject partial production configurations.
val checkReleaseAds = tasks.register("checkReleaseAds") {
    val required = sampleAds.keys.toList()
    val configured = configuredAds
    doLast {
        if (configured.isEmpty()) {
            logger.warn("No AdMob configuration. Release uses sample ads only.")
            return@doLast
        }
        val missing = required - configured.keys
        check(missing.isEmpty()) { "Missing release AdMob settings: $missing" }
        val app = configured.getValue("ADMOB_APP_ID")
        check(app.matches(Regex("ca-app-pub-[0-9]{16}~[0-9]{10}")) && !app.startsWith("ca-app-pub-3940256099942544~")) {
            "Expected a production ADMOB_APP_ID."
        }
        val publisher = app.substringBefore('~')
        val units = configured - "ADMOB_APP_ID"
        units.forEach { (key, id) ->
            check(id.matches(Regex("$publisher/[0-9]{10}"))) { "Invalid or mismatched AdMob publisher for $key." }
        }
        check(units.values.distinct().size == units.size) { "Use a different AdMob unit ID for each format." }
    }
}
tasks.matching { it.name == "preReleaseBuild" }.configureEach { dependsOn(checkReleaseAds) }

// Release signing (optional): set storeFile/storePassword/keyAlias/keyPassword
// in local.properties (gitignored) for a reproducible signed bundle from CLI.
// When absent, release builds stay unsigned and Android Studio's signing
// wizard can still be used to produce the upload artifact.
val releaseStoreFile = localProps.getProperty("storeFile")
val releaseStorePassword = localProps.getProperty("storePassword")
val releaseKeyAlias = localProps.getProperty("keyAlias")
val releaseKeyPassword = localProps.getProperty("keyPassword")
val hasReleaseSigning = !releaseStoreFile.isNullOrBlank() &&
    !releaseStorePassword.isNullOrBlank() &&
    !releaseKeyAlias.isNullOrBlank() &&
    !releaseKeyPassword.isNullOrBlank()

android {
    namespace = "com.arsh.keepby"
    // Pin to the installed NDK so AGP finds the strip/symbol tools for release packaging.
    ndkVersion = "30.0.16248370"
    compileSdk = 37
    // Compose-ui 1.13.1 requires API 37.1+; 37.2 is the installed platform (targetSdk stays 36).
    compileSdkMinor = 2

    defaultConfig {
        applicationId = "com.arsh.keepby"
        minSdk = 24
        buildConfigField("String", "PRIVACY_URL", "\"$website/privacy.html\"")
        targetSdk = 36
        // Closed testing used version code 2. Never reuse an uploaded code.
        versionCode = 3
        versionName = "1.0.2"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = rootProject.file(releaseStoreFile!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            isMinifyEnabled = false
            manifestPlaceholders["ADMOB_APP_ID"] = sampleAds["ADMOB_APP_ID"].orEmpty()
            sampleAds.keys.forEach { key ->
                buildConfigField("String", key, "\"${sampleAds[key].orEmpty()}\"")
            }
            buildConfigField("String", "RETAILER_RULES_URL", "\"$website/retailers.json\"")
        }

        release {
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            // Required for Play DEX optimization / memory budgets (Feb 2027) and minimal APK size.
            isMinifyEnabled = true
            isShrinkResources = true
            ndk {
                // Embed native debug symbols in the AAB so Play Console can
                // symbolicate native crashes/ANRs. Fixes the "contains native
                // code, and you've not uploaded debug symbols" warning on upload.
                // SYMBOL_TABLE (not FULL): our native code is prebuilt AAR .so
                // files without DWARF sections — FULL extracts nothing from
                // them, while SYMBOL_TABLE embeds the .symtab that exists
                // (e.g. libsqliteJni.so). Verified in the produced .aab.
                debugSymbolLevel = "SYMBOL_TABLE"
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            manifestPlaceholders["ADMOB_APP_ID"] = releaseAds["ADMOB_APP_ID"].orEmpty()
            sampleAds.keys.forEach { key ->
                buildConfigField("String", key, "\"${releaseAds[key].orEmpty()}\"")
            }
            buildConfigField("String", "RETAILER_RULES_URL", "\"${localProps.getProperty("RETAILER_RULES_URL") ?: "$website/retailers.json"}\"")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        // Required for java.time.* on minSdk 24–25; verify desugar_jdk_libs patch in Gradle sync.
        isCoreLibraryDesugaringEnabled = true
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

room3 {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.biometric)
    implementation(libs.tink.android)
    implementation(libs.androidx.exif)
    coreLibraryDesugaring(libs.desugar.jdk.libs)
    implementation(libs.androidx.core)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.process)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.bundles.compose.ui)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    implementation(libs.androidx.navigation.compose)

    implementation(libs.androidx.room3.runtime)
    // BundledSQLiteDriver ships SQLite compiled with FTS5 enabled (framework SQLite may lack it).
    implementation(libs.androidx.sqlite.bundled)
    ksp(libs.androidx.room3.compiler)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime.ktx)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    implementation(libs.mlkit.document.scanner)
    implementation(libs.mlkit.text.recognition)

    implementation(libs.google.ads.nextgen)
    implementation(libs.google.ump)
    implementation(libs.google.play.review)
    implementation(libs.haze)
    implementation(libs.oneui.icons)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
}
