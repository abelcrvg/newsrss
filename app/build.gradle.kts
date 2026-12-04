import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

/**
 * Sync credentials are read from (in order): Gradle properties, local.properties,
 * then environment variables. Nothing sensitive is committed to the repo.
 *
 * local.properties:
 *   newsrss.supabaseFunctionUrl=https://<project>.supabase.co/functions/v1/news-sync
 *   newsrss.supabasePublishableKey=sb_publishable_...
 */
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use(::load)
}

fun syncSetting(localKey: String, gradleKey: String, envKey: String): String =
    providers.gradleProperty(gradleKey).orNull
        ?: localProperties.getProperty(localKey)
        ?: providers.environmentVariable(envKey).orNull
        ?: ""

android {
    namespace = "com.abelcrvg.newsrss"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.abelcrvg.newsrss"
        minSdk = 26
        targetSdk = 36
        // Every CI build receives a higher versionCode so Android treats the APK
        // as an update instead of as the same installed version.
        versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
        versionName = "0.2.0"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    buildTypes.configureEach {
        buildConfigField("String", "SUPABASE_FUNCTION_URL", "\"${syncSetting("newsrss.supabaseFunctionUrl", "newsrssSupabaseFunctionUrl", "NEWSRSS_SUPABASE_FUNCTION_URL")}\"")
        buildConfigField("String", "SUPABASE_PUBLISHABLE_KEY", "\"${syncSetting("newsrss.supabasePublishableKey", "newsrssSupabasePublishableKey", "NEWSRSS_SUPABASE_PUBLISHABLE_KEY")}\"")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }

    packaging {
        resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        freeCompilerArgs.add("-opt-in=androidx.compose.material3.ExperimentalMaterial3Api")
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.06.00")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.10.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.10.0")
    implementation("androidx.work:work-runtime-ktx:2.10.5")

    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("org.jsoup:jsoup:1.23.2")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("io.coil-kt.coil3:coil-compose:3.4.0")
    implementation("io.coil-kt.coil3:coil-network-okhttp:3.4.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.google.mlkit:translate:17.0.3")
    implementation("com.google.mlkit:language-id:17.0.6")
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")

    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}