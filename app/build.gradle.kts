import java.io.ByteArrayOutputStream
import javax.inject.Inject
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.androidx.room)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.detekt)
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

val awaitPlayServicesUpdate =
    tasks.register<AwaitPlayServicesUpdate>("awaitPlayServicesUpdate") {
        adb = androidComponents.sdkComponents.adb
    }

tasks.named { it.startsWith("connected") }.configureEach {
    mustRunAfter(awaitPlayServicesUpdate)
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
    implementation(libs.yuyuyuyuyu.mycomposables)
    debugImplementation(libs.androidx.compose.ui.tooling)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)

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
}

abstract class AwaitPlayServicesUpdate : DefaultTask() {
    @get:Internal
    abstract val adb: RegularFileProperty

    @get:Inject
    abstract val execOperations: ExecOperations

    @TaskAction
    fun await() {
        val versionAtBoot = playServicesVersion()
        val deadline = TimeSource.Monotonic.markNow() + 10.minutes
        while (playServicesVersion() == versionAtBoot) {
            if (deadline.hasPassedNow()) {
                logger.warn(
                    "::warning::The Play Store did not update Google Play services within 10 minutes, " +
                        "so an update may still kill the app during the tests.",
                )
                return
            }
            Thread.sleep(10.seconds.inWholeMilliseconds)
        }
        logger.lifecycle("The Play Store updated Google Play services: $versionAtBoot -> ${playServicesVersion()}")
        Thread.sleep(30.seconds.inWholeMilliseconds)
    }

    private fun playServicesVersion(): String {
        val output = ByteArrayOutputStream()
        execOperations.exec {
            commandLine(adb.get().asFile, "shell", "pm", "list", "packages", "--show-versioncode", "com.google.android.gms")
            standardOutput = output
        }
        return output
            .toString()
            .lines()
            .single { it.startsWith("package:com.google.android.gms ") }
            .trim()
    }
}
