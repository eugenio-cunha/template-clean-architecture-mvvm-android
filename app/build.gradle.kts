plugins {
    alias(libs.plugins.b256.android.application)
    alias(libs.plugins.b256.android.compose)
    alias(libs.plugins.b256.flavors)
    alias(libs.plugins.b256.hilt)
    alias(libs.plugins.b256.android.test)
}

android {
    namespace = "br.com.b256.genesis"

    defaultConfig {
        applicationId = "br.com.b256.genesis"
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
}

dependencies {
    implementation(projects.presentation)
    implementation(projects.domain)
    implementation(projects.data)

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.kotlinx.coroutines.core)
}
