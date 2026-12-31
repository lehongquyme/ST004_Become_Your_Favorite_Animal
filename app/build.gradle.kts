import java.text.SimpleDateFormat
import java.util.Date
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
    id("com.google.dagger.hilt.android")
}

// Firebase: chỉ bật plugin khi đã có app/google-services.json (tạo trong Firebase Console cho đúng package).
// Chưa có file thì app vẫn build/chạy được, chỉ là chưa gửi Analytics/Crashlytics.
val hasGoogleServices = file("google-services.json").exists()
if (hasGoogleServices) {
    apply(plugin = "com.google.gms.google-services")
    apply(plugin = "com.google.firebase.crashlytics")
}

// Giống ST002: đọc versionCode, versionName và thông tin ký app từ keystore.properties ở thư mục gốc.
// Mẫu: keystore.properties.example. File thật chứa mật khẩu nên KHÔNG đưa lên git.
val signingProperties = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
val hasReleaseSigning = listOf("storeFile", "storePassword", "alias", "keyPassword")
    .all { !signingProperties.getProperty(it).isNullOrBlank() }
val releaseVersionCode = (signingProperties.getProperty("versionCode") ?: "1").trim().toInt()
val releaseVersionName = (signingProperties.getProperty("versionName") ?: "1.0.0").trim()

android {
    namespace = "com.tqascend.becomeanimal.app"
    compileSdk = 36
    defaultConfig {
        // ./gradlew assembleDebug -PfirebaseEmulator=true → bản debug nối Firebase Emulator trên máy dev thay cho project thật
        buildConfigField("boolean", "FIREBASE_EMULATOR", (project.findProperty("firebaseEmulator") == "true").toString())
        applicationId = "com.tqascend.becomeanimal.app"
        minSdk = 24
        targetSdk = 36
        versionCode = releaseVersionCode
        versionName = releaseVersionName
    }
    signingConfigs {
        create("release") {
            if (hasReleaseSigning) {
                storeFile = rootProject.file(signingProperties.getProperty("storeFile"))
                storePassword = signingProperties.getProperty("storePassword")
                keyAlias = signingProperties.getProperty("alias")
                keyPassword = signingProperties.getProperty("keyPassword")
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Có keystore.properties đầy đủ thì ký bằng keystore thật, chưa có thì tạm ký bằng khoá debug
            signingConfig = if (hasReleaseSigning) signingConfigs.getByName("release") else signingConfigs.getByName("debug")
            ndk { debugSymbolLevel = "SYMBOL_TABLE" }
        }
    }
    bundle {
        // KHÔNG tách theo ngôn ngữ: app đổi ngôn ngữ ngay trong app
        language { enableSplit = false }
        density { enableSplit = true }
        abi { enableSplit = true }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions { jvmTarget = "11" }
    buildFeatures { compose = true; buildConfig = true }
}

// Tên file APK/AAB theo phiên bản và ngày build: Become_Your_Favorite_Animal_v1.0.0_12.28.2026-release.apk
base {
    val formattedDate = SimpleDateFormat("MM.dd.yyyy").format(Date())
    archivesName.set("Become_Your_Favorite_Animal_v${android.defaultConfig.versionName}_$formattedDate")
}

dependencies {
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.exifinterface:exifinterface:1.3.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.hilt:hilt-navigation-compose:1.2.0")
    implementation("com.google.dagger:hilt-android:2.56")
    ksp("com.google.dagger:hilt-android-compiler:2.56")
    implementation("com.google.android.play:review-ktx:2.0.2")

    // Nhận diện khuôn mặt trên máy (không cần mạng) để tự đặt mặt nạ con vật lên mặt
    implementation("com.google.mlkit:face-detection:16.1.7")

    //firebase
    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-analytics")
    implementation("com.google.firebase:firebase-crashlytics")
    implementation("com.google.firebase:firebase-messaging")
    implementation("com.google.firebase:firebase-config")
    // Thị trấn online: vị trí người chơi + chat theo phòng, đăng nhập ẩn danh (không thu thông tin cá nhân)
    implementation("com.google.firebase:firebase-database")
    implementation("com.google.firebase:firebase-auth")
    // Đăng nhập Google qua Credential Manager
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")

    // Ads (giống ST002)
    implementation("com.github.lehongquyme:Adsmod:1.3.4")
    implementation("com.google.android.gms:play-services-ads:24.8.0")
    implementation("com.google.ads.mediation:facebook:6.21.0.0")
    implementation("com.google.ads.mediation:applovin:13.5.1.0")
    implementation("com.google.ads.mediation:ironsource:9.1.0.0")
    implementation("com.google.ads.mediation:unity:4.16.4.0")
    implementation("com.google.ads.mediation:mintegral:17.0.31.0")
    implementation("com.google.ads.mediation:pangle:7.7.0.2.0")
}
