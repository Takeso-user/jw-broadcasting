import com.github.triplet.gradle.androidpublisher.ReleaseStatus
import com.github.triplet.gradle.androidpublisher.ResolutionStrategy
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Base64
import java.util.Date
import java.util.Locale
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.github.triplet.play")
}

// ==============================================================================
// 1. Управление версионированием приложения (version.properties)
// ==============================================================================
val versionPropsFile = rootProject.file("version.properties")

fun loadVersionProps(): Properties {
    val props = Properties()
    if (versionPropsFile.exists()) {
        FileInputStream(versionPropsFile).use { props.load(it) }
    } else {
        props.setProperty("VERSION_MAJOR", "1")
        props.setProperty("VERSION_MINOR", "0")
        props.setProperty("VERSION_PATCH", "0")
        props.setProperty("VERSION_CODE", "1")
        props.setProperty("RELEASE_DATE", "2026-12-16")
    }
    return props
}

fun saveVersionProps(props: Properties) {
    FileOutputStream(versionPropsFile).use { out ->
        props.store(out, "Auto-updated by Gradle JW Video build script")
    }
}

val taskNames = gradle.startParameter.taskNames
val bumpProp = project.findProperty("bump")?.toString()?.lowercase()?.trim()

val shouldBumpMajor = bumpProp == "major" || taskNames.any { it.endsWith("bumpVersionMajor") }
val shouldBumpMinor = bumpProp == "minor" || taskNames.any { it.endsWith("bumpVersionMinor") }
val shouldBumpPatch = bumpProp == "patch" || taskNames.any {
    it.endsWith("bumpVersionPatch") || it.endsWith("publishReleaseWithBump")
}

val versionProps = loadVersionProps()

var currentMajor = versionProps.getProperty("VERSION_MAJOR", "1").toIntOrNull() ?: 1
var currentMinor = versionProps.getProperty("VERSION_MINOR", "0").toIntOrNull() ?: 0
var currentPatch = versionProps.getProperty("VERSION_PATCH", "0").toIntOrNull() ?: 0
var currentCode = versionProps.getProperty("VERSION_CODE", "1").toIntOrNull() ?: 1

if (shouldBumpMajor) {
    currentMajor += 1
    currentMinor = 0
    currentPatch = 0
    currentCode += 1
    val todayDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    versionProps.setProperty("VERSION_MAJOR", currentMajor.toString())
    versionProps.setProperty("VERSION_MINOR", currentMinor.toString())
    versionProps.setProperty("VERSION_PATCH", currentPatch.toString())
    versionProps.setProperty("VERSION_CODE", currentCode.toString())
    versionProps.setProperty("RELEASE_DATE", todayDate)
    saveVersionProps(versionProps)
    println("━━━ [Gradle] Инкремент Major версии: $currentMajor.$currentMinor.$currentPatch (code $currentCode) ━━━")
} else if (shouldBumpMinor) {
    currentMinor += 1
    currentPatch = 0
    currentCode += 1
    val todayDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    versionProps.setProperty("VERSION_MINOR", currentMinor.toString())
    versionProps.setProperty("VERSION_PATCH", currentPatch.toString())
    versionProps.setProperty("VERSION_CODE", currentCode.toString())
    versionProps.setProperty("RELEASE_DATE", todayDate)
    saveVersionProps(versionProps)
    println("━━━ [Gradle] Инкремент Minor версии: $currentMajor.$currentMinor.$currentPatch (code $currentCode) ━━━")
} else if (shouldBumpPatch) {
    currentPatch += 1
    currentCode += 1
    val todayDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    versionProps.setProperty("VERSION_PATCH", currentPatch.toString())
    versionProps.setProperty("VERSION_CODE", currentCode.toString())
    versionProps.setProperty("RELEASE_DATE", todayDate)
    saveVersionProps(versionProps)
    println("━━━ [Gradle] Инкремент Patch версии: $currentMajor.$currentMinor.$currentPatch (code $currentCode) ━━━")
}

// Позволяет переопределить версию из CLI:
// ./gradlew bundleRelease -PversionName=1.2.0 -PversionCode=10
val resolvedVersionCode = project.findProperty("versionCode")?.toString()?.toIntOrNull() ?: currentCode
val resolvedVersionName = project.findProperty("versionName")?.toString() ?: "$currentMajor.$currentMinor.$currentPatch"
val resolvedReleaseDate = project.findProperty("releaseDate")?.toString()
    ?: versionProps.getProperty("RELEASE_DATE")
    ?: SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

