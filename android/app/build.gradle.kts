import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.room)
    alias(libs.plugins.baselineprofile)
    alias(libs.plugins.ktlint)
}

// IDs de AdMob: en debug siempre los IDs de prueba oficiales de Google.
// En release se leen de ads.properties (fuera de git). Si falta, se usan los de
// prueba y se avisa: así nunca se suben IDs reales al repositorio.
val testAdmobAppId = "ca-app-pub-3940256099942544~3347511713"
val testAdmobBannerId = "ca-app-pub-3940256099942544/9214589741"
val adsProperties = Properties().apply {
    val file = rootProject.file("ads.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
val releaseAdmobAppId: String = adsProperties.getProperty("ADMOB_APP_ID") ?: testAdmobAppId
val releaseAdmobBannerId: String = adsProperties.getProperty("ADMOB_BANNER_ID") ?: testAdmobBannerId
if (!rootProject.file("ads.properties").exists()) {
    logger.warn("ads.properties no existe: el release usará los IDs de PRUEBA de AdMob.")
}

// Metas compartidas: datos del proyecto de Firebase en firebase.properties (fuera de git).
// Si falta, la función queda oculta en la app y todo lo demás funciona igual.
val firebaseProperties = Properties().apply {
    val file = rootProject.file("firebase.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
fun firebaseValue(key: String): String = (firebaseProperties.getProperty(key) ?: "").trim()
if (!rootProject.file("firebase.properties").exists()) {
    logger.warn("firebase.properties no existe: las metas compartidas quedarán ocultas en esta compilación.")
}

// La firma vive SOLO en la Mac, fuera del repositorio.
val firmaFile: File = (
    providers.gradleProperty("ahorro.firma").orNull
        ?: System.getenv("AHORRO_FIRMA")
        ?: "${System.getProperty("user.home")}/Documents/Tovel/01 Gestión Tovel/Llaves y firmas/ahorro-android/firma.properties"
    ).let { File(it) }
val firma = Properties().apply {
    if (firmaFile.exists()) firmaFile.inputStream().use { load(it) }
}
val hasFirma = firmaFile.exists() && firma.getProperty("storeFile") != null

android {
    namespace = "com.tovel.ahorro"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.tovel.ahorro"
        minSdk = 26
        targetSdk = 36
        versionCode = 3
        versionName = "1.0.2"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables.useSupportLibrary = true
        buildConfigField("String", "PRIVACY_URL", "\"https://anderssont-var.github.io/AnderssonT-var.github/privacidad-ahorro.html\"")
        buildConfigField("String", "PRO_PRODUCT_ID", "\"ahorro_pro\"")
        buildConfigField("String", "FIREBASE_PROJECT_ID", "\"${firebaseValue("FIREBASE_PROJECT_ID")}\"")
        buildConfigField("String", "FIREBASE_APP_ID", "\"${firebaseValue("FIREBASE_APP_ID")}\"")
        buildConfigField("String", "FIREBASE_API_KEY", "\"${firebaseValue("FIREBASE_API_KEY")}\"")
    }

    signingConfigs {
        if (hasFirma) {
            create("release") {
                val store = File(firma.getProperty("storeFile"))
                storeFile = if (store.isAbsolute) store else File(firmaFile.parentFile, store.path)
                storePassword = firma.getProperty("storePassword")
                keyAlias = firma.getProperty("keyAlias")
                keyPassword = firma.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            manifestPlaceholders["admobAppId"] = testAdmobAppId
            buildConfigField("String", "ADMOB_BANNER_ID", "\"$testAdmobBannerId\"")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            manifestPlaceholders["admobAppId"] = releaseAdmobAppId
            buildConfigField("String", "ADMOB_BANNER_ID", "\"$releaseAdmobBannerId\"")
            if (hasFirma) signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    androidResources {
        generateLocaleConfig = true
        // Solo español e inglés (las librerías traen decenas de idiomas a medio traducir).
        localeFilters += listOf("es", "en")
    }

    sourceSets {
        // Esquemas de Room para MigrationTestHelper: debug (Robolectric) y androidTest (dispositivo).
        // No llegan al APK de release.
        getByName("debug").assets.directories.add("$projectDir/schemas")
        getByName("androidTest").assets.directories.add("$projectDir/schemas")
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
            all {
                it.maxHeapSize = "2g"
                it.systemProperty("robolectric.logging.enabled", "false")
                // Las capturas de pantalla (ScreenshotTour) solo se generan si se pide: -Pcapturas
                it.systemProperty("ahorro.capturas", project.hasProperty("capturas").toString())
                it.systemProperty("ahorro.capturas.dir", rootProject.file("capturas").absolutePath)
            }
        }
    }

    lint {
        abortOnError = true
        warningsAsErrors = false
        checkReleaseBuilds = true
        // OldTargetApi: targetSdk 36 es el que exige Google Play hoy (ver DECISIONES.md).
        disable +=
            setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion", "ObsoleteLintCustomCheck", "OldTargetApi")
    }

    packaging {
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "/META-INF/LICENSE*")
    }
}

room {
    schemaDirectory("$projectDir/schemas")
}

ksp {
    arg("room.generateKotlin", "true")
}

baselineProfile {
    // El perfil se genera en la Mac con un emulador (ver COMPILAR-EN-LA-MAC.md).
    automaticGenerationDuringBuild = false
}

ktlint {
    android.set(true)
    filter {
        exclude { it.file.path.contains("/build/") }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.navigation.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material3.adaptive)
    implementation(libs.androidx.compose.animation)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)
    implementation(libs.androidx.biometric)
    implementation(libs.billing.ktx)
    implementation(libs.play.services.ads)
    implementation(libs.ump)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.auth)
    implementation(libs.kotlinx.coroutines.play.services)
    // Respaldo en la carpeta privada de la app dentro de Google Drive (permiso drive.appdata).
    implementation(libs.play.services.auth)
    implementation(libs.play.review.ktx)
    implementation(libs.androidx.profileinstaller)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    "baselineProfile"(project(":baselineprofile"))

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.junit)
    testImplementation(libs.androidx.room.testing)
    testImplementation(libs.androidx.work.testing)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.hilt.android.testing)
    kspTest(libs.hilt.compiler)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
}
