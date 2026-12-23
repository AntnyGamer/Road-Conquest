import java.net.URI

plugins {
    id("com.android.application")
    id("com.google.firebase.crashlytics")
    id("com.google.gms.google-services")
}

val accountApiUrl = providers.gradleProperty("ROADCONQUEST_ACCOUNT_API_URL").getOrElse(
    "https://roadconquest-api.22abongiovanni.workers.dev"
)
val mapGatewayUrl = providers.gradleProperty("ROADCONQUEST_MAP_GATEWAY_URL").getOrElse(
    "https://roadconquest-maps.22abongiovanni.workers.dev"
)
for (endpoint in listOf(mapGatewayUrl).filter { it.isNotBlank() }) {
    val uri = URI(endpoint)
    require(uri.scheme == "https" && uri.host != null && uri.userInfo == null && uri.query == null && uri.fragment == null) {
        "Map service origins must use HTTPS without embedded credentials, query or fragment."
    }
}
val placeOverlayConfigUrl = providers.gradleProperty("ROADCONQUEST_PLACE_OVERLAY_CONFIG_URL").getOrElse(
    "https://raw.githubusercontent.com/AntnyGamer/Road-Conquest/main/OVERLAY_PROVIDER.txt"
)
// Explicit opt-in for an internal Play build; ordinary builds remain hidden.
val leaderboardsVisible = providers.gradleProperty("ROADCONQUEST_LEADERBOARDS_VISIBLE")
    .getOrElse("false").toBooleanStrict()

// Public SDK IDs are embedded in Android builds. Nonblank Gradle properties or
// environment variables can override these defaults for alternate placements.
fun liftoffProperty(key: String, defaultId: String): String = providers.gradleProperty(key)
    .orElse(providers.environmentVariable(key)).getOrElse("").trim().ifEmpty { defaultId }
val liftoffAppId = liftoffProperty("ROADCONQUEST_LIFTOFF_APP_ID", "6afb5f83d830ee01b9af581f")
val liftoffBannerId = liftoffProperty("ROADCONQUEST_LIFTOFF_BANNER_ID", "BANNER_AD-4938034")
val liftoffRewardedId = liftoffProperty("ROADCONQUEST_LIFTOFF_REWARDED_ID", "REWARDED_AD-9692847")
val liftoffRewardPoints = providers.gradleProperty("ROADCONQUEST_LIFTOFF_REWARD_POINTS")
    .getOrElse("25").toInt()
require(liftoffRewardPoints in 1..1000) { "Liftoff rewarded ad points must be between 1 and 1000." }
val liftoffIds = listOf(liftoffAppId, liftoffBannerId, liftoffRewardedId)
require(liftoffIds.all { it.isEmpty() } || liftoffIds.all { it.isNotEmpty() }) {
    "Provide all three ROADCONQUEST_LIFTOFF IDs, or leave all three unset."
}

android {
    namespace = "com.roadconquest.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.roadconquest.app"
        minSdk = 31
        targetSdk = 37
        versionCode = 103
        versionName = "1.0.6"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        testInstrumentationRunnerArguments["timeout_msec"] = "120000"
        val escapedAccountApiUrl = accountApiUrl.replace("\\", "\\\\").replace("\"", "\\\"")
        val escapedPlaceOverlayConfigUrl = placeOverlayConfigUrl.replace("\\", "\\\\").replace("\"", "\\\"")
        buildConfigField("String", "ACCOUNT_API_URL", "\"$escapedAccountApiUrl\"")
        buildConfigField("String", "MAP_GATEWAY_URL", "\"${mapGatewayUrl.replace("\\", "\\\\").replace("\"", "\\\"")}\"")
        buildConfigField("String", "PLACE_OVERLAY_CONFIG_URL", "\"$escapedPlaceOverlayConfigUrl\"")
        buildConfigField("boolean", "LEADERBOARDS_VISIBLE", leaderboardsVisible.toString())
        buildConfigField("String", "LIFTOFF_APP_ID", "\"$liftoffAppId\"")
        buildConfigField("String", "LIFTOFF_BANNER_ID", "\"$liftoffBannerId\"")
        buildConfigField("String", "LIFTOFF_REWARDED_ID", "\"$liftoffRewardedId\"")
        buildConfigField("int", "LIFTOFF_REWARD_POINTS", liftoffRewardPoints.toString())
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        release {
            // R8 and optimized resource shrinking remove unused shipped code/resources.
            // MapLibre's own consumer rules protect JNI/reflection entry points.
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

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    lint {
        baseline = file("lint-baseline.xml")
        warningsAsErrors = true
        abortOnError = true
    }
}

