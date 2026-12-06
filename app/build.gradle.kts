import org.gradle.api.tasks.testing.Test

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// One committed release version; no device-dependent version overrides.
val releaseVersion = groovy.json.JsonSlurper().parse(rootProject.file("release/version.json")) as Map<*, *>
val committedCode = (releaseVersion["versionCode"] as Number).toInt()
val committedName = releaseVersion["versionName"] as String
require(committedCode > 0 && committedName.matches(Regex("[0-9]+\\.[0-9]+\\.[0-9]+")))

// Shared hosted test APKs run only on x86_64 guests. Keep other variants universal.
val ciAbi = providers.gradleProperty("ciAbi").orNull
if (ciAbi != null) {
    require(ciAbi == "x86_64") { "The CI debug ABI must be x86_64" }
    require(listOf("BSC_BANK_INTEGRATION_CONFIG", "BSC_SIDELOAD_INTEGRATION_CONFIG",
        "BSC_DISTRIBUTION_KEYSTORE", "BSC_UPLOAD_KEYSTORE").none {
        providers.environmentVariable(it).isPresent
    }) { "The CI debug ABI profile requires an unconfigured build" }
}

// Configured task outputs must never be written to a local or remote build cache.
if (providers.environmentVariable("BSC_BANK_INTEGRATION_CONFIG").isPresent ||
    providers.environmentVariable("BSC_SIDELOAD_INTEGRATION_CONFIG").isPresent) {
    tasks.configureEach { outputs.doNotCacheIf("Configured build") { true } }
}

// Only explicitly supplied integration may enter a build; README documents
// the owner's personal sideload exception to independently issued credentials.
// The legacy src/main/assets/client-config.json is deliberately not a source set.
val bankIntegrationFile = providers.environmentVariable("BSC_BANK_INTEGRATION_CONFIG")
val bankIntegrationAssets = layout.buildDirectory.dir("generated/bankIntegrationAssets")
val prepareBankIntegration by tasks.registering {
    doNotTrackState("Integration credentials must be refreshed and never stored in the build cache")
    doLast {
        val directory = bankIntegrationAssets.get().asFile
        check(!directory.exists() || directory.deleteRecursively()) {
            "Cannot remove previously staged bank integration configuration"
        }
        check(directory.mkdirs()) { "Cannot create bank integration assets directory" }
        bankIntegrationFile.orNull?.let { supplied ->
            val input = file(supplied).canonicalFile
            require(!input.toPath().startsWith(rootProject.file("research").canonicalFile.toPath()) &&
                !input.toPath().startsWith(project.file("src").canonicalFile.toPath())) {
                "Use a bank-issued integration file outside research and app/src"
            }
            val configuration = try {
                groovy.json.JsonSlurper().parse(input) as? Map<*, *>
            } catch (_: Exception) {
                throw GradleException("Cannot read bank integration configuration")
            }
            require(configuration != null && configuration.keys == setOf("appId", "signingSecret") &&
                configuration.values.all { it is String && it.isNotBlank() }) {
                "Bank integration configuration requires only nonblank appId and signingSecret strings"
            }
            // Serialize only the validated fields, without echoing credentials to build output.
            directory.resolve("bank-integration.json").writeText(groovy.json.JsonOutput.toJson(configuration))
        }
    }
}

// Historical shared configuration is restricted to the experimental sideload variant.
val sideloadIntegrationFile = providers.environmentVariable("BSC_SIDELOAD_INTEGRATION_CONFIG")
val sideloadAssets = layout.buildDirectory.dir("generated/sideloadIntegrationAssets")
val prepareSideloadIntegration by tasks.registering {
    doNotTrackState("Private sideload configuration must never enter a build cache")
    doLast {
        val directory = sideloadAssets.get().asFile
        check(!directory.exists() || directory.deleteRecursively())
        check(directory.mkdirs())
        val supplied = sideloadIntegrationFile.orNull
            ?: throw GradleException("BSC_SIDELOAD_INTEGRATION_CONFIG is required for live sideload builds")
        val input = file(supplied).canonicalFile
        require(!input.toPath().startsWith(rootProject.projectDir.canonicalFile.toPath())) {
            "Sideload configuration must be outside the source checkout"
        }
        val configuration = try { groovy.json.JsonSlurper().parse(input) as? Map<*, *> }
            catch (_: Exception) { throw GradleException("Cannot read private sideload configuration") }
        require(configuration != null && configuration.keys == setOf("appId", "signingSecret") &&
            configuration.values.all { it is String && it.isNotBlank() }) {
            "Sideload configuration requires nonblank appId and signingSecret only"
        }
        directory.resolve("bank-integration.json").writeText(groovy.json.JsonOutput.toJson(configuration))
    }
}