// ==============================================================================
// 2. Разрешение секретов подписи и Google Play Service Account (ENV -> локально -> Keychain)
// ==============================================================================
val isMacOs = System.getProperty("os.name", "").lowercase(Locale.US).contains("mac")
val keychainServices = listOf("pl.sergiuszmalcew.jwvideo", "pl.sergiuszmalcew.biblereader")

fun readKeychainSecret(services: List<String>, account: String): String? {
    if (!isMacOs) return null
    for (svc in services) {
        try {
            val execOut = providers.exec {
                commandLine("security", "find-generic-password", "-s", svc, "-a", account, "-w")
                isIgnoreExitValue = true
            }
            if (execOut.result.get().exitValue == 0) {
                val value = execOut.standardOutput.asText.get().trim()
                if (value.isNotBlank()) return value
            }
        } catch (_: Exception) {
            // Ignore Keychain lookup errors when running headless/non-interactive
        }
    }
    return null
}

fun decodeKeychainFile(services: List<String>, account: String, prefix: String, suffix: String): File? {
    val b64 = readKeychainSecret(services, account) ?: return null
    return try {
        val bytes = Base64.getDecoder().decode(b64.replace("\\s+".toRegex(), ""))
        val tmp = File.createTempFile(prefix, suffix)
        tmp.writeBytes(bytes)
        tmp.setReadable(false, false)
        tmp.setReadable(true, true)
        tmp.setWritable(false, false)
        tmp.setWritable(true, true)
        tmp.deleteOnExit()
        tmp
    } catch (_: Exception) {
        null
    }
}

val needsPlayApi = taskNames.any {
    it.contains("play", ignoreCase = true) ||
        it.contains("publish", ignoreCase = true) ||
        it.contains("promote", ignoreCase = true) ||
        it.contains("bootstrap", ignoreCase = true) ||
        it.contains("listing", ignoreCase = true)
}
val needsReleaseSigning = taskNames.any {
    it.contains("release", ignoreCase = true) ||
        it.contains("publish", ignoreCase = true) ||
        it.contains("bundle", ignoreCase = true)
}

val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply {
    if (keystorePropsFile.exists()) {
        FileInputStream(keystorePropsFile).use { load(it) }
    }
}

fun signingProp(propKey: String, primaryEnv: String, secondaryEnv: String): String? {
    return System.getenv(primaryEnv)?.takeIf { it.isNotBlank() }
        ?: System.getenv(secondaryEnv)?.takeIf { it.isNotBlank() }
        ?: keystoreProps.getProperty(propKey)?.takeIf { it.isNotBlank() }
}

val envOrPropStoreFile: File? = System.getenv("ANDROID_KEYSTORE_PATH")
    ?.takeIf { it.isNotBlank() }
    ?.let { File(it) }
    ?: System.getenv("JW_KEYSTORE_PATH")
        ?.takeIf { it.isNotBlank() }
        ?.let { rootProject.file(it) }
    ?: keystoreProps.getProperty("storeFile")
        ?.takeIf { it.isNotBlank() }
        ?.let { rootProject.file(it) }

val releaseStoreFile: File? = when {
    envOrPropStoreFile != null && envOrPropStoreFile.exists() -> envOrPropStoreFile
    needsReleaseSigning -> decodeKeychainFile(
        listOf("pl.sergiuszmalcew.jwvideo"),
        "ANDROID_UPLOAD_KEYSTORE_B64",
        "jwvideo-upload-",
        ".jks"
    )
    else -> envOrPropStoreFile
}

val releaseStorePassword = signingProp("storePassword", "ANDROID_KEYSTORE_PASSWORD", "JW_KEYSTORE_PASSWORD")
    ?: if (needsReleaseSigning) readKeychainSecret(listOf("pl.sergiuszmalcew.jwvideo"), "ANDROID_KEYSTORE_PASSWORD") else null
val releaseKeyAlias = signingProp("keyAlias", "ANDROID_KEY_ALIAS", "JW_KEY_ALIAS")
    ?: if (needsReleaseSigning) readKeychainSecret(listOf("pl.sergiuszmalcew.jwvideo"), "ANDROID_KEY_ALIAS") else null
