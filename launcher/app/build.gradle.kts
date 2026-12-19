plugins {
    id("com.android.application")
    id("dev.detekt")
    id("org.jlleitschuh.gradle.ktlint")
}

android {
    namespace = "me.damon.glasshome"
    compileSdk = 36

    defaultConfig {
        applicationId = "me.damon.glasshome"
        minSdk = 26
        // 31 keeps Play Protect quiet on Android 12 TVs; package visibility is declared in the
        // manifest so the launcher can still enumerate every installed app.
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildFeatures {
        buildConfig = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}

kotlin {
    jvmToolchain(25)
}

dependencies {
    implementation("androidx.recyclerview:recyclerview:1.4.0")
    implementation("androidx.dynamicanimation:dynamicanimation:1.1.0")
    implementation("androidx.activity:activity-ktx:1.13.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.11.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    implementation("androidx.exifinterface:exifinterface:1.4.1")
    implementation("io.ktor:ktor-client-cio:3.2.3")
    implementation("aws.sdk.kotlin:s3:1.9.57")
    implementation("io.ktor:ktor-server-core:3.2.3")
    implementation("io.ktor:ktor-server-cio:3.2.3")
    implementation("io.ktor:ktor-server-status-pages:3.2.3")
    implementation("com.google.zxing:core:3.5.3")

    constraints {
        implementation("com.squareup.okhttp3:okhttp:5.2.0") {
            version { strictly("5.2.0") }
        }
    }

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.17")
    testImplementation("androidx.test:core:1.7.0")
    testImplementation("androidx.test.ext:junit:1.3.0")
    testImplementation("io.ktor:ktor-server-test-host:3.2.3")

    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test:rules:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test.uiautomator:uiautomator:2.4.0")
}

// TV install/launch/test tasks: ./gradlew tvInstall, tvLaunch, tvHome, tvTest, tvScreenshot
apply(from = "$rootDir/gradle/tv.gradle.kts")

// Strict static analysis: every rule on, thresholds tightened in config/detekt/detekt.yml.
// The tree carries no baseline — `./gradlew verify` is green on its own.
detekt {
    buildUponDefaultConfig = true
    allRules = true
    parallel = true
    config.setFrom("$rootDir/config/detekt/detekt.yml")
    failOnSeverity = dev.detekt.gradle.extensions.FailOnSeverity.Warning
}

tasks.withType<dev.detekt.gradle.Detekt>().configureEach {
    reports {
        html.required.set(true)
        sarif.required.set(true)
        checkstyle.required.set(true)
        markdown.required.set(false)
    }
}

// Formatting. ktlint owns style so detekt's formatting rules are switched off in
// config/detekt/detekt.yml. `./gradlew ktlintFormat` fixes, `ktlintCheck` verifies.
ktlint {
    version.set("2.0.0")
    android.set(true)
    outputToConsole.set(true)
    outputColorName.set("RED")
    ignoreFailures.set(false)
    filter {
        exclude("**/generated/**")
        exclude("**/build/**")
    }
    reporters {
        reporter(org.jlleitschuh.gradle.ktlint.reporter.ReporterType.PLAIN)
        reporter(org.jlleitschuh.gradle.ktlint.reporter.ReporterType.SARIF)
    }
}

// One task for CI and for pre-commit: `./gradlew verify`. Fixes nothing, only reports.
tasks.register("verify") {
    group = "verification"
    description = "Runs every static check: detekt + ktlint."
    dependsOn("detekt")
    dependsOn("ktlintCheck")
}