// CI partitions compiled test classes, not source filenames or test methods.
// Keep nested classes with their owning suite. The default local task still
// runs every test, with the same per-class Robolectric process isolation.
val shardCountProperty = providers.gradleProperty("ROADCONQUEST_TEST_SHARD_COUNT").orNull
val shardIndexProperty = providers.gradleProperty("ROADCONQUEST_TEST_SHARD_INDEX").orNull
require((shardCountProperty == null) == (shardIndexProperty == null)) {
    "Set both ROADCONQUEST_TEST_SHARD_COUNT and ROADCONQUEST_TEST_SHARD_INDEX, or neither."
}
val testShardCount = shardCountProperty?.toInt() ?: 1
val testShardIndex = shardIndexProperty?.toInt() ?: 0
require(testShardCount in 1..32 && testShardIndex in 0 until testShardCount) {
    "Invalid Android unit-test shard."
}

tasks.withType<Test>().configureEach {
    if (testShardCount > 1) {
        inputs.property("roadConquestTestShardCount", testShardCount)
        inputs.property("roadConquestTestShardIndex", testShardIndex)
        include(org.gradle.api.specs.Spec<org.gradle.api.file.FileTreeElement> { entry ->
            entry.isDirectory || Math.floorMod(
                entry.relativePath.pathString.substringBefore('
    // Isolate Robolectric's legacy UI, native Canvas and SQLite backends on every host.
    // Sharing their native runtime can corrupt JNI bindings on Windows and Linux.
    forkEvery = 1
    doFirst {
        require(javaLauncher.get().metadata.languageVersion.asInt() >= 21) {
            "The Android 17 Robolectric tests require JDK 21 or newer. Set Android Studio's Gradle JDK or JAVA_HOME accordingly."
        }
    }
    // Robolectric's Android 17 shared-memory interceptor accesses file-descriptor internals.
    jvmArgs("--add-exports=java.base/jdk.internal.access=ALL-UNNAMED", "--add-opens=java.base/java.io=ALL-UNNAMED")
}

dependencies {
    implementation(platform("com.google.firebase:firebase-bom:35.3.0"))
    implementation("com.google.firebase:firebase-crashlytics")
    implementation("com.google.firebase:firebase-messaging")
    implementation("com.squareup.okhttp3:okhttp:5.5.1")
    //noinspection GradleDependency
    implementation("com.android.billingclient:billing:9.2.1")
    implementation("com.vungle:vungle-ads:7.8.1")
    implementation("com.google.android.gms:play-services-ads-identifier:18.3.0")
    implementation("com.google.android.play:integrity:1.7.0")
    implementation("androidx.core:core:1.20.0")
    implementation("androidx.core:core-ktx:1.20.0")
    implementation("org.maplibre.gl:android-sdk-opengl:13.8.1")
    implementation("org.locationtech.jts:jts-core:1.20.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.18.1")
    testImplementation("com.squareup.okhttp3:mockwebserver:5.5.1")
    androidTestImplementation("androidx.test:core:1.7.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test:rules:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
}
).removeSuffix(".class").hashCode(),
                testShardCount
            ) == testShardIndex
        })
    }
    // Isolate Robolectric's legacy UI, native Canvas and SQLite backends on every host.
    // Sharing their native runtime can corrupt JNI bindings on Windows and Linux.
    forkEvery = 1
    doFirst {
        require(javaLauncher.get().metadata.languageVersion.asInt() >= 21) {
            "The Android 17 Robolectric tests require JDK 21 or newer. Set Android Studio's Gradle JDK or JAVA_HOME accordingly."
        }
    }
    // Robolectric's Android 17 shared-memory interceptor accesses file-descriptor internals.
    jvmArgs("--add-exports=java.base/jdk.internal.access=ALL-UNNAMED", "--add-opens=java.base/java.io=ALL-UNNAMED")
}

dependencies {
    implementation(platform("com.google.firebase:firebase-bom:35.3.0"))
    implementation("com.google.firebase:firebase-crashlytics")
    implementation("com.google.firebase:firebase-messaging")
    implementation("com.squareup.okhttp3:okhttp:5.5.1")
    //noinspection GradleDependency
    implementation("com.android.billingclient:billing:9.2.1")
    implementation("com.vungle:vungle-ads:7.8.1")
    implementation("com.google.android.gms:play-services-ads-identifier:18.3.0")
    implementation("com.google.android.play:integrity:1.7.0")
    implementation("androidx.core:core:1.20.0")
    implementation("androidx.core:core-ktx:1.20.0")
    implementation("org.maplibre.gl:android-sdk-opengl:13.8.1")
    implementation("org.locationtech.jts:jts-core:1.20.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.18.1")
    testImplementation("com.squareup.okhttp3:mockwebserver:5.5.1")
    androidTestImplementation("androidx.test:core:1.7.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test:rules:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
}
