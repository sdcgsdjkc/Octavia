import java.util.Properties
import java.text.SimpleDateFormat
import java.util.Date

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.vladislav.carcontrol"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.vladislav.carcontrol"
        minSdk = 26
        targetSdk = 34
        versionCode = 3
        versionName = "1.1"

        // Данные StarLine по умолчанию — из local.properties (в .gitignore). Пусто → экран входа.
        val lp = Properties().apply {
            val f = rootProject.file("local.properties"); if (f.exists()) f.inputStream().use { load(it) }
        }
        fun sl(k: String) = "\"${lp.getProperty(k, "").replace("\\", "\\\\").replace("\"", "\\\"")}\""
        buildConfigField("String", "STARLINE_APP_ID", sl("starline.appId"))
        buildConfigField("String", "STARLINE_SECRET", sl("starline.secret"))
        buildConfigField("String", "STARLINE_LOGIN", sl("starline.login"))
        buildConfigField("String", "STARLINE_PASS", sl("starline.pass"))

        resourceConfigurations += listOf("ru")
        // дата сборки (по дням — чтобы не пересобирать всё на каждый запуск)
        buildConfigField("String", "BUILD_DATE", "\"${SimpleDateFormat("d.MM.yyyy").format(Date())}\"")
    }

    signingConfigs {
        create("release") {
            val props = Properties().apply {
                rootProject.file("keystore/keystore.properties").inputStream().use { load(it) }
            }
            storeFile = rootProject.file(props.getProperty("storeFile"))
            storePassword = props.getProperty("storePassword")
            keyAlias = props.getProperty("keyAlias")
            keyPassword = props.getProperty("keyPassword")
            // Все схемы подписи: установщик Xiaomi HyperOS отказывал APK только с v2 («Приложение не установлено»)
            enableV1Signing = true
            enableV2Signing = true
            enableV3Signing = true
        }
    }

    buildTypes {
        debug {
            isDebuggable = true
            // Тот же ключ, что у релиза: debug и release ставятся друг поверх друга
            signingConfig = signingConfigs.getByName("release")
        }
        release {
            // Постоянный ключ проекта (keystore/, бэкап в ~/Documents/CarControl-keystore-backup). Не терять!
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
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
    kotlinOptions { jvmTarget = "17" }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // Рендер экранов в PNG (Robolectric + Roborazzi) — только тесты
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.systemProperty("robolectric.graphicsMode", "NATIVE")
                it.systemProperty("roborazzi.test.record", "true")
                it.maxHeapSize = "3g"
                it.testLogging { events("failed") }
                // каждый класс — в своей JVM: фоновые корутины одного класса не мешают «простою» Compose в другом
                it.forkEvery = 1L
            }
        }
    }

    packaging {
        resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.fragment.ktx)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.security.crypto)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.osmdroid)
    debugImplementation(libs.androidx.ui.tooling)

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20231013")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
    testImplementation("androidx.test:core:1.5.0")
    testImplementation("org.robolectric:robolectric:4.12.2")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.26.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.26.0")
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

// BuildConfig-строки — константы, Kotlin встраивает их при компиляции: меняется local.properties → пересобираем
tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
    inputs.file(rootProject.file("local.properties")).withPropertyName("localProperties").optional()
}