val releaseKeyPassword = signingProp("keyPassword", "ANDROID_KEY_PASSWORD", "JW_KEY_PASSWORD")
    ?: if (needsReleaseSigning) readKeychainSecret(listOf("pl.sergiuszmalcew.jwvideo"), "ANDROID_KEY_PASSWORD") else null

val hasReleaseSigning = releaseStoreFile != null &&
    releaseStoreFile.exists() &&
    !releaseStorePassword.isNullOrBlank() &&
    !releaseKeyAlias.isNullOrBlank() &&
    !releaseKeyPassword.isNullOrBlank()

fun resolvePlayServiceAccountFile(): File? {
    val envFile = System.getenv("GOOGLE_PLAY_JSON_PATH")
        ?.takeIf { it.isNotBlank() }
        ?.let { File(it) }
        ?.takeIf { it.exists() }
    if (envFile != null) return envFile

    val localCandidates = listOf(
        rootProject.file("keystore/play-service-account.json"),
        rootProject.file("play-service-account.json"),
        rootProject.file("keystore/gen-lang-client-0868006898-56d0fc5109ef.json")
    )
    localCandidates.firstOrNull { it.exists() }?.let { return it }

    if (needsPlayApi) {
        return decodeKeychainFile(
            keychainServices,
            "GOOGLE_PLAY_SERVICE_ACCOUNT_B64",
            "jwvideo-play-",
            ".json"
        )
    }
    return null
}

val playServiceAccountFile = resolvePlayServiceAccountFile()

