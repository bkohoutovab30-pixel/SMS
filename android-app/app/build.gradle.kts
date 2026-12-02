plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

dependencies {\n    implementation("androidx.activity:activity-ktx:1.9.3")\n}\n\nandroid {
    namespace = "cz.bkohoutova.sms"
    compileSdk = 35

    defaultConfig {
        applicationId = "cz.bkohoutova.sms"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }
}