android {
    namespace = "com.santacruz.modern"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.santacruz.modern"
        resourceConfigurations += listOf("es", "en", "de", "fr", "ru", "uk", "pt")
        minSdk = 26
        targetSdk = 36
        versionCode = committedCode
        versionName = committedName
        testInstrumentationRunner = if (providers.environmentVariable("BSC_VISUAL_INSTRUMENTATION").orNull == "1")
            "com.santacruz.modern.VisualCandidateRunner" else "androidx.test.runner.AndroidJUnitRunner"
    }

    providers.environmentVariable("BSC_TEST_KEYSTORE").orNull?.let { testStore ->
        signingConfigs.getByName("debug") {
            storeFile = file(testStore)
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    // Upload credentials belong in the environment, never source control or logs.
    val unsignedRelease = providers.environmentVariable("BSC_UNSIGNED_RELEASE").orNull == "1"
    val uploadStore = providers.environmentVariable("BSC_UPLOAD_KEYSTORE").orNull
    if (!unsignedRelease && !uploadStore.isNullOrBlank()) {
        signingConfigs.create("upload") {
            storeFile = file(uploadStore)
            storePassword = providers.environmentVariable("BSC_UPLOAD_STORE_PASSWORD").orNull
                ?: error("BSC_UPLOAD_STORE_PASSWORD is required")
            keyAlias = providers.environmentVariable("BSC_UPLOAD_KEY_ALIAS").orNull
                ?: error("BSC_UPLOAD_KEY_ALIAS is required")
            keyPassword = providers.environmentVariable("BSC_UPLOAD_KEY_PASSWORD").orNull
                ?: error("BSC_UPLOAD_KEY_PASSWORD is required")
        }
        buildTypes.getByName("release").signingConfig = signingConfigs.getByName("upload")
    }
    buildTypes.getByName("release").isDebuggable = false
    ciAbi?.let { buildTypes.getByName("debug").ndk.abiFilters += it }

    // Distribution signing is independent from Play upload signing.
    val distributionStore = providers.environmentVariable("BSC_DISTRIBUTION_KEYSTORE").orNull
    if (!distributionStore.isNullOrBlank()) {
        signingConfigs.create("distribution") {
            storeFile = file(distributionStore)
            storePassword = providers.environmentVariable("BSC_DISTRIBUTION_STORE_PASSWORD").get()
            keyAlias = "bsc-distribution"
            keyPassword = providers.environmentVariable("BSC_DISTRIBUTION_KEY_PASSWORD").get()
        }
    }
    buildTypes.create("demo") {
        initWith(buildTypes.getByName("release"))
        applicationIdSuffix = ".demo"
        isDebuggable = false
        signingConfig = signingConfigs.findByName("distribution")
        matchingFallbacks += listOf("release")
    }
    buildTypes.create("live") {
        initWith(buildTypes.getByName("release"))
        isDebuggable = false
        signingConfig = signingConfigs.findByName("distribution")
        matchingFallbacks += listOf("release")
    }
    sourceSets.getByName("main").assets.setSrcDirs(emptyList<String>())
    sourceSets.getByName("debug").assets.setSrcDirs(listOf(bankIntegrationAssets))
    sourceSets.getByName("release").assets.setSrcDirs(listOf(bankIntegrationAssets))
    sourceSets.getByName("live").assets.setSrcDirs(listOf(sideloadAssets))

    // Trusted release jobs compile only the emulator-guarded upgrade fixture.
    providers.environmentVariable("BSC_UPGRADE_TEST_SOURCES").orNull?.let { supplied ->
        val directory = file(supplied).canonicalFile
        val original = project.file("src/androidTest/java/com/santacruz/modern/UpgradeStateTest.kt")
        require(!directory.toPath().startsWith(rootProject.projectDir.canonicalFile.toPath()) &&
            directory.listFiles()?.map { it.name } == listOf("UpgradeStateTest.kt") &&
            directory.resolve("UpgradeStateTest.kt").readText() == original.readText()) {
            "Use the exact guarded upgrade test in a private temporary directory"
        }
        sourceSets.getByName("androidTest").java.setSrcDirs(listOf(directory))
        sourceSets.getByName("androidTest").assets.setSrcDirs(emptyList<String>())
    }

    // Every supported language must be usable offline, including app-bundle installs.
    bundle { language { enableSplit = false } }

    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
}

// Pure JVM ResourceText assertions read this catalog directly in TestText.kt.
tasks.withType<Test>().configureEach {
    maxParallelForks = providers.gradleProperty("unitTestForks").map(String::toInt).getOrElse(2)
    inputs.property("unitTestForks", maxParallelForks)
    inputs.file("src/main/res/values/strings.xml")
        .withPropertyName("spanishTestStrings")
        .withPathSensitivity(PathSensitivity.RELATIVE)
}

tasks.configureEach {
    if (name == "mergeDebugAssets" || name == "mergeReleaseAssets") dependsOn(prepareBankIntegration)
    if (name == "mergeLiveAssets") dependsOn(prepareSideloadIntegration)
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.01.00")
    implementation(composeBom)
    androidTestImplementation(composeBom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.print:print:1.1.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    // FragmentActivity must support Activity Result permission request codes.
    // Biometric 1.1.0 otherwise brings the incompatible Fragment 1.2.5.
    implementation("androidx.fragment:fragment:1.8.9")
    implementation("androidx.appcompat:appcompat:1.7.1")
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")
    implementation("com.google.android.gms:play-services-auth-api-phone:18.2.0")
    implementation("com.google.mlkit:translate:17.0.3")
    implementation("com.google.zxing:core:3.5.4")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    androidTestImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

providers.environmentVariable("BSC_UPGRADE_TEST_SOURCES").orNull?.let { supplied ->
    kotlin.sourceSets.getByName("androidTest").kotlin.setSrcDirs(listOf(file(supplied)))
}