android {
    namespace = "pl.sergiuszmalcew.jwvideo"
    compileSdk = 37

    defaultConfig {
        applicationId = "pl.sergiuszmalcew.jwvideo"
        minSdk = 24
        targetSdk = 36
        versionCode = resolvedVersionCode
        versionName = resolvedVersionName
        buildConfigField("String", "BUILD_DATE", "\"$resolvedReleaseDate\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    if (hasReleaseSigning) {
        signingConfigs {
            create("release") {
                storeFile = releaseStoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            ndk {
                debugSymbolLevel = "FULL"
            }
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.19.1")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.11.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.0")

    implementation("androidx.compose.ui:ui:1.12.1")
    implementation("androidx.compose.foundation:foundation:1.12.1")
    implementation("androidx.compose.material3:material3:1.4.0")

    implementation("androidx.media3:media3-exoplayer:1.11.1")
    implementation("androidx.media3:media3-session:1.11.1")
    implementation("androidx.media3:media3-common:1.11.1")

    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.mediarouter:mediarouter:1.7.0")
    implementation("com.google.android.gms:play-services-cast-framework:22.0.0")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    implementation("com.google.code.gson:gson:2.14.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")

    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4:1.12.1")
    debugImplementation("androidx.compose.ui:ui-test-manifest:1.12.1")
}

// ==============================================================================
// 3. Конфигурация Triple-T Play Publisher Plugin (Google Play Console)
// ==============================================================================
val selectedTrack = project.findProperty("play.track")?.toString()
    ?: project.findProperty("track")?.toString()
    ?: "alpha"
val explicitPromoteTrack = project.findProperty("promoteTrack")?.toString()?.takeIf { it.isNotBlank() }

val isPlayPublishTask = taskNames.any {
    it.contains("publish", ignoreCase = true) ||
        it.contains("promote", ignoreCase = true) ||
        it.contains("bootstrap", ignoreCase = true)
}

play {
    if (playServiceAccountFile != null && playServiceAccountFile.exists()) {
        serviceAccountCredentials.set(playServiceAccountFile)
    }
    defaultToAppBundles.set(true)
    track.set(selectedTrack)
    fromTrack.set(selectedTrack)
    promoteTrack.set(explicitPromoteTrack ?: "beta")
    val desiredStatus = when (project.findProperty("releaseStatus")?.toString()?.lowercase()?.trim()) {
        "draft" -> ReleaseStatus.DRAFT
        "inprogress", "in_progress" -> ReleaseStatus.IN_PROGRESS
        "halted" -> ReleaseStatus.HALTED
        else -> ReleaseStatus.COMPLETED
    }
    releaseStatus.set(desiredStatus)
    resolutionStrategy.set(if (isPlayPublishTask) ResolutionStrategy.AUTO else ResolutionStrategy.IGNORE)
}

// ==============================================================================
// 4. Gradle-таски для управления версиями (Gradle Tasks -> versioning)
// ==============================================================================
tasks.register("printVersion") {
    notCompatibleWithConfigurationCache("Ad-hoc console print task")
    group = "versioning"
    description = "Выводит текущую версию приложения из version.properties"
    val verName = resolvedVersionName
    val verCode = resolvedVersionCode
    val relDate = resolvedReleaseDate
    doLast {
        println("\n━━━ Текущая версия JW Video: $verName (versionCode: $verCode, date: $relDate) ━━━\n")
    }
}

tasks.register("bumpVersionPatch") {
    notCompatibleWithConfigurationCache("Mutates version.properties")
    group = "versioning"
    description = "Инкрементирует Patch-версию (1.0.X -> 1.0.X+1) и versionCode в version.properties"
    val verName = resolvedVersionName
    val verCode = resolvedVersionCode
    doLast {
        println("✓ Patch-версия обновлена: $verName (versionCode: $verCode)")
    }
}

tasks.register("bumpVersionMinor") {
    notCompatibleWithConfigurationCache("Mutates version.properties")
    group = "versioning"
    description = "Инкрементирует Minor-версию (1.X.0 -> 1.X+1.0) и versionCode в version.properties"
    val verName = resolvedVersionName
    val verCode = resolvedVersionCode
    doLast {
        println("✓ Minor-версия обновлена: $verName (versionCode: $verCode)")
    }
}

tasks.register("bumpVersionMajor") {
    notCompatibleWithConfigurationCache("Mutates version.properties")
    group = "versioning"
    description = "Инкрементирует Major-версию (X.0.0 -> X+1.0.0) и versionCode в version.properties"
    val verName = resolvedVersionName
    val verCode = resolvedVersionCode
    doLast {
        println("✓ Major-версия обновлена: $verName (versionCode: $verCode)")
    }
}

// ==============================================================================
// 5. Gradle-таски публикации, release notes, dist/ и playStatus
// ==============================================================================
val copyReleaseBundleToDist = tasks.register("copyReleaseBundleToDist") {
    notCompatibleWithConfigurationCache("Copies release artifact into dist/")
    group = "publishing"
    description = "Копирует собранный AAB бандл в папку dist/JWVideo-release.aab"
    val bundleFile = layout.buildDirectory.file("outputs/bundle/release/app-release.aab")
    val destDir = layout.projectDirectory.dir("../dist")
    inputs.file(bundleFile)
    outputs.file(destDir.file("JWVideo-release.aab"))

    doLast {
        val src = bundleFile.get().asFile
        val dst = destDir.file("JWVideo-release.aab").asFile
        if (src.exists()) {
            dst.parentFile?.mkdirs()
            src.copyTo(dst, overwrite = true)
            println("✓ Готовый бандл скопирован в: ${dst.absolutePath} (${dst.length() / (1024 * 1024)} MB)")
        }
    }
}

tasks.matching { it.name == "bundleRelease" || it.name == "publishReleaseBundle" }.configureEach {
    finalizedBy(copyReleaseBundleToDist)
}

tasks.matching { it.name == "promoteReleaseArtifact" }.configureEach {
    mustRunAfter("publishReleaseBundle")
}

val generateReleaseNotes = tasks.register<Exec>("generateReleaseNotes") {
    group = "publishing"
    description = "Экспортирует release notes из chromecast/CHANGELOG.txt в Google Play (до 500 символов)"
    val scriptFile = rootProject.file("../scripts/generate_changelog.py")
    val changelogSource = rootProject.file("CHANGELOG.txt")
    val notesDir = project.file("src/main/play/release-notes")
    inputs.file(changelogSource)
    outputs.dir(notesDir)
    onlyIf { scriptFile.exists() }
    commandLine(
        "python3",
        scriptFile.absolutePath,
        "--platform", "chromecast",
        "--source-file", changelogSource.absolutePath,
        "--max-chars", "500",
        "--write-play-notes", notesDir.absolutePath
    )
}

tasks.matching { it.name == "generateReleasePlayResources" }.configureEach {
    dependsOn(generateReleaseNotes)
}

tasks.matching { it.name == "publishReleaseBundle" || it.name == "promoteReleaseArtifact" }.configureEach {
    mustRunAfter(generateReleaseNotes)
}

// Автоматически создаём и пушим git-тег chromecast-<versionName> после успешной загрузки в Google Play.
// Отключить можно флагом -PnoTag=true (или --no-tag в upload_GPConsole.sh).
val tagReleaseScriptPath = rootProject.file("../scripts/tag_release.sh").absolutePath
val skipReleaseTag = project.hasProperty("noTag") &&
    project.findProperty("noTag")?.toString()?.lowercase() !in listOf("false", "0")

tasks.matching { it.name == "publishReleaseBundle" }.configureEach {
    val scriptPath = tagReleaseScriptPath
    val verName = resolvedVersionName
    val verCode = resolvedVersionCode.toString()
    val shouldSkip = skipReleaseTag
    doLast {
        if (!shouldSkip && File(scriptPath).exists()) {
            val process = ProcessBuilder(
                "bash", scriptPath,
                "--platform", "chromecast",
                "--version", verName,
                "--build", verCode
            ).inheritIO().start()
            val exitCode = process.waitFor()
            if (exitCode != 0) {
                println("⚠️ Git-тегирование завершилось с кодом $exitCode (публикация в Google Play прошла успешно).")
            }
        }
    }
}

tasks.register("publishReleaseWithBump") {
    notCompatibleWithConfigurationCache("Ad-hoc publishing orchestration task")
    group = "publishing"
    description = "Полный цикл: инкремент версии, экспорт ченджлога, сборка AAB, публикация в Google Play Console и сохранение в dist/"
    dependsOn(generateReleaseNotes, "publishReleaseBundle")
    if (explicitPromoteTrack != null) {
        dependsOn("promoteReleaseArtifact")
    }
    finalizedBy(copyReleaseBundleToDist)
    val verName = resolvedVersionName
    val verCode = resolvedVersionCode
    val selTrack = selectedTrack
    val promTrack = explicitPromoteTrack
    doLast {
        println("\n================================================================")
        println("✓ Релиз $verName ($verCode) успешно опубликован в Google Play Console!")
        println("  • Пакет: pl.sergiuszmalcew.jwvideo")
        println("  • Трек:  $selTrack")
        if (promTrack != null) {
            println("  • Продвижение: $selTrack -> $promTrack")
        }
        println("================================================================\n")
    }
}

tasks.register("playStatus") {
    notCompatibleWithConfigurationCache("Ad-hoc console status query task")
    group = "publishing"
    description = "Проверяет и выводит статус треков и релизов JW Video в Google Play Console через API"
    val playKeyPath = playServiceAccountFile?.absolutePath
    val verName = resolvedVersionName
    val verCode = resolvedVersionCode
    doLast {
        println("==========================================")
        println("🚀 JW Video Google Play Live Status Dashboard")
        println("==========================================")

        val keyFile = playKeyPath?.let { File(it) }
        if (keyFile == null || !keyFile.exists()) {
            println("\n❌ Не найден JSON-ключ сервисного аккаунта Google Play.")
            println("   Выполните ./scripts/secrets.sh import-local или задайте GOOGLE_PLAY_JSON_PATH.")
            println("==========================================")
            return@doLast
        }

        val packageName = "pl.sergiuszmalcew.jwvideo"
        val credentials = com.google.auth.oauth2.GoogleCredentials.fromStream(keyFile.inputStream())
            .createScoped(listOf("https://www.googleapis.com/auth/androidpublisher"))
        val requestInitializer = com.google.auth.http.HttpCredentialsAdapter(credentials)

        val publisher = com.google.api.services.androidpublisher.AndroidPublisher.Builder(
            com.google.api.client.http.javanet.NetHttpTransport(),
            com.google.api.client.json.gson.GsonFactory.getDefaultInstance(),
            requestInitializer
        ).setApplicationName("JW Video").build()

        val edit = publisher.edits().insert(packageName, null).execute()
        val editId = edit.id

        try {
            val tracks = publisher.edits().tracks().list(packageName, editId).execute().tracks ?: emptyList()
            val bundles = publisher.edits().bundles().list(packageName, editId).execute().bundles ?: emptyList()

            println("\n📺 [Google Play Store - $packageName]")
            println("  ✓ Package Name:     $packageName")
            println("  ✓ Total Bundles:    ${bundles.size} загружено")
            if (bundles.isNotEmpty()) {
                val latest = bundles.last()
                println("  ✓ Latest AAB Code:  ${latest.versionCode} (SHA-1: ${latest.sha1.take(10)}...)")
            }

            println("\n  📱 [Состояние треков тестирования]:")
            val trackOrder = listOf("alpha", "internal", "beta", "production")
            val sortedTracks = tracks.sortedWith(compareBy({
                val idx = trackOrder.indexOf(it.track)
                if (idx != -1) idx else 99
            }, { it.track }))

            for (t in sortedTracks) {
                val rels = t.releases ?: emptyList()
                if (rels.isEmpty()) {
                    println("    • Трек [${t.track}]: пуст (нет активных релизов)")
                } else {
                    println("    • Трек [${t.track}]:")
                    for (r in rels) {
                        val codes = r.versionCodes?.joinToString(", ") ?: "нет кодов"
                        val fraction = if (r.userFraction != null) " (раскатка: ${(r.userFraction * 100).toInt()}%)" else ""
                        val statusText = when (r.status) {
                            "completed" -> "completed (✅ Выпуск подтвержден / Live в треке)"
                            "draft" -> "draft (📝 Черновик)"
                            "inProgress" -> "inProgress (⏳ Поэтапное развертывание)"
                            "halted" -> "halted (⏸ Остановлен)"
                            else -> r.status ?: "unknown"
                        }
                        println("        - Выпуск \"${r.name ?: "без названия"}\" (versionCode: $codes)$fraction")
                        println("          Статус: $statusText")
                    }
                }
            }

            val alphaRelease = tracks.firstOrNull { it.track == "alpha" }?.releases?.firstOrNull()
            val internalRelease = tracks.firstOrNull { it.track == "internal" }?.releases?.firstOrNull()
            println("\n  ℹ️  [Анализ статуса консоли Google Play]:")
            if (alphaRelease != null) {
                val code = alphaRelease.versionCodes?.firstOrNull() ?: "?"
                println("     Бандл с кодом $code (${alphaRelease.name}) зарегистрирован в треке [alpha].")
            }
            if (internalRelease != null) {
                val code = internalRelease.versionCodes?.firstOrNull() ?: "?"
                println("     Бандл с кодом $code (${internalRelease.name}) зарегистрирован в треке [internal].")
            }
            println("     Текущая локальная версия: $verName (versionCode: $verCode)")
            println("     Если в Google Play Console отображается «Изменения на проверке» или")
            println("     «У вас есть изменения, готовые к отправке на проверку» — проверьте раздел «Обзор публикации».")
            println("     Ссылка на приглашение тестеров: https://play.google.com/apps/testing/$packageName")
        } finally {
            try {
                publisher.edits().delete(packageName, editId).execute()
            } catch (_: Exception) {
                // Ignore cleanup error
            }
        }
        println("\n==========================================")
    }
}

tasks.register<Exec>("runTvEmulator") {
    notCompatibleWithConfigurationCache("Launches external Android TV emulator script")
    group = "application"
    description = "Собирает debug APK, запускает Google TV / Android TV эмулятор и открывает JW Video"
    workingDir = rootProject.projectDir
    commandLine("bash", rootProject.file("scripts/run_tv_emulator.sh").absolutePath)
}

tasks.register<Exec>("runPhoneEmulator") {
    notCompatibleWithConfigurationCache("Launches external Android phone emulator script")
    group = "application"
    description = "Собирает debug APK, запускает Android-эмулятор смартфона и открывает JW Video"
    workingDir = rootProject.projectDir
    commandLine("bash", rootProject.file("scripts/run_emulator.sh").absolutePath, "phone")
}

tasks.register<Exec>("runTabletEmulator") {
    notCompatibleWithConfigurationCache("Launches external Android tablet emulator script")
    group = "application"
    description = "Собирает debug APK, запускает Android-эмулятор планшета и открывает JW Video"
    workingDir = rootProject.projectDir
    commandLine("bash", rootProject.file("scripts/run_emulator.sh").absolutePath, "tablet")
}

tasks.register<Exec>("runPhysicalDevice") {
    notCompatibleWithConfigurationCache("Launches external physical Android device runner script")
    group = "application"
    description = "Собирает debug APK, устанавливает и запускает JW Video на подключённом физическом устройстве"
    workingDir = rootProject.projectDir
    commandLine("bash", rootProject.file("scripts/run_device.sh").absolutePath)
}

tasks.register<Exec>("capturePhoneScreenshots") {
    notCompatibleWithConfigurationCache("Captures phone screenshots from running emulator")
    group = "publishing"
    description = "Снимает 4 скриншота со смартфон-эмулятора и синхронизирует их в app/src/main/play/listings/"
    workingDir = rootProject.projectDir
    commandLine("bash", rootProject.file("scripts/capture_screenshots.sh").absolutePath)
}
