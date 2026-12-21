plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "edu.hitsz.aircraftwar2026"
    // 编译可用的 Android API；这是构建配置，不代表模拟器必须使用同一个 API 版本。
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    // 应用身份、最低运行版本与目标行为版本；API 35 模拟器满足当前 minSdk 30。
    defaultConfig {
        applicationId = "edu.hitsz.aircraftwar2026"
        minSdk = 30
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    // 业务源码按 Java 11 语言级别编译；运行 Gradle 的 JDK 版本可以更高。
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.appcompat)
    implementation(libs.material)
    implementation(libs.activity)
    implementation(libs.constraintlayout)
    // 网络依赖版本与课程提供的 HTTPDemo 对齐。
    // OkHttp 负责异步 HTTP，Gson 负责 JSON；版本沿用课程 HTTPDemo。
    implementation(libs.okhttp)
    implementation(libs.gson)
    testImplementation(libs.junit)
    // 仅 JVM 测试使用的假 HTTP 服务依赖，不打入正式应用。
    testImplementation(libs.okhttp.mockwebserver)
    androidTestImplementation(libs.ext.junit)
    androidTestImplementation(libs.espresso.core)
}
