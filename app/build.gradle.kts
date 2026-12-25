import java.io.ByteArrayOutputStream
import javax.inject.Inject
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

plugins {
    alias(libs.plugins.aboutlibraries.android)
    alias(libs.plugins.android.application)
    alias(libs.plugins.androidx.room)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.detekt)
}

aboutLibraries {
    collect {
        configPath = rootProject.file("config/aboutlibraries")
    }
}

detekt {
    buildUponDefaultConfig = true
    config.from(
        resources.text.fromUri("https://raw.githubusercontent.com/yuyuyuyuyu-dev/repo-config/main/detekt.yml").asFile(),
        rootProject.files("config/detekt/detekt.yml"),
    )
    source.from("src/androidTest/kotlin")
}

ktlint {
    version = libs.versions.ktlintCli.get()
}

room {
    schemaDirectory("$projectDir/schemas")
}

val releaseVersionName: String? = System.getenv("VERSION_NAME")
val releaseKeystoreFile: String? = System.getenv("KEYSTORE_FILE")

fun versionNameToCode(name: String): Int {
    val parts = name.split(".")
    require(parts.size == 3) { "VERSION_NAME must be MAJOR.MINOR.PATCH, but was: $name" }
    val (major, minor, patch) = parts.map(String::toInt)
    require(minor in 0..999 && patch in 0..999) { "minor/patch must be 0..999, but was: $name" }
    return major * 1_000_000 + minor * 1_000 + patch
}

android {
    namespace = "dev.yuyuyuyuyu.djmini"
    compileSdk {
        version =
            release(37) {
                minorApiLevel = 2
            }
    }
    defaultConfig {
        applicationId = "dev.yuyuyuyuyu.djmini"
        minSdk = 36
        targetSdk = 37
        versionCode = releaseVersionName?.let(::versionNameToCode) ?: 1
        versionName = releaseVersionName ?: "0.0.0-snapshot"
    }

    signingConfigs {
        if (releaseKeystoreFile != null) {
            create("release") {
                storeFile = file(releaseKeystoreFile)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        aidl = false
        buildConfig = false
        shaders = false
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    jvmToolchain(17)
}

tasks.register<AwaitPlayServicesUpdate>("awaitPlayServicesUpdate") {
    adb = androidComponents.sdkComponents.adb
}

dependencies {
    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)

    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.text.google.fonts)
    debugImplementation(libs.androidx.compose.ui.tooling)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.kotlinx.coroutines.test)

    androidTestImplementation(libs.kotlin.test)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.espresso.core)

    implementation(libs.androidx.appfunctions)
    ksp(libs.androidx.appfunctions.compiler)

    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.session)
    implementation(libs.kotlinx.coroutines.guava)

    androidTestImplementation(libs.androidx.test.rules)

    implementation(libs.google.play.services.litert)
    implementation(libs.kotlinx.coroutines.play.services)

    implementation(libs.androidx.room.runtime)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.work.runtime)

    implementation(libs.androidx.datastore.preferences)

    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)

    implementation(libs.google.play.billing.ktx)

    implementation(libs.aboutlibraries.compose.m3)
}

abstract class AwaitPlayServicesUpdate : DefaultTask() {
    @get:Internal
    abstract val adb: RegularFileProperty

    @get:Inject
    abstract val execOperations: ExecOperations

    @TaskAction
    fun await() {
        val versionAtBoot = playServicesVersion()
        val deadline = TimeSource.Monotonic.markNow() + 30.minutes
        var nextUpdateCheck = TimeSource.Monotonic.markNow() + 5.minutes
        while (playServicesVersion() == versionAtBoot) {
            if (deadline.hasPassedNow()) {
                throw GradleException("The Play Store did not update Google Play services in 30 minutes: $versionAtBoot")
            }
            if (nextUpdateCheck.hasPassedNow()) {
                makePlayStoreCheckForUpdates()
                nextUpdateCheck = TimeSource.Monotonic.markNow() + 5.minutes
            }
            Thread.sleep(10.seconds.inWholeMilliseconds)
        }
        logger.lifecycle("The Play Store updated Google Play services: $versionAtBoot -> ${playServicesVersion()}")
        Thread.sleep(2.minutes.inWholeMilliseconds)
    }

    private fun makePlayStoreCheckForUpdates() {
        logger.lifecycle("No update to Google Play services yet, so the Play Store is reset to make it check again.")
        adbShell("pm", "clear", "com.android.vending")
        adbShell("am", "start", "-a", "android.intent.action.MAIN", "-c", "android.intent.category.LAUNCHER", "-p", "com.android.vending")
    }

    private fun playServicesVersion(): String =
        adbShell("pm", "list", "packages", "--show-versioncode", "com.google.android.gms")
            .lines()
            .single { it.startsWith("package:com.google.android.gms ") }
            .trim()

    private fun adbShell(vararg command: String): String {
        val output = ByteArrayOutputStream()
        execOperations.exec {
            commandLine(adb.get().asFile, "shell", *command)
            standardOutput = output
        }
        return output.toString()
    }
}
