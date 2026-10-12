# Mindful Android — Plan 1 of 3: Foundation and Core Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A building Android project with all non-UI logic implemented and unit-tested: prayer times and the Maghrib-to-Maghrib day, recurrence, task placement, smart quick-add parsing, categories, habit and stats maths, the Room database, settings storage, and backup export/import.

**Architecture:** A single-module Kotlin app. `prayer/` and `planner/` are pure Kotlin (no Android UI), tested on the JVM. `data/` wraps Room, DataStore and backup, tested with Robolectric. Plans 2 (UI) and 3 (notifications, backup UI, release) build on the interfaces this plan produces.

**Tech Stack:** Kotlin 2.4.21 · AGP 9.4.1 (built-in Kotlin) · Gradle 9.8.1 · Compose BOM 2026.09.00 · Hilt 2.60.1 · KSP 2.3.12 · Room 2.8.5 · DataStore 1.2.1 · kotlinx-serialization 1.11.0 · adhan 1.2.1 · JUnit 4 + Truth + Robolectric 4.17.

**Spec:** `docs/superpowers/specs/2026-10-12-mindful-android-design.md`

## Plan series

| Plan | Delivers |
|---|---|
| **1 — Foundation and core (this file)** | Project scaffold and all tested logic/data layers |
| 2 — Screens | Theme and tokens, navigation shell, Today (dial, list, gestures), Quick add with inline highlighting, entry editor, Habits, Stats, Books, Settings (incl. location) |
| 3 — Notifications, backup, release | Exact-alarm scheduler and receivers, notification actions, Auto Backup rules, SAF export/import UI, permissions card, signed release APK and install |

Plans 2 and 3 are written after this plan is executed, so they can reference real code.

## Global Constraints

- Package/namespace `so.mindful`; applicationId `so.mindful.app`.
- minSdk 26, compileSdk 37, targetSdk 37; Java/Kotlin JVM target 17.
- AGP 9 built-in Kotlin: do **not** apply `org.jetbrains.kotlin.android`.
- Offline only: the manifest declares no `INTERNET` permission.
- Islamic day key: a `LocalDate` D means the period [Maghrib of D−1, Maghrib of D).
- Prayer order within a day: Maghrib, Isha, Fajr, Dhuhr, Asr. Sunrise is never a task anchor and never notifies.
- Task placement constants: first task = prayer + 20 min; each next = previous end + 10 min. Fixed, not configurable.
- Default task duration 30 min; default category fallback SPIRITUAL.
- Instants are persisted and serialised as epoch **milliseconds**; dates as ISO `yyyy-MM-dd` strings.
- Room: `exportSchema = true`, schemas in `app/schemas/`; destructive migration is never enabled.
- Strings for English and Uzbek (Latin). Uzbek apostrophe variants `ʻ ʼ ’ ‘ \`` are treated as `'` when matching text.
- Run every Gradle command with `export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"` set (Android Studio's bundled JDK; no other Java is installed).
- Commit messages end with the line `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.

## Review Focus

1. **After midnight, before Fajr** (e.g. 00:30): must belong to the same Islamic day as the previous evening. Covered by `dayOfAfterMidnightIsSameKey` in Task 2.
2. **DST transition day** (user travels to Europe/London on 2026-10-25): fixed-time tasks keep their wall-clock time. Covered by `fixedTaskKeepsWallClockOnDstDay` in Task 4.
3. **Monthly on the 31st** in 30-day months and February: falls on the month's last day, never skipped. Covered by `monthlyDateClampsToLastDayOfShortMonth` in Task 3.
4. **Quick add with only tokens** ("after isha 20 min"): must not create an untitled task. Covered by `blankTitleYieldsNoDraft` in Task 7.
5. **Corrupt, truncated or newer-version backup file**: rejected, with existing data untouched. Covered by `rejectsTruncatedNewerAndInconsistentFiles` in Task 12.

---

## File structure

```
settings.gradle.kts, build.gradle.kts, gradle.properties, gradle/libs.versions.toml
app/build.gradle.kts, app/proguard-rules.pro
app/src/main/AndroidManifest.xml
app/src/main/res/values{,-uz}/strings.xml, values/themes.xml
app/src/main/resources/category_keywords.json          (copied from docs/reference)
app/src/main/java/so/mindful/
  MindfulApp.kt, MainActivity.kt
  util/Serializers.kt, util/MindfulJson.kt
  prayer/Prayer.kt, PrayerSettings.kt, PrayerTimesSource.kt,
         AdhanPrayerTimesSource.kt, DaySchedule.kt, Hijri.kt
  planner/RecurrenceRule.kt, Model.kt, DayPlanner.kt,
          CategoryClassifier.kt, HabitStats.kt, StatsCalculator.kt
  planner/parse/SmartAddParser.kt, QuickAddResolver.kt
  data/db/Entities.kt, Converters.kt, Daos.kt, MindfulDatabase.kt, Mappers.kt
  data/PlannerRepository.kt, BookRepository.kt
  data/settings/AppSettings.kt, SettingsRepository.kt
  data/backup/BackupManager.kt
  di/DataModule.kt
app/src/test/java/so/mindful/... (mirrors the above)
app/src/test/resources/robolectric.properties
```

---

### Task 1: Project scaffold

**Files:**
- Create: `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`, `local.properties` (not committed)
- Create: `app/build.gradle.kts`, `app/proguard-rules.pro`
- Create: `app/src/main/AndroidManifest.xml`, `app/src/main/res/values/strings.xml`, `app/src/main/res/values-uz/strings.xml`, `app/src/main/res/values/themes.xml`
- Create: `app/src/main/java/so/mindful/MindfulApp.kt`, `app/src/main/java/so/mindful/MainActivity.kt`
- Create: `app/src/test/resources/robolectric.properties`
- Generate: Gradle wrapper (`gradlew`, `gradlew.bat`, `gradle/wrapper/*`)

**Interfaces:**
- Produces: a compiling app module with Hilt (`@HiltAndroidApp MindfulApp`, `@AndroidEntryPoint MainActivity`), the version catalog aliases used by every later task, and `./gradlew testDebugUnitTest` working.

- [ ] **Step 1: Confirm the Android SDK is installed**

Run: `ls ~/Library/Android/sdk/platforms ~/Library/Android/sdk/platform-tools`
Expected: lists an `android-37` platform and `adb`. If the directory is missing, stop: the Android Studio setup wizard has not finished.

- [ ] **Step 2: Write `local.properties`**

```properties
sdk.dir=/Users/bahriddin/Library/Android/sdk
```

- [ ] **Step 3: Write `settings.gradle.kts`**

```kotlin
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "Mindful"
include(":app")
```

- [ ] **Step 4: Write `gradle/libs.versions.toml`**

```toml
[versions]
agp = "9.4.1"
kotlin = "2.4.21"
ksp = "2.3.12"
hilt = "2.60.1"
composeBom = "2026.09.00"
activityCompose = "1.13.0"
lifecycle = "2.11.0"
navigation = "2.10.2"
hiltNavigationCompose = "1.4.0"
coreKtx = "1.19.1"
appcompat = "1.8.0"
room = "2.8.5"
datastore = "1.2.1"
coroutines = "1.11.0"
serialization = "1.11.0"
adhan = "1.2.1"
junit = "4.13.2"
truth = "1.4.5"
turbine = "1.2.1"
robolectric = "4.17"
androidxTestCore = "1.7.0"
androidxTestExtJunit = "1.3.0"

[libraries]
androidx-core-ktx = { module = "androidx.core:core-ktx", version.ref = "coreKtx" }
androidx-appcompat = { module = "androidx.appcompat:appcompat", version.ref = "appcompat" }
androidx-activity-compose = { module = "androidx.activity:activity-compose", version.ref = "activityCompose" }
androidx-lifecycle-runtime-compose = { module = "androidx.lifecycle:lifecycle-runtime-compose", version.ref = "lifecycle" }
androidx-lifecycle-viewmodel-compose = { module = "androidx.lifecycle:lifecycle-viewmodel-compose", version.ref = "lifecycle" }
androidx-navigation-compose = { module = "androidx.navigation:navigation-compose", version.ref = "navigation" }
androidx-hilt-navigation-compose = { module = "androidx.hilt:hilt-navigation-compose", version.ref = "hiltNavigationCompose" }
compose-bom = { module = "androidx.compose:compose-bom", version.ref = "composeBom" }
compose-ui = { module = "androidx.compose.ui:ui" }
compose-ui-graphics = { module = "androidx.compose.ui:ui-graphics" }
compose-ui-tooling = { module = "androidx.compose.ui:ui-tooling" }
compose-ui-tooling-preview = { module = "androidx.compose.ui:ui-tooling-preview" }
compose-material3 = { module = "androidx.compose.material3:material3" }
hilt-android = { module = "com.google.dagger:hilt-android", version.ref = "hilt" }
hilt-compiler = { module = "com.google.dagger:hilt-compiler", version.ref = "hilt" }
room-runtime = { module = "androidx.room:room-runtime", version.ref = "room" }
room-ktx = { module = "androidx.room:room-ktx", version.ref = "room" }
room-compiler = { module = "androidx.room:room-compiler", version.ref = "room" }
room-testing = { module = "androidx.room:room-testing", version.ref = "room" }
datastore-preferences = { module = "androidx.datastore:datastore-preferences", version.ref = "datastore" }
kotlinx-coroutines-android = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-android", version.ref = "coroutines" }
kotlinx-coroutines-test = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-test", version.ref = "coroutines" }
kotlinx-serialization-json = { module = "org.jetbrains.kotlinx:kotlinx-serialization-json", version.ref = "serialization" }
adhan = { module = "com.batoulapps.adhan:adhan", version.ref = "adhan" }
junit = { module = "junit:junit", version.ref = "junit" }
truth = { module = "com.google.truth:truth", version.ref = "truth" }
turbine = { module = "app.cash.turbine:turbine", version.ref = "turbine" }
robolectric = { module = "org.robolectric:robolectric", version.ref = "robolectric" }
androidx-test-core = { module = "androidx.test:core", version.ref = "androidxTestCore" }
androidx-test-ext-junit = { module = "androidx.test.ext:junit", version.ref = "androidxTestExtJunit" }

[plugins]
android-application = { id = "com.android.application", version.ref = "agp" }
kotlin-compose = { id = "org.jetbrains.kotlin.plugin.compose", version.ref = "kotlin" }
kotlin-serialization = { id = "org.jetbrains.kotlin.plugin.serialization", version.ref = "kotlin" }
ksp = { id = "com.google.devtools.ksp", version.ref = "ksp" }
hilt = { id = "com.google.dagger.hilt.android", version.ref = "hilt" }
room = { id = "androidx.room", version.ref = "room" }
```

- [ ] **Step 5: Write root `build.gradle.kts` and `gradle.properties`**

```kotlin
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.room) apply false
}
```

```properties
org.gradle.jvmargs=-Xmx4g -Dfile.encoding=UTF-8
org.gradle.configuration-cache=true
android.useAndroidX=true
android.nonTransitiveRClass=true
```

- [ ] **Step 6: Write `app/build.gradle.kts`**

```kotlin
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.room)
}

android {
    namespace = "so.mindful"
    compileSdk = 37

    defaultConfig {
        applicationId = "so.mindful.app"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true }
    testOptions { unitTests { isIncludeAndroidResources = true } }
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

room { schemaDirectory("$projectDir/schemas") }

ksp { arg("room.generateKotlin", "true") }

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    debugImplementation(libs.compose.ui.tooling)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.adhan)

    testImplementation(libs.junit)
    testImplementation(libs.truth)
    testImplementation(libs.turbine)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.room.testing)
}
```

`app/proguard-rules.pro`:

```proguard
# kotlinx.serialization, Room and Hilt ship their own consumer rules.
```

- [ ] **Step 7: Write the manifest, resources and entry classes**

`app/src/main/AndroidManifest.xml`:

```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <application
        android:name=".MindfulApp"
        android:allowBackup="true"
        android:label="@string/app_name"
        android:supportsRtl="true"
        android:theme="@style/Theme.Mindful">
        <activity
            android:name=".MainActivity"
            android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>
</manifest>
```

`app/src/main/res/values/strings.xml`:

```xml
<resources>
    <string name="app_name">Mindful</string>
</resources>
```

`app/src/main/res/values-uz/strings.xml`:

```xml
<resources>
    <string name="app_name">Mindful</string>
</resources>
```

`app/src/main/res/values/themes.xml`:

```xml
<resources>
    <style name="Theme.Mindful" parent="android:Theme.Material.Light.NoActionBar">
        <item name="android:windowBackground">#FAFBF6</item>
    </style>
</resources>
```

`app/src/main/java/so/mindful/MindfulApp.kt`:

```kotlin
package so.mindful

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class MindfulApp : Application()
```

`app/src/main/java/so/mindful/MainActivity.kt`:

```kotlin
package so.mindful

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.app_name))
            }
        }
    }
}
```

`app/src/test/resources/robolectric.properties` (Robolectric may not support SDK 37 yet):

```properties
sdk=35
```

- [ ] **Step 8: Generate the Gradle wrapper**

```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
TMP_GRADLE=$(mktemp -d)
curl -sL -o "$TMP_GRADLE/gradle.zip" https://services.gradle.org/distributions/gradle-9.8.1-bin.zip
unzip -q "$TMP_GRADLE/gradle.zip" -d "$TMP_GRADLE"
"$TMP_GRADLE/gradle-9.8.1/bin/gradle" wrapper --gradle-version 9.8.1
```

Expected: `gradlew`, `gradlew.bat` and `gradle/wrapper/gradle-wrapper.{jar,properties}` exist.

- [ ] **Step 9: Build and run the (empty) unit-test task**

Run: `./gradlew assembleDebug testDebugUnitTest`
Expected: `BUILD SUCCESSFUL`. If AGP rejects the Gradle version, use the minimum Gradle version printed in AGP's error message and regenerate the wrapper (Step 8).

- [ ] **Step 10: Commit**

```bash
git add settings.gradle.kts build.gradle.kts gradle.properties gradle app gradlew gradlew.bat
git commit -m "Scaffold Android project with Compose, Hilt, Room and test setup

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 2: Prayer times, Islamic day and Hijri date

**Files:**
- Create: `app/src/main/java/so/mindful/util/Serializers.kt`, `app/src/main/java/so/mindful/util/MindfulJson.kt`
- Create: `app/src/main/java/so/mindful/prayer/Prayer.kt`, `PrayerSettings.kt`, `PrayerTimesSource.kt`, `AdhanPrayerTimesSource.kt`, `DaySchedule.kt`, `Hijri.kt`
- Test: `app/src/test/java/so/mindful/prayer/AdhanPrayerTimesSourceTest.kt`, `DayScheduleFactoryTest.kt`, `HijriTest.kt`

**Interfaces:**
- Produces:
  - `object LocalDateSerializer : KSerializer<LocalDate>` (ISO string), `object InstantSerializer : KSerializer<Instant>` (epoch millis), `val MindfulJson: Json`
  - `enum class Prayer { FAJR, SUNRISE, DHUHR, ASR, MAGHRIB, ISHA }` with `isSalah` and `Prayer.DAY_ORDER: List<Prayer>`
  - `enum class CalcMethod`, `enum class HighLatRule`, `enum class Madhhab`, `data class PrayerSettings(latitude, longitude, zone: ZoneId, method, highLatRule, madhhab)`
  - `data class CivilPrayerTimes(date, fajr, sunrise, dhuhr, asr, maghrib, isha)` with `operator fun get(p: Prayer): Instant`
  - `fun interface PrayerTimesSource { fun timesOn(date: LocalDate): CivilPrayerTimes }`, `class AdhanPrayerTimesSource(settings: PrayerSettings) : PrayerTimesSource`
  - `data class DaySchedule(day: LocalDate, start: Instant, end: Instant, times: Map<Prayer, Instant>)` with `timeOf(p)`
  - `class DayScheduleFactory(source: PrayerTimesSource, zone: ZoneId)` with `dayOf(instant): LocalDate`, `schedule(day): DaySchedule`, `currentPeriod(instant): Prayer?`, `next(instant): Pair<Prayer, Instant>`
  - `data class HijriDate(year, month, day)`, `object Hijri { fun of(day: LocalDate, offsetDays: Int = 0): HijriDate }`

- [ ] **Step 1: Write the shared serialisers**

`app/src/main/java/so/mindful/util/Serializers.kt`:

```kotlin
package so.mindful.util

import java.time.Instant
import java.time.LocalDate
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

object LocalDateSerializer : KSerializer<LocalDate> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("so.mindful.LocalDate", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: LocalDate) = encoder.encodeString(value.toString())
    override fun deserialize(decoder: Decoder): LocalDate = LocalDate.parse(decoder.decodeString())
}

/** Epoch milliseconds; matches the Room converter. */
object InstantSerializer : KSerializer<Instant> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("so.mindful.Instant", PrimitiveKind.LONG)
    override fun serialize(encoder: Encoder, value: Instant) = encoder.encodeLong(value.toEpochMilli())
    override fun deserialize(decoder: Decoder): Instant = Instant.ofEpochMilli(decoder.decodeLong())
}
```

`app/src/main/java/so/mindful/util/MindfulJson.kt`:

```kotlin
package so.mindful.util

import kotlinx.serialization.json.Json

val MindfulJson: Json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    classDiscriminator = "type"
}
```

- [ ] **Step 2: Write the prayer types**

`app/src/main/java/so/mindful/prayer/Prayer.kt`:

```kotlin
package so.mindful.prayer

import kotlinx.serialization.Serializable

@Serializable
enum class Prayer {
    FAJR, SUNRISE, DHUHR, ASR, MAGHRIB, ISHA;

    val isSalah: Boolean get() = this != SUNRISE

    companion object {
        /** Salah order within one Islamic day, which runs Maghrib to Maghrib. */
        val DAY_ORDER: List<Prayer> = listOf(MAGHRIB, ISHA, FAJR, DHUHR, ASR)
    }
}
```

`app/src/main/java/so/mindful/prayer/PrayerSettings.kt`:

```kotlin
package so.mindful.prayer

import java.time.ZoneId
import kotlinx.serialization.Serializable

@Serializable
enum class CalcMethod { MWL, ISNA, EGYPTIAN, KARACHI, UMM_AL_QURA, DUBAI, MOONSIGHTING, KUWAIT, QATAR, SINGAPORE }

@Serializable
enum class HighLatRule { MIDDLE_OF_NIGHT, SEVENTH_OF_NIGHT, ANGLE_BASED }

@Serializable
enum class Madhhab { HANAFI, SHAFII }

data class PrayerSettings(
    val latitude: Double,
    val longitude: Double,
    val zone: ZoneId,
    val method: CalcMethod,
    val highLatRule: HighLatRule,
    val madhhab: Madhhab,
)
```

`app/src/main/java/so/mindful/prayer/PrayerTimesSource.kt`:

```kotlin
package so.mindful.prayer

import java.time.Instant
import java.time.LocalDate

/** Prayer times for one civil (midnight-to-midnight) date. */
data class CivilPrayerTimes(
    val date: LocalDate,
    val fajr: Instant,
    val sunrise: Instant,
    val dhuhr: Instant,
    val asr: Instant,
    val maghrib: Instant,
    val isha: Instant,
) {
    operator fun get(prayer: Prayer): Instant = when (prayer) {
        Prayer.FAJR -> fajr
        Prayer.SUNRISE -> sunrise
        Prayer.DHUHR -> dhuhr
        Prayer.ASR -> asr
        Prayer.MAGHRIB -> maghrib
        Prayer.ISHA -> isha
    }
}

fun interface PrayerTimesSource {
    fun timesOn(date: LocalDate): CivilPrayerTimes
}
```

- [ ] **Step 3: Write the failing adhan test**

`app/src/test/java/so/mindful/prayer/AdhanPrayerTimesSourceTest.kt`:

```kotlin
package so.mindful.prayer

import com.google.common.truth.Truth.assertThat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import org.junit.Test

class AdhanPrayerTimesSourceTest {
    private val tashkent = ZoneId.of("Asia/Tashkent")
    private val settings = PrayerSettings(
        latitude = 41.31, longitude = 69.28, zone = tashkent,
        method = CalcMethod.ISNA, highLatRule = HighLatRule.MIDDLE_OF_NIGHT, madhhab = Madhhab.HANAFI,
    )

    private fun local(i: Instant): LocalTime = i.atZone(tashkent).toLocalTime().truncatedTo(ChronoUnit.MINUTES)

    @Test
    fun matchesTheOriginalAppWithinAMinute() {
        val source = AdhanPrayerTimesSource(settings)
        val oct12 = source.timesOn(LocalDate.of(2026, 10, 12))
        val oct13 = source.timesOn(LocalDate.of(2026, 10, 13))
        // today.jpeg shows Maghrib 17:48, Isha 19:03, Fajr 05:16.
        assertThat(local(oct12.maghrib)).isEqualTo(LocalTime.of(17, 47))
        assertThat(local(oct12.isha)).isEqualTo(LocalTime.of(19, 3))
        assertThat(local(oct13.fajr)).isEqualTo(LocalTime.of(5, 16))
    }

    @Test
    fun hanafiAsrIsLaterThanShafii() {
        val date = LocalDate.of(2026, 10, 13)
        val hanafi = AdhanPrayerTimesSource(settings).timesOn(date)
        val shafii = AdhanPrayerTimesSource(settings.copy(madhhab = Madhhab.SHAFII)).timesOn(date)
        assertThat(hanafi.asr).isGreaterThan(shafii.asr)
    }

    @Test
    fun timesAreInChronologicalOrderForEveryMethod() {
        val date = LocalDate.of(2026, 3, 1)
        for (method in CalcMethod.entries) {
            val t = AdhanPrayerTimesSource(settings.copy(method = method)).timesOn(date)
            assertThat(listOf(t.fajr, t.sunrise, t.dhuhr, t.asr, t.maghrib, t.isha)).isInStrictOrder()
        }
    }
}
```

- [ ] **Step 4: Run it to verify it fails**

Run: `./gradlew testDebugUnitTest --tests 'so.mindful.prayer.AdhanPrayerTimesSourceTest'`
Expected: FAIL — compilation error, `AdhanPrayerTimesSource` unresolved.

- [ ] **Step 5: Implement `AdhanPrayerTimesSource`**

`app/src/main/java/so/mindful/prayer/AdhanPrayerTimesSource.kt`:

```kotlin
package so.mindful.prayer

import com.batoulapps.adhan.CalculationMethod
import com.batoulapps.adhan.CalculationParameters
import com.batoulapps.adhan.Coordinates
import com.batoulapps.adhan.HighLatitudeRule
import com.batoulapps.adhan.Madhab
import com.batoulapps.adhan.PrayerTimes
import com.batoulapps.adhan.data.DateComponents
import java.time.LocalDate

class AdhanPrayerTimesSource(private val settings: PrayerSettings) : PrayerTimesSource {
    private val coordinates = Coordinates(settings.latitude, settings.longitude)
    private val params: CalculationParameters = settings.method.toAdhan().parameters.apply {
        madhab = when (settings.madhhab) {
            Madhhab.HANAFI -> Madhab.HANAFI
            Madhhab.SHAFII -> Madhab.SHAFI
        }
        highLatitudeRule = when (settings.highLatRule) {
            HighLatRule.MIDDLE_OF_NIGHT -> HighLatitudeRule.MIDDLE_OF_THE_NIGHT
            HighLatRule.SEVENTH_OF_NIGHT -> HighLatitudeRule.SEVENTH_OF_THE_NIGHT
            HighLatRule.ANGLE_BASED -> HighLatitudeRule.TWILIGHT_ANGLE
        }
    }
    private val cache = HashMap<LocalDate, CivilPrayerTimes>()

    override fun timesOn(date: LocalDate): CivilPrayerTimes = synchronized(cache) {
        cache.getOrPut(date) { compute(date) }
    }

    private fun compute(date: LocalDate): CivilPrayerTimes {
        val t = PrayerTimes(coordinates, DateComponents(date.year, date.monthValue, date.dayOfMonth), params)
        return CivilPrayerTimes(
            date = date,
            fajr = t.fajr.toInstant(),
            sunrise = t.sunrise.toInstant(),
            dhuhr = t.dhuhr.toInstant(),
            asr = t.asr.toInstant(),
            maghrib = t.maghrib.toInstant(),
            isha = t.isha.toInstant(),
        )
    }
}

private fun CalcMethod.toAdhan(): CalculationMethod = when (this) {
    CalcMethod.MWL -> CalculationMethod.MUSLIM_WORLD_LEAGUE
    CalcMethod.ISNA -> CalculationMethod.NORTH_AMERICA
    CalcMethod.EGYPTIAN -> CalculationMethod.EGYPTIAN
    CalcMethod.KARACHI -> CalculationMethod.KARACHI
    CalcMethod.UMM_AL_QURA -> CalculationMethod.UMM_AL_QURA
    CalcMethod.DUBAI -> CalculationMethod.DUBAI
    CalcMethod.MOONSIGHTING -> CalculationMethod.MOON_SIGHTING_COMMITTEE
    CalcMethod.KUWAIT -> CalculationMethod.KUWAIT
    CalcMethod.QATAR -> CalculationMethod.QATAR
    CalcMethod.SINGAPORE -> CalculationMethod.SINGAPORE
}
```

- [ ] **Step 6: Run the adhan test to verify it passes**

Run: `./gradlew testDebugUnitTest --tests 'so.mindful.prayer.AdhanPrayerTimesSourceTest'`
Expected: PASS (3 tests).

- [ ] **Step 7: Write the failing day-schedule and Hijri tests**

`app/src/test/java/so/mindful/prayer/DayScheduleFactoryTest.kt`:

```kotlin
package so.mindful.prayer

import com.google.common.truth.Truth.assertThat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Test

class DayScheduleFactoryTest {
    private val zone = ZoneId.of("Asia/Tashkent")
    private fun at(date: LocalDate, hhmm: String): Instant =
        LocalDateTime.parse("${date}T$hhmm").atZone(zone).toInstant()

    /** Same clock times every day: Fajr 05:16, Sunrise 06:32, Dhuhr 12:10, Asr 16:02, Maghrib 17:48, Isha 19:03. */
    private val source = PrayerTimesSource { d ->
        CivilPrayerTimes(d, at(d, "05:16"), at(d, "06:32"), at(d, "12:10"), at(d, "16:02"), at(d, "17:48"), at(d, "19:03"))
    }
    private val factory = DayScheduleFactory(source, zone)
    private val oct12 = LocalDate.of(2026, 10, 12)
    private val oct13 = LocalDate.of(2026, 10, 13)

    @Test
    fun beforeMaghribIsTheCivilDate() {
        assertThat(factory.dayOf(at(oct12, "17:47"))).isEqualTo(oct12)
    }

    @Test
    fun atAndAfterMaghribIsTheNextDay() {
        assertThat(factory.dayOf(at(oct12, "17:48"))).isEqualTo(oct13)
        assertThat(factory.dayOf(at(oct12, "23:11"))).isEqualTo(oct13)
    }

    @Test
    fun dayOfAfterMidnightIsSameKey() {
        assertThat(factory.dayOf(at(oct13, "00:30"))).isEqualTo(oct13)
    }

    @Test
    fun scheduleSpansPreviousMaghribToMaghrib() {
        val s = factory.schedule(oct13)
        assertThat(s.start).isEqualTo(at(oct12, "17:48"))
        assertThat(s.end).isEqualTo(at(oct13, "17:48"))
        assertThat(s.timeOf(Prayer.MAGHRIB)).isEqualTo(at(oct12, "17:48"))
        assertThat(s.timeOf(Prayer.ISHA)).isEqualTo(at(oct12, "19:03"))
        assertThat(s.timeOf(Prayer.FAJR)).isEqualTo(at(oct13, "05:16"))
        assertThat(s.timeOf(Prayer.ASR)).isEqualTo(at(oct13, "16:02"))
    }

    @Test
    fun currentPeriodFollowsTheLastPrayerAndIsNullAfterSunrise() {
        assertThat(factory.currentPeriod(at(oct12, "23:11"))).isEqualTo(Prayer.ISHA)
        assertThat(factory.currentPeriod(at(oct13, "05:30"))).isEqualTo(Prayer.FAJR)
        assertThat(factory.currentPeriod(at(oct13, "09:00"))).isNull()
        assertThat(factory.currentPeriod(at(oct13, "12:10"))).isEqualTo(Prayer.DHUHR)
    }

    @Test
    fun nextSkipsSunriseAndWrapsToMaghrib() {
        assertThat(factory.next(at(oct12, "23:11"))).isEqualTo(Prayer.FAJR to at(oct13, "05:16"))
        assertThat(factory.next(at(oct13, "06:00"))).isEqualTo(Prayer.DHUHR to at(oct13, "12:10"))
        assertThat(factory.next(at(oct13, "17:00"))).isEqualTo(Prayer.MAGHRIB to at(oct13, "17:48"))
    }
}
```

`app/src/test/java/so/mindful/prayer/HijriTest.kt`:

```kotlin
package so.mindful.prayer

import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import org.junit.Test

class HijriTest {
    @Test
    fun ummAlQuraDateForADayKey() {
        assertThat(Hijri.of(LocalDate.of(2026, 10, 13))).isEqualTo(HijriDate(1448, 5, 2))
    }

    @Test
    fun offsetShiftsForLocalMoonSighting() {
        // The original app showed "1 Jumada al-Awwal" for this day.
        assertThat(Hijri.of(LocalDate.of(2026, 10, 13), offsetDays = -1)).isEqualTo(HijriDate(1448, 5, 1))
    }
}
```

- [ ] **Step 8: Run them to verify they fail**

Run: `./gradlew testDebugUnitTest --tests 'so.mindful.prayer.*'`
Expected: FAIL — `DayScheduleFactory`, `Hijri` unresolved.

- [ ] **Step 9: Implement `DaySchedule` and `Hijri`**

`app/src/main/java/so/mindful/prayer/DaySchedule.kt`:

```kotlin
package so.mindful.prayer

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** One Islamic day keyed by the civil date it ends on: [Maghrib of day−1, Maghrib of day). */
data class DaySchedule(
    val day: LocalDate,
    val start: Instant,
    val end: Instant,
    val times: Map<Prayer, Instant>,
) {
    fun timeOf(prayer: Prayer): Instant = times.getValue(prayer)
}

class DayScheduleFactory(private val source: PrayerTimesSource, private val zone: ZoneId) {

    fun dayOf(instant: Instant): LocalDate {
        val civil = instant.atZone(zone).toLocalDate()
        return if (instant >= source.timesOn(civil).maghrib) civil.plusDays(1) else civil
    }

    fun schedule(day: LocalDate): DaySchedule {
        val prev = source.timesOn(day.minusDays(1))
        val cur = source.timesOn(day)
        return DaySchedule(
            day = day,
            start = prev.maghrib,
            end = cur.maghrib,
            times = mapOf(
                Prayer.MAGHRIB to prev.maghrib,
                Prayer.ISHA to prev.isha,
                Prayer.FAJR to cur.fajr,
                Prayer.SUNRISE to cur.sunrise,
                Prayer.DHUHR to cur.dhuhr,
                Prayer.ASR to cur.asr,
            ),
        )
    }

    /** The salah whose time has started and not been superseded; null between sunrise and Dhuhr. */
    fun currentPeriod(instant: Instant): Prayer? {
        val schedule = schedule(dayOf(instant))
        val last = schedule.times.entries
            .filter { it.value <= instant }
            .maxByOrNull { it.value }
            ?.key
        return if (last == Prayer.SUNRISE) null else last
    }

    /** The next salah strictly after [instant] (Sunrise is not a salah). */
    fun next(instant: Instant): Pair<Prayer, Instant> {
        val schedule = schedule(dayOf(instant))
        return Prayer.DAY_ORDER
            .map { it to schedule.timeOf(it) }
            .firstOrNull { it.second > instant }
            ?: (Prayer.MAGHRIB to schedule.end)
    }
}
```

`app/src/main/java/so/mindful/prayer/Hijri.kt`:

```kotlin
package so.mindful.prayer

import java.time.LocalDate
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField

data class HijriDate(val year: Int, val month: Int, val day: Int)

object Hijri {
    /** Umm al-Qura date of the Islamic day keyed by [day], shifted by the user's [offsetDays]. */
    fun of(day: LocalDate, offsetDays: Int = 0): HijriDate {
        val h = HijrahDate.from(day.plusDays(offsetDays.toLong()))
        return HijriDate(
            year = h.get(ChronoField.YEAR),
            month = h.get(ChronoField.MONTH_OF_YEAR),
            day = h.get(ChronoField.DAY_OF_MONTH),
        )
    }
}
```

- [ ] **Step 10: Run all prayer tests to verify they pass**

Run: `./gradlew testDebugUnitTest --tests 'so.mindful.prayer.*'`
Expected: PASS (11 tests).

- [ ] **Step 11: Commit**

```bash
git add app/src/main/java/so/mindful/util app/src/main/java/so/mindful/prayer app/src/test/java/so/mindful/prayer
git commit -m "Add prayer times, Maghrib-to-Maghrib day schedule and Hijri dates

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 3: Recurrence rules

**Files:**
- Create: `app/src/main/java/so/mindful/planner/RecurrenceRule.kt`
- Test: `app/src/test/java/so/mindful/planner/RecurrenceRuleTest.kt`

**Interfaces:**
- Consumes: `LocalDateSerializer`, `MindfulJson` (Task 2).
- Produces:
  - `sealed interface RecurrenceRule` with `occursOn(date, start, end): Boolean`, `matches(date, start): Boolean`, `isRepeating`; subtypes `Once(date)`, `Daily`, `Weekdays`, `Weekly(days: Set<Int>)` (ISO 1=Mon…7=Sun), `MonthlyDate(dayOfMonth)`, `MonthlyFirstWeekday(weekday: Int)`, `MonthlyLastDay`, `EveryN(n, unit: IntervalUnit)`
  - `enum class IntervalUnit { DAYS, WEEKS }`
  - `fun RecurrenceRule.nextOccurrence(onOrAfter, start, end, horizonDays = 400): LocalDate?`
  - `fun RecurrenceRule.countIn(from, to, start, end): Int`
  - `object RuleJson { fun encode(rule): String; fun decode(json): RecurrenceRule }`

- [ ] **Step 1: Write the failing test**

`app/src/test/java/so/mindful/planner/RecurrenceRuleTest.kt`:

```kotlin
package so.mindful.planner

import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import org.junit.Test

class RecurrenceRuleTest {
    private fun d(s: String) = LocalDate.parse(s)
    private val start = d("2026-10-01") // a Thursday

    @Test
    fun onceOnlyOnItsDate() {
        val rule = RecurrenceRule.Once(start)
        assertThat(rule.occursOn(start, start, null)).isTrue()
        assertThat(rule.occursOn(d("2026-10-02"), start, null)).isFalse()
        assertThat(rule.isRepeating).isFalse()
    }

    @Test
    fun dailyRespectsStartAndEnd() {
        val rule = RecurrenceRule.Daily
        assertThat(rule.occursOn(d("2026-09-30"), start, null)).isFalse()
        assertThat(rule.occursOn(d("2026-10-05"), start, d("2026-10-05"))).isTrue()
        assertThat(rule.occursOn(d("2026-10-06"), start, d("2026-10-05"))).isFalse()
    }

    @Test
    fun weekdaysAreMondayToFriday() {
        val rule = RecurrenceRule.Weekdays
        assertThat(rule.occursOn(d("2026-10-02"), start, null)).isTrue()  // Fri
        assertThat(rule.occursOn(d("2026-10-03"), start, null)).isFalse() // Sat
        assertThat(rule.occursOn(d("2026-10-04"), start, null)).isFalse() // Sun
        assertThat(rule.occursOn(d("2026-10-05"), start, null)).isTrue()  // Mon
    }

    @Test
    fun weeklyMatchesChosenDays() {
        val rule = RecurrenceRule.Weekly(setOf(2, 4, 6, 7)) // Tue Thu Sat Sun
        assertThat(rule.occursOn(d("2026-10-01"), start, null)).isTrue()  // Thu
        assertThat(rule.occursOn(d("2026-10-02"), start, null)).isFalse() // Fri
        assertThat(rule.occursOn(d("2026-10-04"), start, null)).isTrue()  // Sun
        assertThat(rule.occursOn(d("2026-10-06"), start, null)).isTrue()  // Tue
    }

    @Test
    fun monthlyDateClampsToLastDayOfShortMonth() {
        val rule = RecurrenceRule.MonthlyDate(31)
        assertThat(rule.occursOn(d("2026-10-31"), start, null)).isTrue()
        assertThat(rule.occursOn(d("2026-11-30"), start, null)).isTrue()
        assertThat(rule.occursOn(d("2026-11-29"), start, null)).isFalse()
        assertThat(rule.occursOn(d("2027-02-28"), start, null)).isTrue()
    }

    @Test
    fun monthlyFirstWeekday() {
        val rule = RecurrenceRule.MonthlyFirstWeekday(5) // first Friday
        assertThat(rule.occursOn(d("2026-10-02"), start, null)).isTrue()
        assertThat(rule.occursOn(d("2026-10-09"), start, null)).isFalse()
        assertThat(rule.occursOn(d("2026-11-06"), start, null)).isTrue()
    }

    @Test
    fun monthlyLastDay() {
        val rule = RecurrenceRule.MonthlyLastDay
        assertThat(rule.occursOn(d("2026-10-31"), start, null)).isTrue()
        assertThat(rule.occursOn(d("2026-10-30"), start, null)).isFalse()
        assertThat(rule.occursOn(d("2026-11-30"), start, null)).isTrue()
    }

    @Test
    fun everyNWeeksCountsFromStart() {
        val rule = RecurrenceRule.EveryN(2, IntervalUnit.WEEKS)
        assertThat(rule.occursOn(d("2026-10-01"), start, null)).isTrue()
        assertThat(rule.occursOn(d("2026-10-08"), start, null)).isFalse()
        assertThat(rule.occursOn(d("2026-10-15"), start, null)).isTrue()
    }

    @Test
    fun everyNDays() {
        val rule = RecurrenceRule.EveryN(3, IntervalUnit.DAYS)
        assertThat(rule.occursOn(d("2026-10-04"), start, null)).isTrue()
        assertThat(rule.occursOn(d("2026-10-05"), start, null)).isFalse()
    }

    @Test
    fun nextOccurrenceAndCount() {
        val rule = RecurrenceRule.Weekly(setOf(1, 2, 3, 4, 5)) // Mon–Fri as explicit days
        assertThat(rule.nextOccurrence(d("2026-10-03"), start, null)).isEqualTo(d("2026-10-05"))
        assertThat(rule.countIn(d("2026-10-01"), d("2026-10-31"), start, null)).isEqualTo(22)
        assertThat(RecurrenceRule.Once(start).nextOccurrence(d("2026-10-02"), start, null)).isNull()
    }

    @Test
    fun jsonRoundTripForEveryRule() {
        val rules = listOf(
            RecurrenceRule.Once(start), RecurrenceRule.Daily, RecurrenceRule.Weekdays,
            RecurrenceRule.Weekly(setOf(6, 7)), RecurrenceRule.MonthlyDate(15),
            RecurrenceRule.MonthlyFirstWeekday(5), RecurrenceRule.MonthlyLastDay,
            RecurrenceRule.EveryN(2, IntervalUnit.WEEKS),
        )
        for (rule in rules) assertThat(RuleJson.decode(RuleJson.encode(rule))).isEqualTo(rule)
    }
}
```

- [ ] **Step 2: Run it to verify it fails**

Run: `./gradlew testDebugUnitTest --tests 'so.mindful.planner.RecurrenceRuleTest'`
Expected: FAIL — `RecurrenceRule` unresolved.

- [ ] **Step 3: Implement `RecurrenceRule`**

`app/src/main/java/so/mindful/planner/RecurrenceRule.kt`:

```kotlin
package so.mindful.planner

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import so.mindful.util.LocalDateSerializer
import so.mindful.util.MindfulJson

@Serializable
enum class IntervalUnit { DAYS, WEEKS }

@Serializable
sealed interface RecurrenceRule {

    /** Rule-specific match, ignoring the start/end bounds. */
    fun matches(date: LocalDate, start: LocalDate): Boolean

    fun occursOn(date: LocalDate, start: LocalDate, end: LocalDate?): Boolean {
        if (date < start) return false
        if (end != null && date > end) return false
        return matches(date, start)
    }

    val isRepeating: Boolean get() = this !is Once

    @Serializable @SerialName("once")
    data class Once(@Serializable(with = LocalDateSerializer::class) val date: LocalDate) : RecurrenceRule {
        override fun matches(date: LocalDate, start: LocalDate) = date == this.date
    }

    @Serializable @SerialName("daily")
    data object Daily : RecurrenceRule {
        override fun matches(date: LocalDate, start: LocalDate) = true
    }

    /** Monday to Friday. */
    @Serializable @SerialName("weekdays")
    data object Weekdays : RecurrenceRule {
        override fun matches(date: LocalDate, start: LocalDate) =
            date.dayOfWeek != DayOfWeek.SATURDAY && date.dayOfWeek != DayOfWeek.SUNDAY
    }

    /** [days] are ISO day-of-week numbers, 1 = Monday … 7 = Sunday. */
    @Serializable @SerialName("weekly")
    data class Weekly(val days: Set<Int>) : RecurrenceRule {
        init { require(days.isNotEmpty() && days.all { it in 1..7 }) }
        override fun matches(date: LocalDate, start: LocalDate) = date.dayOfWeek.value in days
    }

    /** Same date each month; months that are too short use their last day. */
    @Serializable @SerialName("monthly_date")
    data class MonthlyDate(val dayOfMonth: Int) : RecurrenceRule {
        init { require(dayOfMonth in 1..31) }
        override fun matches(date: LocalDate, start: LocalDate) =
            date.dayOfMonth == minOf(dayOfMonth, date.lengthOfMonth())
    }

    @Serializable @SerialName("monthly_first_weekday")
    data class MonthlyFirstWeekday(val weekday: Int) : RecurrenceRule {
        init { require(weekday in 1..7) }
        override fun matches(date: LocalDate, start: LocalDate) =
            date.dayOfWeek.value == weekday && date.dayOfMonth <= 7
    }

    @Serializable @SerialName("monthly_last_day")
    data object MonthlyLastDay : RecurrenceRule {
        override fun matches(date: LocalDate, start: LocalDate) = date.dayOfMonth == date.lengthOfMonth()
    }

    /** Every [n] days or weeks, counted from the activity's start date. */
    @Serializable @SerialName("every_n")
    data class EveryN(val n: Int, val unit: IntervalUnit) : RecurrenceRule {
        init { require(n >= 1) }
        override fun matches(date: LocalDate, start: LocalDate): Boolean {
            val days = ChronoUnit.DAYS.between(start, date)
            val period = if (unit == IntervalUnit.DAYS) n.toLong() else 7L * n
            return days >= 0 && days % period == 0L
        }
    }
}

fun RecurrenceRule.nextOccurrence(
    onOrAfter: LocalDate,
    start: LocalDate,
    end: LocalDate?,
    horizonDays: Long = 400,
): LocalDate? {
    var date = maxOf(onOrAfter, start)
    val last = onOrAfter.plusDays(horizonDays)
    while (date <= last) {
        if (end != null && date > end) return null
        if (occursOn(date, start, end)) return date
        date = date.plusDays(1)
    }
    return null
}

fun RecurrenceRule.countIn(from: LocalDate, to: LocalDate, start: LocalDate, end: LocalDate?): Int {
    var count = 0
    var date = from
    while (date <= to) {
        if (occursOn(date, start, end)) count++
        date = date.plusDays(1)
    }
    return count
}

object RuleJson {
    fun encode(rule: RecurrenceRule): String = MindfulJson.encodeToString(RecurrenceRule.serializer(), rule)
    fun decode(json: String): RecurrenceRule = MindfulJson.decodeFromString(RecurrenceRule.serializer(), json)
}
```

- [ ] **Step 4: Run it to verify it passes**

Run: `./gradlew testDebugUnitTest --tests 'so.mindful.planner.RecurrenceRuleTest'`
Expected: PASS (11 tests).

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/so/mindful/planner/RecurrenceRule.kt app/src/test/java/so/mindful/planner/RecurrenceRuleTest.kt
git commit -m "Add recurrence rules with JSON serialisation

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 4: Domain model and day planner

**Files:**
- Create: `app/src/main/java/so/mindful/planner/Model.kt`, `app/src/main/java/so/mindful/planner/DayPlanner.kt`
- Test: `app/src/test/java/so/mindful/planner/DayPlannerTest.kt`

**Interfaces:**
- Consumes: `Prayer`, `DaySchedule` (Task 2); `RecurrenceRule` (Task 3).
- Produces:
  - `enum class Category { PHYSICAL, SOCIAL, FINANCIAL, EDUCATIONAL, SPIRITUAL }`
  - `sealed interface Anchor { AfterPrayer(prayer: Prayer); Fixed(minuteOfDay: Int) }`
  - `data class Activity(id: Long, title, category, anchor, durationMin, rule, startDate, endDate, sortOrder, createdAt: Instant, archived = false)` with `occursOn(date)`
  - `enum class OccurrenceStatus { DONE, SKIPPED }`
  - `data class OccurrenceOverride(activityId, date, status = null, doneAt = null, movedToDate = null, sortOrderOverride = null)`
  - `data class PlannedTask(activity, date, start: Instant?, status)` with `end`, `isDone`
  - `data class PrayerBlock(prayer, time: Instant?, tasks)`, `data class DayPlan(day, blocks, looseTasks)`
  - `object DayPlanner { PRAYER_BUFFER_MIN = 20L; GAP_MIN = 10L; fun plan(day, schedule: DaySchedule?, zone, activities, overrides): DayPlan }`

- [ ] **Step 1: Write the domain model**

`app/src/main/java/so/mindful/planner/Model.kt`:

```kotlin
package so.mindful.planner

import java.time.Instant
import java.time.LocalDate
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import so.mindful.prayer.Prayer

@Serializable
enum class Category { PHYSICAL, SOCIAL, FINANCIAL, EDUCATIONAL, SPIRITUAL }

@Serializable
sealed interface Anchor {
    @Serializable @SerialName("prayer")
    data class AfterPrayer(val prayer: Prayer) : Anchor {
        init { require(prayer.isSalah) { "Sunrise cannot anchor a task" } }
    }

    /** Wall-clock minute of day, 0..1439. */
    @Serializable @SerialName("fixed")
    data class Fixed(val minuteOfDay: Int) : Anchor {
        init { require(minuteOfDay in 0 until 1440) }
    }
}

data class Activity(
    val id: Long,
    val title: String,
    val category: Category,
    val anchor: Anchor,
    val durationMin: Int,
    val rule: RecurrenceRule,
    val startDate: LocalDate,
    val endDate: LocalDate?,
    val sortOrder: Int,
    val createdAt: Instant,
    val archived: Boolean = false,
) {
    fun occursOn(date: LocalDate): Boolean = !archived && rule.occursOn(date, startDate, endDate)
}

enum class OccurrenceStatus { DONE, SKIPPED }

/** Per-date exception for one activity occurrence. */
data class OccurrenceOverride(
    val activityId: Long,
    val date: LocalDate,
    val status: OccurrenceStatus? = null,
    val doneAt: Instant? = null,
    val movedToDate: LocalDate? = null,
    val sortOrderOverride: Int? = null,
)
```

- [ ] **Step 2: Write the failing planner test**

`app/src/test/java/so/mindful/planner/DayPlannerTest.kt`:

```kotlin
package so.mindful.planner

import com.google.common.truth.Truth.assertThat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Test
import so.mindful.prayer.DaySchedule
import so.mindful.prayer.Prayer

class DayPlannerTest {
    private val zone = ZoneId.of("Asia/Tashkent")
    private val oct12 = LocalDate.of(2026, 10, 12)
    private val oct13 = LocalDate.of(2026, 10, 13) // Tuesday
    private fun at(date: LocalDate, hhmm: String, z: ZoneId = zone): Instant =
        LocalDateTime.parse("${date}T$hhmm").atZone(z).toInstant()

    private val schedule = DaySchedule(
        day = oct13,
        start = at(oct12, "17:48"),
        end = at(oct13, "17:46"),
        times = mapOf(
            Prayer.MAGHRIB to at(oct12, "17:48"),
            Prayer.ISHA to at(oct12, "19:03"),
            Prayer.FAJR to at(oct13, "05:16"),
            Prayer.SUNRISE to at(oct13, "06:32"),
            Prayer.DHUHR to at(oct13, "12:10"),
            Prayer.ASR to at(oct13, "16:02"),
        ),
    )

    private fun activity(
        id: Long, title: String, anchor: Anchor, duration: Int, sort: Int = 0,
        rule: RecurrenceRule = RecurrenceRule.Daily,
    ) = Activity(id, title, Category.SPIRITUAL, anchor, duration, rule, LocalDate.of(2026, 1, 1), null, sort, Instant.EPOCH)

    private val dhikr = activity(1, "Night Dhikr", Anchor.AfterPrayer(Prayer.ISHA), 30, sort = 0)
    private val gym = activity(2, "Gym", Anchor.AfterPrayer(Prayer.ISHA), 90, sort = 1)

    private fun DayPlan.block(p: Prayer) = blocks.single { it.prayer == p }

    @Test
    fun blocksFollowIslamicDayOrder() {
        val plan = DayPlanner.plan(oct13, schedule, zone, emptyList(), emptyList())
        assertThat(plan.blocks.map { it.prayer }).containsExactly(
            Prayer.MAGHRIB, Prayer.ISHA, Prayer.FAJR, Prayer.DHUHR, Prayer.ASR,
        ).inOrder()
        assertThat(plan.block(Prayer.ISHA).time).isEqualTo(at(oct12, "19:03"))
    }

    @Test
    fun anchoredTasksChainTwentyThenTenMinutes() {
        val tasks = DayPlanner.plan(oct13, schedule, zone, listOf(gym, dhikr), emptyList()).block(Prayer.ISHA).tasks
        assertThat(tasks.map { it.activity.title }).containsExactly("Night Dhikr", "Gym").inOrder()
        assertThat(tasks[0].start).isEqualTo(at(oct12, "19:23"))
        assertThat(tasks[1].start).isEqualTo(at(oct12, "20:03"))
        assertThat(tasks[1].end).isEqualTo(at(oct12, "21:33"))
    }

    @Test
    fun sortOrderOverrideReordersOnlyThatDay() {
        val overrides = listOf(
            OccurrenceOverride(gym.id, oct13, sortOrderOverride = 0),
            OccurrenceOverride(dhikr.id, oct13, sortOrderOverride = 1),
        )
        val tasks = DayPlanner.plan(oct13, schedule, zone, listOf(dhikr, gym), overrides).block(Prayer.ISHA).tasks
        assertThat(tasks.map { it.activity.title }).containsExactly("Gym", "Night Dhikr").inOrder()
        assertThat(tasks[1].start).isEqualTo(at(oct12, "21:03"))
    }

    @Test
    fun fixedTasksLandInThePeriodTheyFallIn() {
        val evening = activity(3, "Call", Anchor.Fixed(20 * 60), 15)
        val morning = activity(4, "Walk", Anchor.Fixed(8 * 60), 30)
        val noon = activity(5, "Lunch", Anchor.Fixed(12 * 60 + 30), 30)
        val plan = DayPlanner.plan(oct13, schedule, zone, listOf(evening, morning, noon), emptyList())
        assertThat(plan.block(Prayer.ISHA).tasks.single().start).isEqualTo(at(oct12, "20:00"))
        assertThat(plan.block(Prayer.FAJR).tasks.single().start).isEqualTo(at(oct13, "08:00"))
        assertThat(plan.block(Prayer.DHUHR).tasks.single().start).isEqualTo(at(oct13, "12:30"))
    }

    @Test
    fun skippedIsHiddenAndDoneIsCarried() {
        val overrides = listOf(
            OccurrenceOverride(dhikr.id, oct13, status = OccurrenceStatus.SKIPPED),
            OccurrenceOverride(gym.id, oct13, status = OccurrenceStatus.DONE),
        )
        val tasks = DayPlanner.plan(oct13, schedule, zone, listOf(dhikr, gym), overrides).block(Prayer.ISHA).tasks
        assertThat(tasks.map { it.activity.id }).containsExactly(gym.id)
        assertThat(tasks.single().isDone).isTrue()
        assertThat(tasks.single().start).isEqualTo(at(oct12, "19:23"))
    }

    @Test
    fun activitiesNotOccurringAreExcluded() {
        val tuesdaysOnly = activity(6, "Class", Anchor.AfterPrayer(Prayer.DHUHR), 60, rule = RecurrenceRule.Weekly(setOf(2)))
        assertThat(DayPlanner.plan(oct13, schedule, zone, listOf(tuesdaysOnly), emptyList()).block(Prayer.DHUHR).tasks).hasSize(1)
        val wed = DayPlanner.plan(oct13.plusDays(1), null, zone, listOf(tuesdaysOnly), emptyList())
        assertThat(wed.blocks.flatMap { it.tasks }).isEmpty()
    }

    @Test
    fun movedOccurrenceAppearsOnItsNewDate() {
        val overrides = listOf(OccurrenceOverride(dhikr.id, oct13, movedToDate = oct13.plusDays(1)))
        val today = DayPlanner.plan(oct13, schedule, zone, listOf(dhikr), overrides)
        assertThat(today.blocks.flatMap { it.tasks }).isEmpty()
        val tomorrow = DayPlanner.plan(oct13.plusDays(1), null, zone, listOf(activity(1, "Night Dhikr", Anchor.AfterPrayer(Prayer.ISHA), 30, rule = RecurrenceRule.Once(oct13))), overrides)
        assertThat(tomorrow.blocks.flatMap { it.tasks }.map { it.activity.id }).containsExactly(dhikr.id)
    }

    @Test
    fun withoutScheduleAnchoredTasksHaveNoTimeAndFixedAreLoose() {
        val fixed = activity(7, "Standup", Anchor.Fixed(9 * 60), 15)
        val plan = DayPlanner.plan(oct13, null, zone, listOf(dhikr, fixed), emptyList())
        assertThat(plan.blocks.all { it.time == null }).isTrue()
        assertThat(plan.block(Prayer.ISHA).tasks.single().start).isNull()
        assertThat(plan.looseTasks.single().start).isEqualTo(at(oct13, "09:00"))
    }

    @Test
    fun fixedTaskKeepsWallClockOnDstDay() {
        val london = ZoneId.of("Europe/London")
        val dst = LocalDate.of(2026, 10, 25) // clocks go back at 02:00
        val londonSchedule = DaySchedule(
            day = dst,
            start = at(dst.minusDays(1), "18:05", london),
            end = at(dst, "16:45", london),
            times = mapOf(
                Prayer.MAGHRIB to at(dst.minusDays(1), "18:05", london),
                Prayer.ISHA to at(dst.minusDays(1), "19:40", london),
                Prayer.FAJR to at(dst, "05:20", london),
                Prayer.SUNRISE to at(dst, "06:55", london),
                Prayer.DHUHR to at(dst, "11:50", london),
                Prayer.ASR to at(dst, "14:30", london),
            ),
        )
        val walk = activity(8, "Walk", Anchor.Fixed(8 * 60), 30)
        val task = DayPlanner.plan(dst, londonSchedule, london, listOf(walk), emptyList()).block(Prayer.FAJR).tasks.single()
        assertThat(task.start!!.atZone(london).toLocalTime()).isEqualTo(LocalTime.of(8, 0))
    }
}
```

- [ ] **Step 3: Run it to verify it fails**

Run: `./gradlew testDebugUnitTest --tests 'so.mindful.planner.DayPlannerTest'`
Expected: FAIL — `DayPlanner`, `DayPlan` unresolved.

- [ ] **Step 4: Implement `DayPlanner`**

`app/src/main/java/so/mindful/planner/DayPlanner.kt`:

```kotlin
package so.mindful.planner

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import so.mindful.prayer.DaySchedule
import so.mindful.prayer.Prayer

data class PlannedTask(
    val activity: Activity,
    val date: LocalDate,
    val start: Instant?,
    val status: OccurrenceStatus?,
) {
    val end: Instant? get() = start?.plusSeconds(activity.durationMin * 60L)
    val isDone: Boolean get() = status == OccurrenceStatus.DONE
}

data class PrayerBlock(val prayer: Prayer, val time: Instant?, val tasks: List<PlannedTask>)

/** [looseTasks] holds fixed-time tasks when there is no prayer schedule (no location set). */
data class DayPlan(val day: LocalDate, val blocks: List<PrayerBlock>, val looseTasks: List<PlannedTask>)

object DayPlanner {
    const val PRAYER_BUFFER_MIN = 20L
    const val GAP_MIN = 10L

    fun plan(
        day: LocalDate,
        schedule: DaySchedule?,
        zone: ZoneId,
        activities: List<Activity>,
        overrides: List<OccurrenceOverride>,
    ): DayPlan {
        val byKey = overrides.associateBy { it.activityId to it.date }
        val movedHere = overrides.filter { it.movedToDate == day && it.date != day }.map { it.activityId }.toSet()

        val todays = activities.filter { a ->
            val own = byKey[a.id to day]
            val occursHere = a.occursOn(day) && (own?.movedToDate == null || own.movedToDate == day)
            (occursHere || a.id in movedHere) && own?.status != OccurrenceStatus.SKIPPED
        }

        fun status(a: Activity) = byKey[a.id to day]?.status
        fun sortKey(a: Activity) = byKey[a.id to day]?.sortOrderOverride ?: a.sortOrder
        val chainOrder = compareBy<Activity>({ sortKey(it) }, { it.id })

        val anchored = todays.filter { it.anchor is Anchor.AfterPrayer }
            .groupBy { (it.anchor as Anchor.AfterPrayer).prayer }
        val fixed = todays.filter { it.anchor is Anchor.Fixed }

        if (schedule == null) {
            val blocks = Prayer.DAY_ORDER.map { p ->
                PrayerBlock(p, null, anchored[p].orEmpty().sortedWith(chainOrder).map { PlannedTask(it, day, null, status(it)) })
            }
            val loose = fixed.map { a ->
                val minute = (a.anchor as Anchor.Fixed).minuteOfDay
                PlannedTask(a, day, day.atTime(LocalTime.of(minute / 60, minute % 60)).atZone(zone).toInstant(), status(a))
            }.sortedBy { it.start }
            return DayPlan(day, blocks, loose)
        }

        val fixedPlaced = fixed.map { a ->
            PlannedTask(a, day, fixedInstant(day, (a.anchor as Anchor.Fixed).minuteOfDay, schedule, zone), status(a))
        }
        val blocks = Prayer.DAY_ORDER.map { p ->
            var cursor = schedule.timeOf(p).plusSeconds(PRAYER_BUFFER_MIN * 60)
            val chain = anchored[p].orEmpty().sortedWith(chainOrder).map { a ->
                val task = PlannedTask(a, day, cursor, status(a))
                cursor = task.end!!.plusSeconds(GAP_MIN * 60)
                task
            }
            val fixedHere = fixedPlaced.filter { blockFor(it.start!!, schedule) == p }
            PrayerBlock(p, schedule.timeOf(p), (chain + fixedHere).sortedBy { it.start })
        }
        return DayPlan(day, blocks, emptyList())
    }

    /** The instant of [minuteOfDay] inside [Maghrib of day−1, Maghrib of day). */
    private fun fixedInstant(day: LocalDate, minuteOfDay: Int, schedule: DaySchedule, zone: ZoneId): Instant {
        val time = LocalTime.of(minuteOfDay / 60, minuteOfDay % 60)
        val evening = day.minusDays(1).atTime(time).atZone(zone).toInstant()
        return if (evening >= schedule.start) evening else day.atTime(time).atZone(zone).toInstant()
    }

    private fun blockFor(start: Instant, schedule: DaySchedule): Prayer =
        Prayer.DAY_ORDER.lastOrNull { schedule.timeOf(it) <= start } ?: Prayer.MAGHRIB
}
```

- [ ] **Step 5: Run it to verify it passes**

Run: `./gradlew testDebugUnitTest --tests 'so.mindful.planner.DayPlannerTest'`
Expected: PASS (9 tests).

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/so/mindful/planner/Model.kt app/src/main/java/so/mindful/planner/DayPlanner.kt app/src/test/java/so/mindful/planner/DayPlannerTest.kt
git commit -m "Add activity model and prayer-anchored day planner

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 5: Category classifier

**Files:**
- Create: `app/src/main/resources/category_keywords.json` (copy of `docs/reference/category-keywords.json`)
- Create: `app/src/main/java/so/mindful/planner/CategoryClassifier.kt`
- Test: `app/src/test/java/so/mindful/planner/CategoryClassifierTest.kt`

**Interfaces:**
- Consumes: `Category` (Task 4), `MindfulJson` (Task 2).
- Produces: `class CategoryClassifier(keywords: Map<String, Category>)` with `fun classify(title: String): Category?`; `CategoryClassifier.load(): CategoryClassifier` (original English table plus built-in Uzbek keywords); `fun normalizeApostrophes(text: String): String` (top-level, reused by the parser).

- [ ] **Step 1: Copy the keyword table into resources**

```bash
mkdir -p app/src/main/resources
cp docs/reference/category-keywords.json app/src/main/resources/category_keywords.json
```

- [ ] **Step 2: Write the failing test**

`app/src/test/java/so/mindful/planner/CategoryClassifierTest.kt`:

```kotlin
package so.mindful.planner

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class CategoryClassifierTest {
    private val classifier = CategoryClassifier.load()

    @Test
    fun englishKeywordsFromTheOriginalApp() {
        assertThat(classifier.classify("Gym/Workout")).isEqualTo(Category.PHYSICAL)
        assertThat(classifier.classify("Night Dhikr")).isEqualTo(Category.SPIRITUAL)
        assertThat(classifier.classify("Call mom")).isEqualTo(Category.SOCIAL)
        assertThat(classifier.classify("Pay bills")).isEqualTo(Category.FINANCIAL)
        assertThat(classifier.classify("Study Arabic")).isEqualTo(Category.EDUCATIONAL)
    }

    @Test
    fun prefixMatchingHandlesWordForms() {
        assertThat(classifier.classify("Morning walking")).isEqualTo(Category.PHYSICAL)
        assertThat(classifier.classify("Reading session")).isEqualTo(Category.EDUCATIONAL)
    }

    @Test
    fun uzbekKeywordsIncludingApostropheVariants() {
        assertThat(classifier.classify("Kitob o'qish")).isEqualTo(Category.EDUCATIONAL)
        assertThat(classifier.classify("Kitob oʻqish")).isEqualTo(Category.EDUCATIONAL)
        assertThat(classifier.classify("Bomdod zikri")).isEqualTo(Category.SPIRITUAL)
        assertThat(classifier.classify("Yugurish")).isEqualTo(Category.PHYSICAL)
        assertThat(classifier.classify("Onam bilan suhbat")).isEqualTo(Category.SOCIAL)
    }

    @Test
    fun majorityWinsAndUnknownIsNull() {
        assertThat(classifier.classify("Read Quran and dua")).isEqualTo(Category.SPIRITUAL)
        assertThat(classifier.classify("Xyzzy")).isNull()
    }
}
```

- [ ] **Step 3: Run it to verify it fails**

Run: `./gradlew testDebugUnitTest --tests 'so.mindful.planner.CategoryClassifierTest'`
Expected: FAIL — `CategoryClassifier` unresolved.

- [ ] **Step 4: Implement `CategoryClassifier`**

`app/src/main/java/so/mindful/planner/CategoryClassifier.kt`:

```kotlin
package so.mindful.planner

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import so.mindful.util.MindfulJson

private val APOSTROPHES = charArrayOf('ʻ', 'ʼ', '’', '‘', '`')

/** Lowercases and maps Uzbek apostrophe variants to `'`, preserving length. */
fun normalizeApostrophes(text: String): String =
    buildString(text.length) { for (c in text) append(if (c in APOSTROPHES) '\'' else c.lowercaseChar()) }

class CategoryClassifier(private val keywords: Map<String, Category>) {
    private val prefixKeywords = keywords.keys.filter { it.length >= 4 }.sortedByDescending { it.length }

    fun classify(title: String): Category? {
        val words = normalizeApostrophes(title).split(WORD_SPLIT).filter { it.isNotBlank() }
        val votes = LinkedHashMap<Category, Int>()
        for (word in words) {
            val category = keywords[word]
                ?: prefixKeywords.firstOrNull { word.startsWith(it) }?.let { keywords.getValue(it) }
                ?: continue
            votes[category] = (votes[category] ?: 0) + 1
        }
        return votes.maxByOrNull { it.value }?.key
    }

    companion object {
        private val WORD_SPLIT = Regex("[^\\p{L}']+")

        fun load(): CategoryClassifier {
            val stream = requireNotNull(CategoryClassifier::class.java.getResourceAsStream("/category_keywords.json"))
            val table = MindfulJson.decodeFromString(
                MapSerializer(String.serializer(), ListSerializer(String.serializer())),
                stream.bufferedReader().use { it.readText() },
            )
            val map = HashMap<String, Category>()
            for ((name, words) in table) {
                val category = Category.valueOf(name.uppercase())
                words.forEach { map[normalizeApostrophes(it)] = category }
            }
            UZBEK_KEYWORDS.forEach { (word, category) -> map.putIfAbsent(word, category) }
            return CategoryClassifier(map)
        }

        private val UZBEK_KEYWORDS: Map<String, Category> = buildMap {
            listOf(
                "sport", "zal", "yugurish", "yurish", "sayr", "suzish", "futbol", "mashq", "trenirovka",
                "nonushta", "tushlik", "ovqat", "uxlash", "uyqu", "dush", "tozalash", "velosiped",
                "shifokor", "doktor", "dori", "tahorat", "g'usl", "kir",
            ).forEach { put(it, Category.PHYSICAL) }
            listOf(
                "oila", "ota", "ona", "onam", "otam", "aka", "uka", "opa", "singil", "do'st", "mehmon",
                "to'y", "qo'ng'iroq", "uchrashuv", "bolalar", "farzand", "qarindosh", "qo'shni", "ziyorat", "suhbat",
            ).forEach { put(it, Category.SOCIAL) }
            listOf(
                "ish", "pul", "to'lov", "savdo", "biznes", "hisob", "byudjet", "xarid", "bozor", "sadaqa", "zakot",
            ).forEach { put(it, Category.FINANCIAL) }
            listOf(
                "kitob", "o'qish", "dars", "kurs", "imtihon", "ingliz", "arab", "til", "maktab",
                "universitet", "o'rganish", "dasturlash", "tayyorgarlik",
            ).forEach { put(it, Category.EDUCATIONAL) }
            listOf(
                "namoz", "zikr", "duo", "qur'on", "quron", "tilovat", "ro'za", "tasbeh", "hadis", "tafsir",
                "istig'for", "tahajjud", "salovat",
            ).forEach { put(it, Category.SPIRITUAL) }
        }
    }
}
```

- [ ] **Step 5: Run it to verify it passes**

Run: `./gradlew testDebugUnitTest --tests 'so.mindful.planner.CategoryClassifierTest'`
Expected: PASS (4 tests). If one English assertion fails, open `app/src/main/resources/category_keywords.json` and confirm the word is listed under the expected category. Change the assertion only if the original table differs; do not edit the table.

- [ ] **Step 6: Commit**

```bash
git add app/src/main/resources app/src/main/java/so/mindful/planner/CategoryClassifier.kt app/src/test/java/so/mindful/planner/CategoryClassifierTest.kt
git commit -m "Add keyword category classifier with English and Uzbek tables

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 6: Smart quick-add parser

**Files:**
- Create: `app/src/main/java/so/mindful/planner/parse/SmartAddParser.kt`
- Test: `app/src/test/java/so/mindful/planner/parse/SmartAddParserTest.kt`

**Interfaces:**
- Consumes: `Prayer` (Task 2), `RecurrenceRule`, `IntervalUnit` (Task 3), `Category` (Task 4), `normalizeApostrophes` (Task 5).
- Produces:
  - `enum class TokenKind { REPEAT, PRAYER, TIME, DURATION, DATE, CATEGORY }`
  - `data class Token(kind: TokenKind, range: IntRange, text: String)`
  - `data class ParseResult(title, tokens, date: LocalDate?, prayer: Prayer?, minuteOfDay: Int?, durationMin: Int?, rule: RecurrenceRule?, category: Category?)`
  - `class SmartAddParser(today: () -> LocalDate)` with `fun parse(input: String, disabled: Set<IntRange> = emptySet()): ParseResult`. `today` returns the current Islamic day key. Token ranges index the original input, so the UI can highlight them; passing a token's range in `disabled` turns it back into title text.

- [ ] **Step 1: Write the failing test**

`app/src/test/java/so/mindful/planner/parse/SmartAddParserTest.kt`:

```kotlin
package so.mindful.planner.parse

import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import org.junit.Test
import so.mindful.planner.Category
import so.mindful.planner.IntervalUnit
import so.mindful.planner.RecurrenceRule
import so.mindful.prayer.Prayer

class SmartAddParserTest {
    private val today = LocalDate.of(2026, 10, 13) // Tuesday
    private val parser = SmartAddParser { today }
    private fun p(s: String) = parser.parse(s)

    @Test fun durationAndPrayer() {
        val r = p("read 20 mins after Isha")
        assertThat(r.title).isEqualTo("read")
        assertThat(r.durationMin).isEqualTo(20)
        assertThat(r.prayer).isEqualTo(Prayer.ISHA)
    }

    @Test fun tokenRangesIndexTheOriginalText() {
        val r = p("read 20 mins after Isha")
        assertThat(r.tokens.map { it.kind to it.range }).containsExactly(
            TokenKind.DURATION to 5..11,
            TokenKind.PRAYER to 13..22,
        ).inOrder()
        assertThat(r.tokens[1].text).isEqualTo("after Isha")
    }

    @Test fun everythingAtOnce() {
        val r = p("Gym every Tue Thu Sat after Isha 90 min #physical")
        assertThat(r.title).isEqualTo("Gym")
        assertThat(r.rule).isEqualTo(RecurrenceRule.Weekly(setOf(2, 4, 6)))
        assertThat(r.prayer).isEqualTo(Prayer.ISHA)
        assertThat(r.durationMin).isEqualTo(90)
        assertThat(r.category).isEqualTo(Category.PHYSICAL)
    }

    @Test fun dateAndPmTime() {
        val r = p("Call mom tomorrow at 7pm")
        assertThat(r.title).isEqualTo("Call mom")
        assertThat(r.date).isEqualTo(LocalDate.of(2026, 10, 14))
        assertThat(r.minuteOfDay).isEqualTo(19 * 60)
    }

    @Test fun uzbekDailyAfterFajr() {
        val r = p("Quran har kuni bomdoddan keyin 15 daqiqa")
        assertThat(r.title).isEqualTo("Quran")
        assertThat(r.rule).isEqualTo(RecurrenceRule.Daily)
        assertThat(r.prayer).isEqualTo(Prayer.FAJR)
        assertThat(r.durationMin).isEqualTo(15)
    }

    @Test fun uzbekDateAndTimeKeepTitleApostrophe() {
        val r = p("kitob o'qish ertaga soat 21:30")
        assertThat(r.title).isEqualTo("kitob o'qish")
        assertThat(r.date).isEqualTo(LocalDate.of(2026, 10, 14))
        assertThat(r.minuteOfDay).isEqualTo(21 * 60 + 30)
    }

    @Test fun uzbekPrayerWithNamozi() {
        assertThat(p("Yugurish shomdan keyin 30 daqiqa").prayer).isEqualTo(Prayer.MAGHRIB)
        assertThat(p("Zikr asr namozidan keyin").prayer).isEqualTo(Prayer.ASR)
    }

    @Test fun monthlyRules() {
        assertThat(p("Pay rent every month on the 1st").rule).isEqualTo(RecurrenceRule.MonthlyDate(1))
        assertThat(p("Pay rent every month on the 1st").title).isEqualTo("Pay rent")
        assertThat(p("Jumu'ah prep every 1st friday").rule).isEqualTo(RecurrenceRule.MonthlyFirstWeekday(5))
        assertThat(p("Accounts every last day").rule).isEqualTo(RecurrenceRule.MonthlyLastDay)
        assertThat(p("Budget monthly").rule).isEqualTo(RecurrenceRule.MonthlyDate(13))
    }

    @Test fun intervalRules() {
        assertThat(p("Swim every other week").rule).isEqualTo(RecurrenceRule.EveryN(2, IntervalUnit.WEEKS))
        assertThat(p("Water plants every 3 days").rule).isEqualTo(RecurrenceRule.EveryN(3, IntervalUnit.DAYS))
        assertThat(p("Stretch weekdays").rule).isEqualTo(RecurrenceRule.Weekdays)
        assertThat(p("Review every week").rule).isEqualTo(RecurrenceRule.Weekly(setOf(2)))
    }

    @Test fun weeklyNamedDays() {
        val r = p("Family check-in every sunday after maghrib")
        assertThat(r.title).isEqualTo("Family check-in")
        assertThat(r.rule).isEqualTo(RecurrenceRule.Weekly(setOf(7)))
        assertThat(r.prayer).isEqualTo(Prayer.MAGHRIB)
        assertThat(p("Sadaqa har juma").rule).isEqualTo(RecurrenceRule.Weekly(setOf(5)))
    }

    @Test fun relativeAndAbsoluteDates() {
        assertThat(p("Review notes in 3 days").date).isEqualTo(LocalDate.of(2026, 10, 16))
        assertThat(p("Meeting next week").date).isEqualTo(LocalDate.of(2026, 10, 20))
        assertThat(p("Dentist 15 oct at 10:00").date).isEqualTo(LocalDate.of(2026, 10, 15))
        assertThat(p("Dentist 15 oct at 10:00").minuteOfDay).isEqualTo(600)
        assertThat(p("Dentist 5 oct").date).isEqualTo(LocalDate.of(2027, 10, 5))
        assertThat(p("Visit 3 noyabr").date).isEqualTo(LocalDate.of(2026, 11, 3))
        assertThat(p("Call on friday").date).isEqualTo(LocalDate.of(2026, 10, 16))
        assertThat(p("Call today").date).isEqualTo(today)
    }

    @Test fun durationForms() {
        assertThat(p("Walk 1.5h after asr").durationMin).isEqualTo(90)
        assertThat(p("Deep work 2h 30m after dhuhr").durationMin).isEqualTo(150)
        assertThat(p("Dars 1 soat 30 daqiqa").durationMin).isEqualTo(90)
    }

    @Test fun timeForms() {
        assertThat(p("Run daily at 6am").minuteOfDay).isEqualTo(6 * 60)
        assertThat(p("Tahajjud every day at 3:30").minuteOfDay).isEqualTo(3 * 60 + 30)
        assertThat(p("Lunch 12pm").minuteOfDay).isEqualTo(12 * 60)
    }

    @Test fun invalidTimeStaysInTitle() {
        val r = p("Sleep at 25:00")
        assertThat(r.minuteOfDay).isNull()
        assertThat(r.title).isEqualTo("Sleep at 25:00")
    }

    @Test fun categoryTagWithUzbekApostropheAndPrefix() {
        val r = p("Kurs ishi #ta’limiy")
        assertThat(r.category).isEqualTo(Category.EDUCATIONAL)
        assertThat(r.title).isEqualTo("Kurs ishi")
        assertThat(p("Jog #phys").category).isEqualTo(Category.PHYSICAL)
        assertThat(p("Note #s").category).isNull()
    }

    @Test fun disabledTokenBecomesTitleText() {
        val input = "Read Hadith of Monday"
        val withDate = parser.parse(input)
        assertThat(withDate.date).isEqualTo(LocalDate.of(2026, 10, 19))
        val dateToken = withDate.tokens.single { it.kind == TokenKind.DATE }
        val disabled = parser.parse(input, setOf(dateToken.range))
        assertThat(disabled.date).isNull()
        assertThat(disabled.title).isEqualTo("Read Hadith of Monday")
    }

    @Test fun onlyTokensGiveBlankTitle() {
        assertThat(p("after isha 20 min").title).isEmpty()
    }
}
```

- [ ] **Step 2: Run it to verify it fails**

Run: `./gradlew testDebugUnitTest --tests 'so.mindful.planner.parse.SmartAddParserTest'`
Expected: FAIL — `SmartAddParser` unresolved.

- [ ] **Step 3: Implement `SmartAddParser`**

`app/src/main/java/so/mindful/planner/parse/SmartAddParser.kt`:

```kotlin
package so.mindful.planner.parse

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt
import so.mindful.planner.Category
import so.mindful.planner.IntervalUnit
import so.mindful.planner.RecurrenceRule
import so.mindful.planner.normalizeApostrophes
import so.mindful.prayer.Prayer

enum class TokenKind { REPEAT, PRAYER, TIME, DURATION, DATE, CATEGORY }

data class Token(val kind: TokenKind, val range: IntRange, val text: String)

data class ParseResult(
    val title: String,
    val tokens: List<Token>,
    val date: LocalDate?,
    val prayer: Prayer?,
    val minuteOfDay: Int?,
    val durationMin: Int?,
    val rule: RecurrenceRule?,
    val category: Category?,
)

/**
 * Todoist-style parser for one line of English or Uzbek (Latin).
 * Each kind is recognised at most once; rules are tried in [RULES] order and the
 * first non-overlapping, non-disabled, valid match of a kind wins.
 */
class SmartAddParser(private val today: () -> LocalDate) {

    fun parse(input: String, disabled: Set<IntRange> = emptySet()): ParseResult {
        val text = normalizeApostrophes(input)
        val now = today()
        val accepted = mutableListOf<Accepted>()
        for (rule in RULES) {
            if (accepted.any { it.kind == rule.kind }) continue
            for (match in rule.regex.findAll(text)) {
                val range = match.range
                if (range in disabled) continue
                if (accepted.any { it.range.first <= range.last && range.first <= it.range.last }) continue
                val value = rule.build(match, now) ?: continue
                accepted += Accepted(rule.kind, range, value)
                break
            }
        }

        val date = accepted.firstValue<Value.Date>()?.date
        val spec = accepted.firstValue<Value.Repeat>()?.spec
        val base = date ?: now
        val rule = when (spec) {
            null -> null
            is RuleSpec.Concrete -> spec.rule
            RuleSpec.WeeklyOnStart -> RecurrenceRule.Weekly(setOf(base.dayOfWeek.value))
            RuleSpec.MonthlyOnStart -> RecurrenceRule.MonthlyDate(base.dayOfMonth)
        }

        val title = buildString {
            input.forEachIndexed { i, c -> if (accepted.none { i in it.range }) append(c) }
        }.replace(WHITESPACE, " ").trim().trim(',', '.', ';', '-', ' ')

        return ParseResult(
            title = title,
            tokens = accepted.sortedBy { it.range.first }.map { Token(it.kind, it.range, input.substring(it.range)) },
            date = date,
            prayer = accepted.firstValue<Value.PrayerV>()?.prayer,
            minuteOfDay = accepted.firstValue<Value.Time>()?.minuteOfDay,
            durationMin = accepted.firstValue<Value.Duration>()?.minutes,
            rule = rule,
            category = accepted.firstValue<Value.Cat>()?.category,
        )
    }

    private sealed interface RuleSpec {
        data class Concrete(val rule: RecurrenceRule) : RuleSpec
        data object WeeklyOnStart : RuleSpec
        data object MonthlyOnStart : RuleSpec
    }

    private sealed interface Value {
        data class Repeat(val spec: RuleSpec) : Value
        data class PrayerV(val prayer: Prayer) : Value
        data class Time(val minuteOfDay: Int) : Value
        data class Duration(val minutes: Int) : Value
        data class Date(val date: LocalDate) : Value
        data class Cat(val category: Category) : Value
    }

    private data class Accepted(val kind: TokenKind, val range: IntRange, val value: Value)

    private inline fun <reified T : Value> List<Accepted>.firstValue(): T? =
        firstNotNullOfOrNull { it.value as? T }

    private class Rule(val kind: TokenKind, pattern: String, val build: (MatchResult, LocalDate) -> Value?) {
        val regex = Regex(pattern)
    }

    private companion object {
        val WHITESPACE = Regex("\\s+")
        const val B = "(?<![\\p{L}\\d'])"
        const val E = "(?![\\p{L}\\d'])"
        const val WD_EN = "mon(?:day)?|tue(?:s(?:day)?)?|wed(?:nesday)?|thu(?:r(?:s(?:day)?)?)?|fri(?:day)?|sat(?:urday)?|sun(?:day)?"
        const val WD_UZ = "dushanba|seshanba|chorshanba|payshanba|yakshanba|shanba|juma"
        const val MON_EN = "jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|june?|july?|aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?"
        const val MON_UZ = "yanvar|fevral|mart|aprel|iyun|iyul|avgust|sentabr|oktabr|noyabr|dekabr"
        const val PR_EN = "fajr|fajer|subh|dhuhr|duhr|zuhr|dhuhur|asr|maghrib|magrib|isha|ishaa"
        const val PR_UZ = "bomdod|peshin|asr|shom|xufton|hufton"
        const val WDI_EN = "(?:$WD_EN)$E"
        const val WDI_UZ = "(?:$WD_UZ)$E"

        fun weekday(word: String): Int = when (word) {
            "dushanba" -> 1; "seshanba" -> 2; "chorshanba" -> 3; "payshanba" -> 4
            "juma" -> 5; "shanba" -> 6; "yakshanba" -> 7
            else -> when (word.take(3)) {
                "mon" -> 1; "tue" -> 2; "wed" -> 3; "thu" -> 4; "fri" -> 5; "sat" -> 6; else -> 7
            }
        }

        fun month(word: String): Int = when (word) {
            "yanvar" -> 1; "fevral" -> 2; "mart" -> 3; "aprel" -> 4; "iyun" -> 6; "iyul" -> 7
            "avgust" -> 8; "sentabr" -> 9; "oktabr" -> 10; "noyabr" -> 11; "dekabr" -> 12
            else -> listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")
                .indexOf(word.take(3)) + 1
        }

        fun prayer(word: String): Prayer = when (word) {
            "fajr", "fajer", "subh", "bomdod" -> Prayer.FAJR
            "dhuhr", "duhr", "zuhr", "dhuhur", "peshin" -> Prayer.DHUHR
            "asr" -> Prayer.ASR
            "maghrib", "magrib", "shom" -> Prayer.MAGHRIB
            else -> Prayer.ISHA
        }

        fun weekdays(list: String): Set<Int> = Regex("\\p{L}+").findAll(list).map { it.value }
            .filter { it != "and" && it != "va" }.map(::weekday).toSet()

        fun clock(hour: Int, minute: Int, ampm: String?): Value? {
            var h = hour
            when (ampm) {
                "pm" -> if (h in 1..11) h += 12
                "am" -> if (h == 12) h = 0
            }
            if (ampm != null && hour !in 1..12) return null
            return if (h in 0..23 && minute in 0..59) Value.Time(h * 60 + minute) else null
        }

        fun duration(minutes: Int): Value? = if (minutes in 1..1440) Value.Duration(minutes) else null

        fun absoluteDate(day: Int, month: Int, today: LocalDate): Value? {
            if (month !in 1..12) return null
            val date = runCatching { LocalDate.of(today.year, month, day) }.getOrNull() ?: return null
            return Value.Date(if (date < today) date.plusYears(1) else date)
        }

        fun nextWeekday(today: LocalDate, iso: Int, strictlyAfter: Boolean): LocalDate {
            val dow = DayOfWeek.of(iso)
            return today.with(if (strictlyAfter) TemporalAdjusters.next(dow) else TemporalAdjusters.nextOrSame(dow))
        }

        fun g(m: MatchResult, i: Int): String? = m.groups[i]?.value

        val RULES: List<Rule> = listOf(
            // REPEAT
            Rule(TokenKind.REPEAT, "${B}(?:every\\s+(?:1st|first)\\s+($WD_EN|$WD_UZ)|har\\s+oyning\\s+birinchi\\s+($WD_UZ)(?:si)?)$E") { m, _ ->
                Value.Repeat(RuleSpec.Concrete(RecurrenceRule.MonthlyFirstWeekday(weekday(g(m, 1) ?: g(m, 2)!!))))
            },
            Rule(TokenKind.REPEAT, "${B}(?:every\\s+(?:month\\s+on\\s+the\\s+)?last\\s+day(?:\\s+of\\s+(?:the\\s+)?month)?|har\\s+oyning\\s+oxirgi\\s+kuni)$E") { _, _ ->
                Value.Repeat(RuleSpec.Concrete(RecurrenceRule.MonthlyLastDay))
            },
            Rule(TokenKind.REPEAT, "${B}(?:every\\s+month\\s+on\\s+the\\s+(\\d{1,2})(?:st|nd|rd|th)?|every\\s+(\\d{1,2})(?:st|nd|rd|th)\\s+of\\s+(?:the\\s+)?month|har\\s+oyning\\s+(\\d{1,2})(?:-kuni)?)$E") { m, _ ->
                val n = (g(m, 1) ?: g(m, 2) ?: g(m, 3))!!.toInt()
                if (n in 1..31) Value.Repeat(RuleSpec.Concrete(RecurrenceRule.MonthlyDate(n))) else null
            },
            Rule(TokenKind.REPEAT, "${B}(?:every\\s+other\\s+(day|week)|every\\s+(\\d{1,3})\\s+(days?|weeks?)|har\\s+(\\d{1,3})\\s+(kunda|haftada))$E") { m, _ ->
                val n = (g(m, 2) ?: g(m, 4))?.toInt() ?: 2
                val unitWord = g(m, 1) ?: g(m, 3) ?: g(m, 5)!!
                val unit = if (unitWord.startsWith("day") || unitWord == "kunda") IntervalUnit.DAYS else IntervalUnit.WEEKS
                if (n >= 1) Value.Repeat(RuleSpec.Concrete(RecurrenceRule.EveryN(n, unit))) else null
            },
            Rule(TokenKind.REPEAT, "${B}(?:every\\s+(?:weekday|workday)|weekdays|ish\\s+kunlari)$E") { _, _ ->
                Value.Repeat(RuleSpec.Concrete(RecurrenceRule.Weekdays))
            },
            Rule(TokenKind.REPEAT, "${B}(?:every\\s*day|daily|har\\s+kuni)$E") { _, _ ->
                Value.Repeat(RuleSpec.Concrete(RecurrenceRule.Daily))
            },
            Rule(TokenKind.REPEAT, "${B}every\\s+($WDI_EN(?:(?:\\s*,\\s*|\\s+and\\s+|\\s+)$WDI_EN)*)") { m, _ ->
                Value.Repeat(RuleSpec.Concrete(RecurrenceRule.Weekly(weekdays(g(m, 1)!!))))
            },
            Rule(TokenKind.REPEAT, "${B}har\\s+($WDI_UZ(?:(?:\\s*,\\s*|\\s+va\\s+|\\s+)$WDI_UZ)*)") { m, _ ->
                Value.Repeat(RuleSpec.Concrete(RecurrenceRule.Weekly(weekdays(g(m, 1)!!))))
            },
            Rule(TokenKind.REPEAT, "${B}(?:every\\s+week|weekly|har\\s+hafta)$E") { _, _ -> Value.Repeat(RuleSpec.WeeklyOnStart) },
            Rule(TokenKind.REPEAT, "${B}(?:every\\s+month|monthly|har\\s+oy)$E") { _, _ -> Value.Repeat(RuleSpec.MonthlyOnStart) },

            // PRAYER
            Rule(TokenKind.PRAYER, "${B}after\\s+($PR_EN)(?:\\s+prayer)?$E") { m, _ -> Value.PrayerV(prayer(g(m, 1)!!)) },
            Rule(TokenKind.PRAYER, "${B}($PR_UZ)(?:\\s+namozi)?dan\\s+keyin$E") { m, _ -> Value.PrayerV(prayer(g(m, 1)!!)) },

            // TIME
            Rule(TokenKind.TIME, "${B}(?:at|@)\\s*(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?$E") { m, _ ->
                clock(g(m, 1)!!.toInt(), g(m, 2)?.toInt() ?: 0, g(m, 3))
            },
            Rule(TokenKind.TIME, "${B}soat\\s+(\\d{1,2})(?::(\\d{2}))?(?:\\s*(?:da|ga))?$E") { m, _ ->
                clock(g(m, 1)!!.toInt(), g(m, 2)?.toInt() ?: 0, null)
            },
            Rule(TokenKind.TIME, "${B}(\\d{1,2}):(\\d{2})\\s*(am|pm)?$E") { m, _ ->
                clock(g(m, 1)!!.toInt(), g(m, 2)!!.toInt(), g(m, 3))
            },
            Rule(TokenKind.TIME, "${B}(\\d{1,2})\\s*(am|pm)$E") { m, _ -> clock(g(m, 1)!!.toInt(), 0, g(m, 2)) },

            // DURATION
            Rule(TokenKind.DURATION, "${B}(?:for\\s+)?(\\d{1,2})\\s*h(?:ours?|rs?)?\\s*(?:and\\s+)?(\\d{1,2})\\s*m(?:in(?:ute)?s?)?$E") { m, _ ->
                duration(g(m, 1)!!.toInt() * 60 + g(m, 2)!!.toInt())
            },
            Rule(TokenKind.DURATION, "${B}(\\d{1,2})\\s*soat\\s+(\\d{1,2})\\s*(?:daqiqa|daq|min)$E") { m, _ ->
                duration(g(m, 1)!!.toInt() * 60 + g(m, 2)!!.toInt())
            },
            Rule(TokenKind.DURATION, "${B}(?:for\\s+)?(\\d{1,2}(?:[.,]\\d{1,2})?)\\s*(?:hours?|hrs?|h|soat)$E") { m, _ ->
                duration((g(m, 1)!!.replace(',', '.').toDouble() * 60).roundToInt())
            },
            Rule(TokenKind.DURATION, "${B}(?:for\\s+)?(\\d{1,4})\\s*(?:minutes?|mins?|m|daqiqa|daq)$E") { m, _ ->
                duration(g(m, 1)!!.toInt())
            },

            // DATE
            Rule(TokenKind.DATE, "${B}(?:day\\s+after\\s+tomorrow|indinga)$E") { _, t -> Value.Date(t.plusDays(2)) },
            Rule(TokenKind.DATE, "${B}(?:today|bugun)$E") { _, t -> Value.Date(t) },
            Rule(TokenKind.DATE, "${B}(?:tomorrow|tmrw|ertaga)$E") { _, t -> Value.Date(t.plusDays(1)) },
            Rule(TokenKind.DATE, "${B}(?:next\\s+week|keyingi\\s+haftada|keyingi\\s+hafta)$E") { _, t -> Value.Date(t.plusDays(7)) },
            Rule(TokenKind.DATE, "${B}(?:in\\s+(\\d{1,3})\\s+days?|(\\d{1,3})\\s+kundan\\s+keyin)$E") { m, t ->
                Value.Date(t.plusDays((g(m, 1) ?: g(m, 2))!!.toLong()))
            },
            Rule(TokenKind.DATE, "${B}(?:on\\s+)?(next\\s+)?($WD_EN)$E") { m, t ->
                Value.Date(nextWeekday(t, weekday(g(m, 2)!!), strictlyAfter = g(m, 1) != null))
            },
            Rule(TokenKind.DATE, "${B}($WD_UZ)(?:\\s+kuni)?$E") { m, t ->
                Value.Date(nextWeekday(t, weekday(g(m, 1)!!), strictlyAfter = false))
            },
            Rule(TokenKind.DATE, "${B}(?:on\\s+)?(\\d{1,2})(?:st|nd|rd|th)?[\\s-]+(?:of\\s+)?($MON_EN|$MON_UZ)$E") { m, t ->
                absoluteDate(g(m, 1)!!.toInt(), month(g(m, 2)!!), t)
            },
            Rule(TokenKind.DATE, "${B}(?:on\\s+)?($MON_EN|$MON_UZ)\\s+(\\d{1,2})(?:st|nd|rd|th)?$E") { m, t ->
                absoluteDate(g(m, 2)!!.toInt(), month(g(m, 1)!!), t)
            },

            // CATEGORY
            Rule(TokenKind.CATEGORY, "#([\\p{L}']+)") { m, _ -> categoryFor(g(m, 1)!!)?.let { Value.Cat(it) } },
        )

        val CATEGORY_NAMES: Map<String, Category> = mapOf(
            "physical" to Category.PHYSICAL, "jismoniy" to Category.PHYSICAL,
            "social" to Category.SOCIAL, "ijtimoiy" to Category.SOCIAL,
            "financial" to Category.FINANCIAL, "moliyaviy" to Category.FINANCIAL,
            "educational" to Category.EDUCATIONAL, "ta'limiy" to Category.EDUCATIONAL,
            "spiritual" to Category.SPIRITUAL, "ma'naviy" to Category.SPIRITUAL,
        )

        fun categoryFor(word: String): Category? {
            if (word.length < 3) return null
            return CATEGORY_NAMES.filterKeys { it.startsWith(word) }.values.toSet().singleOrNull()
        }
    }
}
```

- [ ] **Step 4: Run it to verify it passes**

Run: `./gradlew testDebugUnitTest --tests 'so.mindful.planner.parse.SmartAddParserTest'`
Expected: PASS (17 tests). If a case fails, fix the regex in `RULES` for that case and rerun the **whole** class, because rule order makes cases interact.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/so/mindful/planner/parse/SmartAddParser.kt app/src/test/java/so/mindful/planner/parse/SmartAddParserTest.kt
git commit -m "Add Todoist-style smart quick-add parser for English and Uzbek

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 7: Quick-add defaults resolver

**Files:**
- Create: `app/src/main/java/so/mindful/planner/parse/QuickAddResolver.kt`
- Test: `app/src/test/java/so/mindful/planner/parse/QuickAddResolverTest.kt`

**Interfaces:**
- Consumes: `ParseResult` (Task 6), `CategoryClassifier` (Task 5), `Anchor`, `Category` (Task 4), `RecurrenceRule` (Task 3), `Prayer` (Task 2).
- Produces:
  - `data class QuickAddContext(today: LocalDate, nextPrayer: Prayer?, lastDurationFor: (String) -> Int?, lastCategoryFor: (String) -> Category?)`
  - `data class Draft(title, category, anchor, durationMin, rule, startDate)`
  - `class QuickAddResolver(classifier: CategoryClassifier)` with `fun resolve(parse: ParseResult, ctx: QuickAddContext): Draft?` (null when the title is blank) and `DEFAULT_DURATION_MIN = 30`

- [ ] **Step 1: Write the failing test**

`app/src/test/java/so/mindful/planner/parse/QuickAddResolverTest.kt`:

```kotlin
package so.mindful.planner.parse

import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import org.junit.Test
import so.mindful.planner.Anchor
import so.mindful.planner.Category
import so.mindful.planner.CategoryClassifier
import so.mindful.planner.RecurrenceRule
import so.mindful.prayer.Prayer

class QuickAddResolverTest {
    private val today = LocalDate.of(2026, 10, 13)
    private val parser = SmartAddParser { today }
    private val resolver = QuickAddResolver(CategoryClassifier.load())
    private val ctx = QuickAddContext(
        today = today,
        nextPrayer = Prayer.FAJR,
        lastDurationFor = { if (it.equals("Gym", ignoreCase = true)) 90 else null },
        lastCategoryFor = { if (it == "Xyzzy") Category.FINANCIAL else null },
    )
    private fun r(s: String) = resolver.resolve(parser.parse(s), ctx)

    @Test fun defaultsToNextPrayerOnceTodayAndThirtyMinutes() {
        val d = r("Zzz plan")!!
        assertThat(d.anchor).isEqualTo(Anchor.AfterPrayer(Prayer.FAJR))
        assertThat(d.rule).isEqualTo(RecurrenceRule.Once(today))
        assertThat(d.startDate).isEqualTo(today)
        assertThat(d.durationMin).isEqualTo(QuickAddResolver.DEFAULT_DURATION_MIN)
        assertThat(d.category).isEqualTo(Category.SPIRITUAL)
    }

    @Test fun fixedTimeBeatsPrayer() {
        assertThat(r("Call after isha at 21:00")!!.anchor).isEqualTo(Anchor.Fixed(21 * 60))
    }

    @Test fun reusesLastDurationForSameTitle() {
        assertThat(r("Gym")!!.durationMin).isEqualTo(90)
        assertThat(r("Gym 45 min")!!.durationMin).isEqualTo(45)
    }

    @Test fun categoryPrecedence() {
        assertThat(r("Gym #social")!!.category).isEqualTo(Category.SOCIAL)
        assertThat(r("Gym")!!.category).isEqualTo(Category.PHYSICAL)
        assertThat(r("Xyzzy")!!.category).isEqualTo(Category.FINANCIAL)
    }

    @Test fun dateBecomesStartAndOnceDate() {
        val d = r("Dentist tomorrow")!!
        assertThat(d.startDate).isEqualTo(today.plusDays(1))
        assertThat(d.rule).isEqualTo(RecurrenceRule.Once(today.plusDays(1)))
        val weekly = r("Gym every sat")!!
        assertThat(weekly.startDate).isEqualTo(today)
        assertThat(weekly.rule).isEqualTo(RecurrenceRule.Weekly(setOf(6)))
    }

    @Test fun blankTitleYieldsNoDraft() {
        assertThat(r("after isha 20 min")).isNull()
        assertThat(r("   ")).isNull()
    }
}
```

- [ ] **Step 2: Run it to verify it fails**

Run: `./gradlew testDebugUnitTest --tests 'so.mindful.planner.parse.QuickAddResolverTest'`
Expected: FAIL — `QuickAddResolver` unresolved.

- [ ] **Step 3: Implement the resolver**

`app/src/main/java/so/mindful/planner/parse/QuickAddResolver.kt`:

```kotlin
package so.mindful.planner.parse

import java.time.LocalDate
import so.mindful.planner.Anchor
import so.mindful.planner.Category
import so.mindful.planner.CategoryClassifier
import so.mindful.planner.RecurrenceRule
import so.mindful.prayer.Prayer

data class QuickAddContext(
    val today: LocalDate,
    val nextPrayer: Prayer?,
    val lastDurationFor: (String) -> Int?,
    val lastCategoryFor: (String) -> Category?,
)

data class Draft(
    val title: String,
    val category: Category,
    val anchor: Anchor,
    val durationMin: Int,
    val rule: RecurrenceRule,
    val startDate: LocalDate,
)

class QuickAddResolver(private val classifier: CategoryClassifier) {

    fun resolve(parse: ParseResult, ctx: QuickAddContext): Draft? {
        val title = parse.title.trim()
        if (title.isEmpty()) return null
        val startDate = parse.date ?: ctx.today
        val anchor = parse.minuteOfDay?.let { Anchor.Fixed(it) }
            ?: parse.prayer?.let { Anchor.AfterPrayer(it) }
            ?: Anchor.AfterPrayer(ctx.nextPrayer ?: Prayer.FAJR)
        return Draft(
            title = title,
            category = parse.category
                ?: classifier.classify(title)
                ?: ctx.lastCategoryFor(title)
                ?: Category.SPIRITUAL,
            anchor = anchor,
            durationMin = parse.durationMin ?: ctx.lastDurationFor(title) ?: DEFAULT_DURATION_MIN,
            rule = parse.rule ?: RecurrenceRule.Once(startDate),
            startDate = startDate,
        )
    }

    companion object {
        const val DEFAULT_DURATION_MIN = 30
    }
}
```

- [ ] **Step 4: Run it to verify it passes**

Run: `./gradlew testDebugUnitTest --tests 'so.mindful.planner.parse.QuickAddResolverTest'`
Expected: PASS (6 tests).

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/so/mindful/planner/parse/QuickAddResolver.kt app/src/test/java/so/mindful/planner/parse/QuickAddResolverTest.kt
git commit -m "Add quick-add resolver with smart defaults

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 8: Habit statistics

**Files:**
- Create: `app/src/main/java/so/mindful/planner/HabitStats.kt`
- Test: `app/src/test/java/so/mindful/planner/HabitStatsTest.kt`

**Interfaces:**
- Consumes: `Activity` (Task 4).
- Produces: `data class HabitCell(date, scheduled, done)`, `data class HabitSummary(activity, cells, percent, streak, best)`, `object HabitStats { fun summarize(activity, doneDates: Set<LocalDate>, today, windowDays = 60): HabitSummary }`

- [ ] **Step 1: Write the failing test**

`app/src/test/java/so/mindful/planner/HabitStatsTest.kt`:

```kotlin
package so.mindful.planner

import com.google.common.truth.Truth.assertThat
import java.time.Instant
import java.time.LocalDate
import org.junit.Test
import so.mindful.prayer.Prayer

class HabitStatsTest {
    private val today = LocalDate.of(2026, 10, 13) // Tuesday
    private fun d(s: String) = LocalDate.parse(s)
    private fun habit(rule: RecurrenceRule) = Activity(
        1, "Dhikr", Category.SPIRITUAL, Anchor.AfterPrayer(Prayer.FAJR), 15, rule,
        d("2026-09-01"), null, 0, Instant.EPOCH,
    )

    @Test
    fun cellsCoverTheWindowEndingToday() {
        val s = HabitStats.summarize(habit(RecurrenceRule.Daily), emptySet(), today)
        assertThat(s.cells).hasSize(60)
        assertThat(s.cells.first().date).isEqualTo(d("2026-08-15"))
        assertThat(s.cells.last().date).isEqualTo(today)
        assertThat(s.cells.first().scheduled).isFalse() // before the start date
    }

    @Test
    fun streakIgnoresAnUnfinishedToday() {
        val done = setOf(d("2026-10-10"), d("2026-10-11"), d("2026-10-12"))
        val s = HabitStats.summarize(habit(RecurrenceRule.Daily), done, today)
        assertThat(s.streak).isEqualTo(3)
        assertThat(s.best).isEqualTo(3)
    }

    @Test
    fun bestStreakComesFromHistory() {
        val done = (1..5).map { d("2026-09-0$it") }.toSet() + d("2026-10-12")
        val s = HabitStats.summarize(habit(RecurrenceRule.Daily), done, today)
        assertThat(s.streak).isEqualTo(1)
        assertThat(s.best).isEqualTo(5)
    }

    @Test
    fun percentIsDoneOverScheduledExcludingUnfinishedToday() {
        val done = (1..5).map { d("2026-09-0$it") }.toSet() + setOf(d("2026-10-10"), d("2026-10-11"), d("2026-10-12"))
        val s = HabitStats.summarize(habit(RecurrenceRule.Daily), done, today)
        assertThat(s.percent).isEqualTo(19) // 8 of 42 (Sep 1 … Oct 12)
    }

    @Test
    fun unscheduledDaysNeitherCountNorBreakStreak() {
        val rule = RecurrenceRule.Weekly(setOf(2, 4)) // Tue, Thu
        val done = setOf(d("2026-10-06"), d("2026-10-08"), d("2026-10-13"))
        val s = HabitStats.summarize(habit(rule), done, today)
        assertThat(s.streak).isEqualTo(3)
        assertThat(s.cells.single { it.date == d("2026-10-07") }.scheduled).isFalse()
    }
}
```

- [ ] **Step 2: Run it to verify it fails**

Run: `./gradlew testDebugUnitTest --tests 'so.mindful.planner.HabitStatsTest'`
Expected: FAIL — `HabitStats` unresolved.

- [ ] **Step 3: Implement `HabitStats`**

`app/src/main/java/so/mindful/planner/HabitStats.kt`:

```kotlin
package so.mindful.planner

import java.time.LocalDate
import kotlin.math.roundToInt

data class HabitCell(val date: LocalDate, val scheduled: Boolean, val done: Boolean)

data class HabitSummary(
    val activity: Activity,
    val cells: List<HabitCell>,
    val percent: Int,
    val streak: Int,
    val best: Int,
)

object HabitStats {

    fun summarize(activity: Activity, doneDates: Set<LocalDate>, today: LocalDate, windowDays: Int = 60): HabitSummary {
        val cells = (windowDays - 1 downTo 0).map { back ->
            val date = today.minusDays(back.toLong())
            HabitCell(date, activity.occursOn(date), date in doneDates)
        }

        // Today counts only once it is done, so an unfinished today never lowers the numbers.
        val counted = cells.filter { it.scheduled && (it.date != today || it.done) }
        val percent = if (counted.isEmpty()) 0 else (counted.count { it.done } * 100.0 / counted.size).roundToInt()

        var streak = 0
        var date = today
        while (date >= activity.startDate) {
            if (activity.occursOn(date)) {
                when {
                    date in doneDates -> streak++
                    date != today -> break
                }
            }
            date = date.minusDays(1)
        }

        var best = 0
        var run = 0
        date = activity.startDate
        while (date <= today) {
            if (activity.occursOn(date)) {
                when {
                    date in doneDates -> { run++; best = maxOf(best, run) }
                    date != today -> run = 0
                }
            }
            date = date.plusDays(1)
        }

        return HabitSummary(activity, cells, percent, streak, best)
    }
}
```

- [ ] **Step 4: Run it to verify it passes**

Run: `./gradlew testDebugUnitTest --tests 'so.mindful.planner.HabitStatsTest'`
Expected: PASS (5 tests).

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/so/mindful/planner/HabitStats.kt app/src/test/java/so/mindful/planner/HabitStatsTest.kt
git commit -m "Add habit strip, completion percentage and streak maths

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 9: Stats calculator

**Files:**
- Create: `app/src/main/java/so/mindful/planner/StatsCalculator.kt`
- Test: `app/src/test/java/so/mindful/planner/StatsCalculatorTest.kt`

**Interfaces:**
- Consumes: `Activity`, `Category` (Task 4).
- Produces:
  - `enum class StatsWindow(days: Int) { WEEK(7), MONTH(30), QUARTER(90) }`
  - `data class DoneOccurrence(activityId: Long, date: LocalDate)`
  - `data class CategoryStats(category, minutes, previousMinutes, score: Double, previousScore: Double, changePercent: Int?, daily: List<Int>)` — `changePercent == null` means "new"
  - `data class StatsSummary(window, sessions, minutes, dailyAverage, categories: List<CategoryStats>, shifts: List<CategoryStats>)`
  - `object StatsCalculator { fun compute(window, today, activities: Map<Long, Activity>, done: List<DoneOccurrence>): StatsSummary }`

- [ ] **Step 1: Write the failing test**

`app/src/test/java/so/mindful/planner/StatsCalculatorTest.kt`:

```kotlin
package so.mindful.planner

import com.google.common.truth.Truth.assertThat
import java.time.Instant
import java.time.LocalDate
import org.junit.Test
import so.mindful.prayer.Prayer

class StatsCalculatorTest {
    private val today = LocalDate.of(2026, 10, 13)
    private fun d(s: String) = LocalDate.parse(s)
    private fun act(id: Long, category: Category, minutes: Int) = Activity(
        id, "a$id", category, Anchor.AfterPrayer(Prayer.ISHA), minutes, RecurrenceRule.Daily,
        d("2026-01-01"), null, 0, Instant.EPOCH,
    )
    private val gym = act(1, Category.PHYSICAL, 90)
    private val dhikr = act(2, Category.SPIRITUAL, 30)
    private val activities = mapOf(1L to gym, 2L to dhikr)
    private val done = listOf(
        DoneOccurrence(1, d("2026-10-10")), DoneOccurrence(1, d("2026-10-12")),
        DoneOccurrence(2, d("2026-10-13")),
        DoneOccurrence(1, d("2026-10-01")), // previous week
        DoneOccurrence(1, d("2026-09-01")), // outside both windows
    )
    private val s = StatsCalculator.compute(StatsWindow.WEEK, today, activities, done)
    private fun cat(c: Category) = s.categories.single { it.category == c }

    @Test fun tiles() {
        assertThat(s.sessions).isEqualTo(3)
        assertThat(s.minutes).isEqualTo(210)
        assertThat(s.dailyAverage).isEqualTo(30)
    }

    @Test fun perCategoryMinutesAndChange() {
        assertThat(cat(Category.PHYSICAL).minutes).isEqualTo(180)
        assertThat(cat(Category.PHYSICAL).previousMinutes).isEqualTo(90)
        assertThat(cat(Category.PHYSICAL).changePercent).isEqualTo(100)
        assertThat(cat(Category.SPIRITUAL).changePercent).isNull()
        assertThat(cat(Category.SOCIAL).changePercent).isEqualTo(0)
    }

    @Test fun scoresScaleLargestAxisToTen() {
        assertThat(cat(Category.PHYSICAL).score).isEqualTo(10.0)
        assertThat(cat(Category.PHYSICAL).previousScore).isEqualTo(5.0)
        assertThat(cat(Category.SPIRITUAL).score).isEqualTo(1.7)
    }

    @Test fun dailySeriesHasOneValuePerDay() {
        assertThat(cat(Category.PHYSICAL).daily).containsExactly(0, 0, 0, 90, 0, 90, 0).inOrder()
    }

    @Test fun shiftsPutNewFirstThenLargestChange() {
        assertThat(s.shifts.map { it.category }.take(2)).containsExactly(Category.SPIRITUAL, Category.PHYSICAL).inOrder()
        assertThat(s.categories.map { it.category }).containsExactlyElementsIn(Category.entries).inOrder()
    }

    @Test fun emptyDataIsAllZero() {
        val empty = StatsCalculator.compute(StatsWindow.MONTH, today, activities, emptyList())
        assertThat(empty.minutes).isEqualTo(0)
        assertThat(empty.categories.all { it.score == 0.0 && it.changePercent == 0 }).isTrue()
    }
}
```

- [ ] **Step 2: Run it to verify it fails**

Run: `./gradlew testDebugUnitTest --tests 'so.mindful.planner.StatsCalculatorTest'`
Expected: FAIL — `StatsCalculator` unresolved.

- [ ] **Step 3: Implement `StatsCalculator`**

`app/src/main/java/so/mindful/planner/StatsCalculator.kt`:

```kotlin
package so.mindful.planner

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToInt

enum class StatsWindow(val days: Int) { WEEK(7), MONTH(30), QUARTER(90) }

data class DoneOccurrence(val activityId: Long, val date: LocalDate)

data class CategoryStats(
    val category: Category,
    val minutes: Int,
    val previousMinutes: Int,
    val score: Double,
    val previousScore: Double,
    /** Percent change against the previous window; null means "new" (previous was zero). */
    val changePercent: Int?,
    val daily: List<Int>,
)

data class StatsSummary(
    val window: StatsWindow,
    val sessions: Int,
    val minutes: Int,
    val dailyAverage: Int,
    val categories: List<CategoryStats>,
    val shifts: List<CategoryStats>,
)

object StatsCalculator {

    fun compute(
        window: StatsWindow,
        today: LocalDate,
        activities: Map<Long, Activity>,
        done: List<DoneOccurrence>,
    ): StatsSummary {
        val n = window.days
        val currentStart = today.minusDays(n - 1L)
        val previousStart = today.minusDays(2L * n - 1)
        val previousEnd = today.minusDays(n.toLong())

        val current = done.filter { it.date in currentStart..today }.mapNotNull { o -> activities[o.activityId]?.let { o to it } }
        val previous = done.filter { it.date in previousStart..previousEnd }.mapNotNull { activities[it.activityId] }

        val curMinutes = Category.entries.associateWith { c -> current.filter { it.second.category == c }.sumOf { it.second.durationMin } }
        val prevMinutes = Category.entries.associateWith { c -> previous.filter { it.category == c }.sumOf { it.durationMin } }
        val max = (curMinutes.values + prevMinutes.values).maxOrNull() ?: 0

        fun score(minutes: Int) = if (max == 0) 0.0 else (minutes * 100.0 / max).roundToInt() / 10.0

        val categories = Category.entries.map { c ->
            val cur = curMinutes.getValue(c)
            val prev = prevMinutes.getValue(c)
            val daily = IntArray(n)
            current.filter { it.second.category == c }.forEach { (o, a) ->
                daily[ChronoUnit.DAYS.between(currentStart, o.date).toInt()] += a.durationMin
            }
            CategoryStats(
                category = c,
                minutes = cur,
                previousMinutes = prev,
                score = score(cur),
                previousScore = score(prev),
                changePercent = when {
                    prev == 0 && cur > 0 -> null
                    prev == 0 -> 0
                    else -> ((cur - prev) * 100.0 / prev).roundToInt()
                },
                daily = daily.toList(),
            )
        }

        val shifts = categories.sortedWith(
            compareBy<CategoryStats> { if (it.changePercent == null) 0 else 1 }
                .thenByDescending { abs(it.changePercent ?: 0) },
        )

        val minutes = curMinutes.values.sum()
        return StatsSummary(window, current.size, minutes, minutes / n, categories, shifts)
    }
}
```

- [ ] **Step 4: Run it to verify it passes**

Run: `./gradlew testDebugUnitTest --tests 'so.mindful.planner.StatsCalculatorTest'`
Expected: PASS (6 tests).

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/so/mindful/planner/StatsCalculator.kt app/src/test/java/so/mindful/planner/StatsCalculatorTest.kt
git commit -m "Add 5-axis stats calculator with window comparison

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 10: Room database and repositories

**Files:**
- Create: `app/src/main/java/so/mindful/data/db/Entities.kt`, `Converters.kt`, `Daos.kt`, `MindfulDatabase.kt`, `Mappers.kt`
- Create: `app/src/main/java/so/mindful/data/PlannerRepository.kt`, `app/src/main/java/so/mindful/data/BookRepository.kt`
- Create: `app/src/main/java/so/mindful/di/DataModule.kt`
- Test: `app/src/test/java/so/mindful/data/PlannerRepositoryTest.kt`, `app/src/test/java/so/mindful/data/BookRepositoryTest.kt`
- Generated: `app/schemas/so.mindful.data.db.MindfulDatabase/1.json` (commit it)

**Interfaces:**
- Consumes: `Activity`, `Anchor`, `Category`, `OccurrenceOverride`, `OccurrenceStatus` (Task 4); `RuleJson` (Task 3); `Prayer` (Task 2); `LocalDateSerializer`, `InstantSerializer` (Task 2).
- Produces:
  - `@Serializable` Room entities `ActivityEntity`, `OccurrenceOverrideEntity`, `PrayerLogEntity`, `BookEntity`
  - DAOs `ActivityDao`, `OverrideDao`, `PrayerLogDao`, `BookDao`; `abstract class MindfulDatabase`
  - Domain `data class PrayerLogEntry(date, prayer, prayedAt)`, `data class Book(id, title, totalPages, currentPage, startedAt, finishedAt)` with `percent`, `isFinished`
  - `class PlannerRepository @Inject constructor(db)`: `observeActivities()`, `observeOverrides(from, to)`, `observeDone(from, to)`, `observeAllDone()`, `saveActivity(a): Long`, `deleteActivity(id)`, `setStatus(activityId, date, status, now)`, `reorder(date, orderedIds)`, `observePrayerLog(from, to)`, `setPrayed(date, prayer, prayed, now)`, `lastDurationFor(title)`, `lastCategoryFor(title)`, `nextSortOrder()`
  - `class BookRepository @Inject constructor(db)`: `observeBooks()`, `addBook(title, totalPages, now): Long`, `setPage(id, page, now)`, `delete(id)`, `restore(book)`
  - Hilt `DataModule` providing `MindfulDatabase`, `Clock`

- [ ] **Step 1: Write the entities and converters**

`app/src/main/java/so/mindful/data/db/Entities.kt`:

```kotlin
@file:UseSerializers(LocalDateSerializer::class, InstantSerializer::class)

package so.mindful.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.Instant
import java.time.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import so.mindful.planner.Category
import so.mindful.planner.OccurrenceStatus
import so.mindful.prayer.Prayer
import so.mindful.util.InstantSerializer
import so.mindful.util.LocalDateSerializer

@Serializable
@Entity(tableName = "activity")
data class ActivityEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val category: Category,
    /** Set for prayer-anchored activities; null for fixed-time ones. */
    val anchorPrayer: Prayer?,
    val fixedMinuteOfDay: Int?,
    val durationMin: Int,
    val ruleJson: String,
    val startDate: LocalDate,
    val endDate: LocalDate?,
    val sortOrder: Int,
    val createdAt: Instant,
    val archived: Boolean,
)

@Serializable
@Entity(
    tableName = "occurrence_override",
    primaryKeys = ["activityId", "date"],
    foreignKeys = [ForeignKey(ActivityEntity::class, ["id"], ["activityId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("date"), Index("movedToDate")],
)
data class OccurrenceOverrideEntity(
    val activityId: Long,
    val date: LocalDate,
    val status: OccurrenceStatus?,
    val doneAt: Instant?,
    val movedToDate: LocalDate?,
    val sortOrderOverride: Int?,
)

@Serializable
@Entity(tableName = "prayer_log", primaryKeys = ["date", "prayer"])
data class PrayerLogEntity(val date: LocalDate, val prayer: Prayer, val prayedAt: Instant)

@Serializable
@Entity(tableName = "book")
data class BookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val totalPages: Int,
    val currentPage: Int,
    val startedAt: Instant,
    val finishedAt: Instant?,
)
```

`app/src/main/java/so/mindful/data/db/Converters.kt`:

```kotlin
package so.mindful.data.db

import androidx.room.TypeConverter
import java.time.Instant
import java.time.LocalDate

class Converters {
    @TypeConverter fun fromLocalDate(value: LocalDate?): String? = value?.toString()
    @TypeConverter fun toLocalDate(value: String?): LocalDate? = value?.let(LocalDate::parse)
    @TypeConverter fun fromInstant(value: Instant?): Long? = value?.toEpochMilli()
    @TypeConverter fun toInstant(value: Long?): Instant? = value?.let(Instant::ofEpochMilli)
}
```

- [ ] **Step 2: Write the DAOs and database**

`app/src/main/java/so/mindful/data/db/Daos.kt`:

```kotlin
package so.mindful.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import so.mindful.planner.Category
import so.mindful.prayer.Prayer

@Dao
interface ActivityDao {
    @Query("SELECT * FROM activity WHERE archived = 0 ORDER BY sortOrder, id")
    fun observeActive(): Flow<List<ActivityEntity>>

    @Query("SELECT * FROM activity ORDER BY id")
    suspend fun getAll(): List<ActivityEntity>

    @Query("SELECT * FROM activity WHERE id = :id")
    suspend fun getById(id: Long): ActivityEntity?

    @Insert suspend fun insert(entity: ActivityEntity): Long
    @Insert suspend fun insertAll(entities: List<ActivityEntity>)
    @Update suspend fun update(entity: ActivityEntity)

    @Query("DELETE FROM activity WHERE id = :id") suspend fun delete(id: Long)
    @Query("DELETE FROM activity") suspend fun deleteAll()

    @Query("SELECT durationMin FROM activity WHERE title = :title COLLATE NOCASE ORDER BY createdAt DESC LIMIT 1")
    suspend fun lastDurationFor(title: String): Int?

    @Query("SELECT category FROM activity WHERE title = :title COLLATE NOCASE ORDER BY createdAt DESC LIMIT 1")
    suspend fun lastCategoryFor(title: String): Category?

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM activity")
    suspend fun maxSortOrder(): Int
}

@Dao
interface OverrideDao {
    @Query("SELECT * FROM occurrence_override WHERE (date BETWEEN :from AND :to) OR (movedToDate BETWEEN :from AND :to)")
    fun observeRange(from: LocalDate, to: LocalDate): Flow<List<OccurrenceOverrideEntity>>

    @Query("SELECT * FROM occurrence_override WHERE status = 'DONE' AND date BETWEEN :from AND :to")
    fun observeDone(from: LocalDate, to: LocalDate): Flow<List<OccurrenceOverrideEntity>>

    @Query("SELECT * FROM occurrence_override WHERE status = 'DONE'")
    fun observeAllDone(): Flow<List<OccurrenceOverrideEntity>>

    @Query("SELECT * FROM occurrence_override WHERE activityId = :activityId AND date = :date")
    suspend fun get(activityId: Long, date: LocalDate): OccurrenceOverrideEntity?

    @Query("SELECT * FROM occurrence_override ORDER BY activityId, date")
    suspend fun getAll(): List<OccurrenceOverrideEntity>

    @Upsert suspend fun upsert(entity: OccurrenceOverrideEntity)
    @Insert suspend fun insertAll(entities: List<OccurrenceOverrideEntity>)

    @Query("DELETE FROM occurrence_override WHERE activityId = :activityId AND date = :date")
    suspend fun delete(activityId: Long, date: LocalDate)

    @Query("DELETE FROM occurrence_override") suspend fun deleteAll()
}

@Dao
interface PrayerLogDao {
    @Query("SELECT * FROM prayer_log WHERE date BETWEEN :from AND :to")
    fun observeRange(from: LocalDate, to: LocalDate): Flow<List<PrayerLogEntity>>

    @Query("SELECT * FROM prayer_log ORDER BY date, prayer")
    suspend fun getAll(): List<PrayerLogEntity>

    @Upsert suspend fun upsert(entity: PrayerLogEntity)
    @Insert suspend fun insertAll(entities: List<PrayerLogEntity>)

    @Query("DELETE FROM prayer_log WHERE date = :date AND prayer = :prayer")
    suspend fun delete(date: LocalDate, prayer: Prayer)

    @Query("DELETE FROM prayer_log") suspend fun deleteAll()
}

@Dao
interface BookDao {
    @Query("SELECT * FROM book ORDER BY id")
    fun observeAll(): Flow<List<BookEntity>>

    @Query("SELECT * FROM book ORDER BY id")
    suspend fun getAll(): List<BookEntity>

    @Query("SELECT * FROM book WHERE id = :id")
    suspend fun getById(id: Long): BookEntity?

    @Insert suspend fun insert(entity: BookEntity): Long
    @Insert suspend fun insertAll(entities: List<BookEntity>)
    @Update suspend fun update(entity: BookEntity)

    @Query("DELETE FROM book WHERE id = :id") suspend fun delete(id: Long)
    @Query("DELETE FROM book") suspend fun deleteAll()
}
```

`app/src/main/java/so/mindful/data/db/MindfulDatabase.kt`:

```kotlin
package so.mindful.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [ActivityEntity::class, OccurrenceOverrideEntity::class, PrayerLogEntity::class, BookEntity::class],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class MindfulDatabase : RoomDatabase() {
    abstract fun activityDao(): ActivityDao
    abstract fun overrideDao(): OverrideDao
    abstract fun prayerLogDao(): PrayerLogDao
    abstract fun bookDao(): BookDao
}
```

`app/src/main/java/so/mindful/data/db/Mappers.kt`:

```kotlin
package so.mindful.data.db

import java.time.Instant
import java.time.LocalDate
import so.mindful.planner.Activity
import so.mindful.planner.Anchor
import so.mindful.planner.OccurrenceOverride
import so.mindful.planner.RuleJson
import so.mindful.prayer.Prayer

data class PrayerLogEntry(val date: LocalDate, val prayer: Prayer, val prayedAt: Instant)

data class Book(
    val id: Long,
    val title: String,
    val totalPages: Int,
    val currentPage: Int,
    val startedAt: Instant,
    val finishedAt: Instant?,
) {
    val percent: Int get() = currentPage * 100 / totalPages
    val isFinished: Boolean get() = finishedAt != null
}

fun ActivityEntity.toDomain() = Activity(
    id = id,
    title = title,
    category = category,
    anchor = anchorPrayer?.let { Anchor.AfterPrayer(it) } ?: Anchor.Fixed(fixedMinuteOfDay ?: 0),
    durationMin = durationMin,
    rule = RuleJson.decode(ruleJson),
    startDate = startDate,
    endDate = endDate,
    sortOrder = sortOrder,
    createdAt = createdAt,
    archived = archived,
)

fun Activity.toEntity() = ActivityEntity(
    id = id,
    title = title,
    category = category,
    anchorPrayer = (anchor as? Anchor.AfterPrayer)?.prayer,
    fixedMinuteOfDay = (anchor as? Anchor.Fixed)?.minuteOfDay,
    durationMin = durationMin,
    ruleJson = RuleJson.encode(rule),
    startDate = startDate,
    endDate = endDate,
    sortOrder = sortOrder,
    createdAt = createdAt,
    archived = archived,
)

fun OccurrenceOverrideEntity.toDomain() =
    OccurrenceOverride(activityId, date, status, doneAt, movedToDate, sortOrderOverride)

fun PrayerLogEntity.toDomain() = PrayerLogEntry(date, prayer, prayedAt)

fun BookEntity.toDomain() = Book(id, title, totalPages, currentPage, startedAt, finishedAt)

fun Book.toEntity() = BookEntity(id, title, totalPages, currentPage, startedAt, finishedAt)
```

- [ ] **Step 3: Write the failing repository tests**

`app/src/test/java/so/mindful/data/PlannerRepositoryTest.kt`:

```kotlin
package so.mindful.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import so.mindful.data.db.MindfulDatabase
import so.mindful.planner.Activity
import so.mindful.planner.Anchor
import so.mindful.planner.Category
import so.mindful.planner.OccurrenceStatus
import so.mindful.planner.RecurrenceRule
import so.mindful.prayer.Prayer

@RunWith(AndroidJUnit4::class)
class PlannerRepositoryTest {
    private lateinit var db: MindfulDatabase
    private lateinit var repo: PlannerRepository
    private val day = LocalDate.of(2026, 10, 13)
    private val now = Instant.ofEpochMilli(1_791_900_000_000)

    private fun activity(title: String, rule: RecurrenceRule = RecurrenceRule.Weekly(setOf(2, 4)), anchor: Anchor = Anchor.AfterPrayer(Prayer.ISHA)) =
        Activity(0, title, Category.PHYSICAL, anchor, 90, rule, day, null, 0, now)

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), MindfulDatabase::class.java)
            .allowMainThreadQueries().build()
        repo = PlannerRepository(db)
    }

    @After fun tearDown() = db.close()

    @Test fun savesAndReadsBackActivitiesWithRulesAndAnchors() = runBlocking {
        val id = repo.saveActivity(activity("Gym"))
        repo.saveActivity(activity("Call", RecurrenceRule.Once(day), Anchor.Fixed(20 * 60)))
        val all = repo.observeActivities().first()
        assertThat(all.map { it.title }).containsExactly("Gym", "Call")
        assertThat(all.first { it.id == id }.rule).isEqualTo(RecurrenceRule.Weekly(setOf(2, 4)))
        assertThat(all.first { it.title == "Call" }.anchor).isEqualTo(Anchor.Fixed(20 * 60))
    }

    @Test fun updatesExistingActivity() = runBlocking {
        val id = repo.saveActivity(activity("Gym"))
        repo.saveActivity(activity("Gym").copy(id = id, durationMin = 60))
        assertThat(repo.observeActivities().first().single().durationMin).isEqualTo(60)
    }

    @Test fun statusRoundTripAndClearingDeletesTheRow() = runBlocking {
        val id = repo.saveActivity(activity("Gym"))
        repo.setStatus(id, day, OccurrenceStatus.DONE, now)
        assertThat(repo.observeDone(day, day).first().single().doneAt).isEqualTo(now)
        repo.setStatus(id, day, null, now)
        assertThat(repo.observeOverrides(day, day).first()).isEmpty()
    }

    @Test fun reorderWritesPerDaySortOverrides() = runBlocking {
        val a = repo.saveActivity(activity("A"))
        val b = repo.saveActivity(activity("B"))
        repo.reorder(day, listOf(b, a))
        val overrides = repo.observeOverrides(day, day).first().associateBy { it.activityId }
        assertThat(overrides.getValue(b).sortOrderOverride).isEqualTo(0)
        assertThat(overrides.getValue(a).sortOrderOverride).isEqualTo(1)
    }

    @Test fun deletingActivityCascadesToOverrides() = runBlocking {
        val id = repo.saveActivity(activity("Gym"))
        repo.setStatus(id, day, OccurrenceStatus.DONE, now)
        repo.deleteActivity(id)
        assertThat(repo.observeAllDone().first()).isEmpty()
    }

    @Test fun prayerLogToggle() = runBlocking {
        repo.setPrayed(day, Prayer.FAJR, true, now)
        assertThat(repo.observePrayerLog(day, day).first().single().prayer).isEqualTo(Prayer.FAJR)
        repo.setPrayed(day, Prayer.FAJR, false, now)
        assertThat(repo.observePrayerLog(day, day).first()).isEmpty()
    }

    @Test fun lastUsedDurationCategoryAndSortOrder() = runBlocking {
        assertThat(repo.nextSortOrder()).isEqualTo(0)
        repo.saveActivity(activity("Gym"))
        assertThat(repo.lastDurationFor("gym")).isEqualTo(90)
        assertThat(repo.lastCategoryFor("GYM")).isEqualTo(Category.PHYSICAL)
        assertThat(repo.lastDurationFor("Swim")).isNull()
        assertThat(repo.nextSortOrder()).isEqualTo(1)
    }
}
```

`app/src/test/java/so/mindful/data/BookRepositoryTest.kt`:

```kotlin
package so.mindful.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import so.mindful.data.db.MindfulDatabase

@RunWith(AndroidJUnit4::class)
class BookRepositoryTest {
    private lateinit var db: MindfulDatabase
    private lateinit var repo: BookRepository
    private val now = Instant.ofEpochMilli(1_791_900_000_000)

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), MindfulDatabase::class.java)
            .allowMainThreadQueries().build()
        repo = BookRepository(db)
    }

    @After fun tearDown() = db.close()

    @Test fun progressClampsAndFinishes() = runBlocking {
        val id = repo.addBook("Fotimaning bolasi", 176, now)
        repo.setPage(id, 90, now)
        assertThat(repo.observeBooks().first().single().percent).isEqualTo(51)
        repo.setPage(id, 500, now)
        val finished = repo.observeBooks().first().single()
        assertThat(finished.currentPage).isEqualTo(176)
        assertThat(finished.finishedAt).isEqualTo(now)
        repo.setPage(id, 100, now)
        assertThat(repo.observeBooks().first().single().isFinished).isFalse()
        repo.setPage(id, -3, now)
        assertThat(repo.observeBooks().first().single().currentPage).isEqualTo(0)
    }

    @Test fun deleteAndRestore() = runBlocking {
        val id = repo.addBook("Atomic Habits", 320, now)
        val book = repo.observeBooks().first().single()
        repo.delete(id)
        assertThat(repo.observeBooks().first()).isEmpty()
        repo.restore(book)
        assertThat(repo.observeBooks().first().single()).isEqualTo(book)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsZeroPages(): Unit = runBlocking { repo.addBook("Empty", 0, now); Unit }
}
```

- [ ] **Step 4: Run them to verify they fail**

Run: `./gradlew testDebugUnitTest --tests 'so.mindful.data.*'`
Expected: FAIL — `PlannerRepository`, `BookRepository` unresolved.

- [ ] **Step 5: Implement the repositories and Hilt module**

`app/src/main/java/so/mindful/data/PlannerRepository.kt`:

```kotlin
package so.mindful.data

import androidx.room.withTransaction
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import so.mindful.data.db.MindfulDatabase
import so.mindful.data.db.OccurrenceOverrideEntity
import so.mindful.data.db.PrayerLogEntity
import so.mindful.data.db.PrayerLogEntry
import so.mindful.data.db.toDomain
import so.mindful.data.db.toEntity
import so.mindful.planner.Activity
import so.mindful.planner.Category
import so.mindful.planner.OccurrenceOverride
import so.mindful.planner.OccurrenceStatus
import so.mindful.prayer.Prayer

@Singleton
class PlannerRepository @Inject constructor(private val db: MindfulDatabase) {
    private val activities = db.activityDao()
    private val overrides = db.overrideDao()
    private val prayerLog = db.prayerLogDao()

    fun observeActivities(): Flow<List<Activity>> =
        activities.observeActive().map { list -> list.map { it.toDomain() } }

    fun observeOverrides(from: LocalDate, to: LocalDate): Flow<List<OccurrenceOverride>> =
        overrides.observeRange(from, to).map { list -> list.map { it.toDomain() } }

    fun observeDone(from: LocalDate, to: LocalDate): Flow<List<OccurrenceOverride>> =
        overrides.observeDone(from, to).map { list -> list.map { it.toDomain() } }

    fun observeAllDone(): Flow<List<OccurrenceOverride>> =
        overrides.observeAllDone().map { list -> list.map { it.toDomain() } }

    /** Inserts when [activity] has id 0, otherwise updates. Returns the id. */
    suspend fun saveActivity(activity: Activity): Long =
        if (activity.id == 0L) activities.insert(activity.toEntity())
        else activity.id.also { activities.update(activity.toEntity()) }

    suspend fun deleteActivity(id: Long) = activities.delete(id)

    suspend fun setStatus(activityId: Long, date: LocalDate, status: OccurrenceStatus?, now: Instant) =
        db.withTransaction {
            val current = overrides.get(activityId, date)
                ?: OccurrenceOverrideEntity(activityId, date, null, null, null, null)
            val next = current.copy(status = status, doneAt = if (status == OccurrenceStatus.DONE) now else null)
            if (next.status == null && next.movedToDate == null && next.sortOrderOverride == null) {
                overrides.delete(activityId, date)
            } else {
                overrides.upsert(next)
            }
        }

    suspend fun reorder(date: LocalDate, orderedActivityIds: List<Long>) = db.withTransaction {
        orderedActivityIds.forEachIndexed { index, id ->
            val current = overrides.get(id, date) ?: OccurrenceOverrideEntity(id, date, null, null, null, null)
            overrides.upsert(current.copy(sortOrderOverride = index))
        }
    }

    fun observePrayerLog(from: LocalDate, to: LocalDate): Flow<List<PrayerLogEntry>> =
        prayerLog.observeRange(from, to).map { list -> list.map { it.toDomain() } }

    suspend fun setPrayed(date: LocalDate, prayer: Prayer, prayed: Boolean, now: Instant) {
        if (prayed) prayerLog.upsert(PrayerLogEntity(date, prayer, now)) else prayerLog.delete(date, prayer)
    }

    suspend fun lastDurationFor(title: String): Int? = activities.lastDurationFor(title.trim())

    suspend fun lastCategoryFor(title: String): Category? = activities.lastCategoryFor(title.trim())

    suspend fun nextSortOrder(): Int = activities.maxSortOrder() + 1
}
```

`app/src/main/java/so/mindful/data/BookRepository.kt`:

```kotlin
package so.mindful.data

import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import so.mindful.data.db.Book
import so.mindful.data.db.BookEntity
import so.mindful.data.db.MindfulDatabase
import so.mindful.data.db.toDomain
import so.mindful.data.db.toEntity

@Singleton
class BookRepository @Inject constructor(db: MindfulDatabase) {
    private val books = db.bookDao()

    fun observeBooks(): Flow<List<Book>> = books.observeAll().map { list -> list.map { it.toDomain() } }

    suspend fun addBook(title: String, totalPages: Int, now: Instant): Long {
        require(title.isNotBlank()) { "Title is required" }
        require(totalPages > 0) { "Total pages must be positive" }
        return books.insert(BookEntity(title = title.trim(), totalPages = totalPages, currentPage = 0, startedAt = now, finishedAt = null))
    }

    /** Clamps to 0..totalPages; reaching the last page finishes the book, going back reopens it. */
    suspend fun setPage(id: Long, page: Int, now: Instant) {
        val book = books.getById(id) ?: return
        val clamped = page.coerceIn(0, book.totalPages)
        val finishedAt = if (clamped == book.totalPages) book.finishedAt ?: now else null
        books.update(book.copy(currentPage = clamped, finishedAt = finishedAt))
    }

    suspend fun delete(id: Long) = books.delete(id)

    /** Re-inserts a deleted book with its original id (used by Undo). */
    suspend fun restore(book: Book) {
        books.insert(book.toEntity())
    }
}
```

`app/src/main/java/so/mindful/di/DataModule.kt`:

```kotlin
package so.mindful.di

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import javax.inject.Singleton
import so.mindful.data.db.MindfulDatabase

@Module
@InstallIn(SingletonComponent::class)
object DataModule {

    @Provides @Singleton
    fun database(@ApplicationContext context: Context): MindfulDatabase =
        Room.databaseBuilder(context, MindfulDatabase::class.java, "mindful.db").build()

    @Provides @Singleton
    fun clock(): Clock = Clock.systemDefaultZone()
}
```

- [ ] **Step 6: Run the tests and build to verify they pass and the schema is exported**

Run: `./gradlew testDebugUnitTest --tests 'so.mindful.data.*' assembleDebug && ls app/schemas/so.mindful.data.db.MindfulDatabase/`
Expected: PASS (10 tests), `BUILD SUCCESSFUL`, and `1.json` listed.

- [ ] **Step 7: Commit**

```bash
git add app/src/main/java/so/mindful/data app/src/main/java/so/mindful/di app/src/test/java/so/mindful/data app/schemas
git commit -m "Add Room database, planner and book repositories

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 11: Settings storage

**Files:**
- Create: `app/src/main/java/so/mindful/data/settings/AppSettings.kt`, `app/src/main/java/so/mindful/data/settings/SettingsRepository.kt`
- Modify: `app/src/main/java/so/mindful/di/DataModule.kt` (add the DataStore provider)
- Test: `app/src/test/java/so/mindful/data/settings/SettingsRepositoryTest.kt`

**Interfaces:**
- Consumes: `CalcMethod`, `HighLatRule`, `Madhhab`, `Prayer`, `PrayerSettings` (Task 2); `MindfulJson`, `InstantSerializer` (Task 2).
- Produces:
  - `enum class ReminderMode { OFF, ON_TIME, LEAD }`, `enum class AdhanSound { ADHAN1, ADHAN2, VIBRATE }`, `enum class LocationMode { GPS, MANUAL }`
  - `@Serializable data class ReminderPref(mode, leadMin, sound)`
  - `@Serializable data class AppSettings(displayName, locationMode, city, country, latitude?, longitude?, timezone, method, highLatRule, madhhab, hijriOffset, language, reminders: Map<Prayer, ReminderPref>, taskRemindersEnabled, lastAutoBackupAt?)` with `zone`, `prayerSettings(): PrayerSettings?`
  - `class SettingsRepository @Inject constructor(store: DataStore<Preferences>)`: `val settings: Flow<AppSettings>`, `suspend fun current()`, `suspend fun update(transform)`, `suspend fun replace(settings)`

- [ ] **Step 1: Write the failing test**

`app/src/test/java/so/mindful/data/settings/SettingsRepositoryTest.kt`:

```kotlin
package so.mindful.data.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.google.common.truth.Truth.assertThat
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import so.mindful.prayer.CalcMethod
import so.mindful.prayer.Prayer

class SettingsRepositoryTest {
    @get:Rule val tmp = TemporaryFolder()
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val store by lazy {
        PreferenceDataStoreFactory.create(scope = scope) { File(tmp.root, "settings.preferences_pb") }
    }
    private val repo by lazy { SettingsRepository(store) }

    @After fun tearDown() = scope.cancel()

    @Test fun defaultsWhenEmpty() = runBlocking {
        val s = repo.current()
        assertThat(s.taskRemindersEnabled).isTrue()
        assertThat(s.hijriOffset).isEqualTo(0)
        assertThat(s.prayerSettings()).isNull()
        assertThat(s.reminders.keys).containsExactly(Prayer.FAJR, Prayer.DHUHR, Prayer.ASR, Prayer.MAGHRIB, Prayer.ISHA)
        assertThat(s.reminders.values.all { it.mode == ReminderMode.ON_TIME }).isTrue()
    }

    @Test fun updatePersistsAndBuildsPrayerSettings() = runBlocking {
        repo.update { it.copy(city = "Andijon", latitude = 40.78, longitude = 72.34, timezone = "Asia/Tashkent", method = CalcMethod.ISNA) }
        val s = repo.current()
        assertThat(s.city).isEqualTo("Andijon")
        assertThat(s.prayerSettings()!!.method).isEqualTo(CalcMethod.ISNA)
        assertThat(s.prayerSettings()!!.zone.id).isEqualTo("Asia/Tashkent")
    }

    @Test fun corruptStoredValueFallsBackToDefaults() = runBlocking {
        store.edit { it[stringPreferencesKey("app_settings")] = "{not json" }
        assertThat(repo.current().city).isEmpty()
    }
}
```

- [ ] **Step 2: Run it to verify it fails**

Run: `./gradlew testDebugUnitTest --tests 'so.mindful.data.settings.SettingsRepositoryTest'`
Expected: FAIL — `SettingsRepository` unresolved.

- [ ] **Step 3: Implement settings**

`app/src/main/java/so/mindful/data/settings/AppSettings.kt`:

```kotlin
package so.mindful.data.settings

import java.time.Instant
import java.time.ZoneId
import kotlinx.serialization.Serializable
import so.mindful.prayer.CalcMethod
import so.mindful.prayer.HighLatRule
import so.mindful.prayer.Madhhab
import so.mindful.prayer.Prayer
import so.mindful.prayer.PrayerSettings
import so.mindful.util.InstantSerializer

@Serializable enum class ReminderMode { OFF, ON_TIME, LEAD }
@Serializable enum class AdhanSound { ADHAN1, ADHAN2, VIBRATE }
@Serializable enum class LocationMode { GPS, MANUAL }

@Serializable
data class ReminderPref(
    val mode: ReminderMode = ReminderMode.ON_TIME,
    val leadMin: Int = 10,
    val sound: AdhanSound = AdhanSound.ADHAN1,
)

@Serializable
data class AppSettings(
    val displayName: String = "",
    val locationMode: LocationMode = LocationMode.GPS,
    val city: String = "",
    val country: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val timezone: String = ZoneId.systemDefault().id,
    val method: CalcMethod = CalcMethod.MWL,
    val highLatRule: HighLatRule = HighLatRule.MIDDLE_OF_NIGHT,
    val madhhab: Madhhab = Madhhab.HANAFI,
    val hijriOffset: Int = 0,
    val language: String = "en",
    val reminders: Map<Prayer, ReminderPref> = Prayer.entries.filter { it.isSalah }.associateWith { ReminderPref() },
    val taskRemindersEnabled: Boolean = true,
    @Serializable(with = InstantSerializer::class) val lastAutoBackupAt: Instant? = null,
) {
    val zone: ZoneId get() = ZoneId.of(timezone)

    fun prayerSettings(): PrayerSettings? {
        val lat = latitude ?: return null
        val lng = longitude ?: return null
        return PrayerSettings(lat, lng, zone, method, highLatRule, madhhab)
    }
}
```

`app/src/main/java/so/mindful/data/settings/SettingsRepository.kt`:

```kotlin
package so.mindful.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import so.mindful.util.MindfulJson

@Singleton
class SettingsRepository @Inject constructor(private val store: DataStore<Preferences>) {
    private val key = stringPreferencesKey("app_settings")

    val settings: Flow<AppSettings> = store.data.map { prefs -> decode(prefs[key]) }

    suspend fun current(): AppSettings = settings.first()

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        store.edit { prefs ->
            prefs[key] = MindfulJson.encodeToString(AppSettings.serializer(), transform(decode(prefs[key])))
        }
    }

    suspend fun replace(settings: AppSettings) = update { settings }

    private fun decode(raw: String?): AppSettings =
        raw?.let { runCatching { MindfulJson.decodeFromString(AppSettings.serializer(), it) }.getOrNull() } ?: AppSettings()
}
```

Add to `app/src/main/java/so/mindful/di/DataModule.kt` (inside `object DataModule`, with the imports `androidx.datastore.core.DataStore`, `androidx.datastore.preferences.core.PreferenceDataStoreFactory`, `androidx.datastore.preferences.core.Preferences`, `androidx.datastore.preferences.preferencesDataStoreFile`):

```kotlin
    @Provides @Singleton
    fun settingsStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("settings") }
```

- [ ] **Step 4: Run it to verify it passes**

Run: `./gradlew testDebugUnitTest --tests 'so.mindful.data.settings.SettingsRepositoryTest' assembleDebug`
Expected: PASS (3 tests), `BUILD SUCCESSFUL`.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/so/mindful/data/settings app/src/main/java/so/mindful/di/DataModule.kt app/src/test/java/so/mindful/data/settings
git commit -m "Add DataStore-backed app settings

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 12: Backup export, import, reset and undo

**Files:**
- Create: `app/src/main/java/so/mindful/data/backup/BackupManager.kt`
- Modify: `app/src/main/java/so/mindful/di/DataModule.kt` (add the `@SnapshotFile` provider)
- Test: `app/src/test/java/so/mindful/data/backup/BackupManagerTest.kt`

**Interfaces:**
- Consumes: entities and DAOs (Task 10); `SettingsRepository`, `AppSettings` (Task 11); `RuleJson` (Task 3); `MindfulJson` (Task 2).
- Produces:
  - `const val CURRENT_SCHEMA_VERSION = 1`
  - `@Serializable data class BackupFile(schemaVersion, exportedAt, activities, overrides, prayerLog, books, settings)`
  - `data class BackupSummary(exportedAt, activities, books, prayerLogEntries)`
  - `enum class BackupError { NOT_A_BACKUP, NEWER_VERSION, CORRUPT_DATA }`
  - `sealed interface BackupParseResult { Valid(file, summary); Invalid(error) }`
  - `@Qualifier annotation class SnapshotFile`
  - `class BackupManager @Inject constructor(db, settings, @SnapshotFile snapshotFile: File, clock: Clock)`: `exportJson()`, `parse(json)`, `import(file)`, `resetAll()`, `undoLast(): Boolean`, `hasUndo()`

- [ ] **Step 1: Write the failing test**

`app/src/test/java/so/mindful/data/backup/BackupManagerTest.kt`:

```kotlin
package so.mindful.data.backup

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import so.mindful.data.BookRepository
import so.mindful.data.PlannerRepository
import so.mindful.data.db.MindfulDatabase
import so.mindful.data.settings.SettingsRepository
import so.mindful.planner.Activity
import so.mindful.planner.Anchor
import so.mindful.planner.Category
import so.mindful.planner.OccurrenceStatus
import so.mindful.planner.RecurrenceRule
import so.mindful.prayer.Prayer

@RunWith(AndroidJUnit4::class)
class BackupManagerTest {
    @get:Rule val tmp = TemporaryFolder()
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val clock = Clock.fixed(Instant.ofEpochMilli(1_791_900_000_000), ZoneOffset.UTC)
    private val day = LocalDate.of(2026, 10, 13)
    private val opened = mutableListOf<MindfulDatabase>()

    private inner class Env(name: String) {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), MindfulDatabase::class.java)
            .allowMainThreadQueries().build().also { opened += it }
        val settings = SettingsRepository(PreferenceDataStoreFactory.create(scope = scope) { File(tmp.root, "$name.preferences_pb") })
        val planner = PlannerRepository(db)
        val books = BookRepository(db)
        val backup = BackupManager(db, settings, File(tmp.root, "$name-snapshot.json"), clock)
    }

    @After fun tearDown() {
        opened.forEach { it.close() }
        scope.cancel()
    }

    private suspend fun Env.seed() {
        val id = planner.saveActivity(
            Activity(0, "Gym", Category.PHYSICAL, Anchor.AfterPrayer(Prayer.ISHA), 90, RecurrenceRule.Weekly(setOf(2, 4)), day, null, 0, clock.instant()),
        )
        planner.setStatus(id, day, OccurrenceStatus.DONE, clock.instant())
        planner.setPrayed(day, Prayer.FAJR, true, clock.instant())
        books.addBook("Fotimaning bolasi", 176, clock.instant())
        settings.update { it.copy(city = "Andijon", latitude = 40.78, longitude = 72.34) }
    }

    @Test fun roundTripReproducesIdenticalData() = runBlocking {
        val a = Env("a").apply { seed() }
        val json = a.backup.exportJson()
        val parsed = a.backup.parse(json) as BackupParseResult.Valid
        assertThat(parsed.summary.activities).isEqualTo(1)
        assertThat(parsed.summary.books).isEqualTo(1)

        val b = Env("b")
        b.backup.import(parsed.file)
        assertThat(b.backup.exportJson()).isEqualTo(json)
        assertThat(b.settings.current().city).isEqualTo("Andijon")
    }

    @Test fun rejectsTruncatedNewerAndInconsistentFiles() = runBlocking {
        val a = Env("a").apply { seed() }
        val json = a.backup.exportJson()
        assertThat((a.backup.parse("hello") as BackupParseResult.Invalid).error).isEqualTo(BackupError.NOT_A_BACKUP)
        assertThat((a.backup.parse(json.dropLast(40)) as BackupParseResult.Invalid).error).isEqualTo(BackupError.NOT_A_BACKUP)
        val newer = json.replace("\"schemaVersion\":1", "\"schemaVersion\":99")
        assertThat((a.backup.parse(newer) as BackupParseResult.Invalid).error).isEqualTo(BackupError.NEWER_VERSION)
        val orphan = json.replace("\"activityId\":1", "\"activityId\":777")
        assertThat((a.backup.parse(orphan) as BackupParseResult.Invalid).error).isEqualTo(BackupError.CORRUPT_DATA)
        // Parsing never touches stored data.
        assertThat(a.planner.observeActivities().first()).hasSize(1)
        assertThat(a.backup.hasUndo()).isFalse()
    }

    @Test fun resetThenUndoRestoresEverything() = runBlocking {
        val a = Env("a").apply { seed() }
        val before = a.backup.exportJson()
        a.backup.resetAll()
        assertThat(a.planner.observeActivities().first()).isEmpty()
        assertThat(a.settings.current().city).isEmpty()
        assertThat(a.backup.hasUndo()).isTrue()
        assertThat(a.backup.undoLast()).isTrue()
        assertThat(a.backup.exportJson()).isEqualTo(before)
        assertThat(a.backup.hasUndo()).isFalse()
        assertThat(a.backup.undoLast()).isFalse()
    }
}
```

- [ ] **Step 2: Run it to verify it fails**

Run: `./gradlew testDebugUnitTest --tests 'so.mindful.data.backup.BackupManagerTest'`
Expected: FAIL — `BackupManager` unresolved.

- [ ] **Step 3: Implement `BackupManager`**

`app/src/main/java/so/mindful/data/backup/BackupManager.kt`:

```kotlin
package so.mindful.data.backup

import androidx.room.withTransaction
import java.io.File
import java.time.Clock
import java.time.Instant
import javax.inject.Inject
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import so.mindful.data.db.ActivityEntity
import so.mindful.data.db.BookEntity
import so.mindful.data.db.MindfulDatabase
import so.mindful.data.db.OccurrenceOverrideEntity
import so.mindful.data.db.PrayerLogEntity
import so.mindful.data.settings.AppSettings
import so.mindful.data.settings.SettingsRepository
import so.mindful.planner.RuleJson
import so.mindful.util.InstantSerializer
import so.mindful.util.MindfulJson

const val CURRENT_SCHEMA_VERSION = 1

@Serializable
data class BackupFile(
    val schemaVersion: Int,
    @Serializable(with = InstantSerializer::class) val exportedAt: Instant,
    val activities: List<ActivityEntity>,
    val overrides: List<OccurrenceOverrideEntity>,
    val prayerLog: List<PrayerLogEntity>,
    val books: List<BookEntity>,
    val settings: AppSettings,
)

data class BackupSummary(val exportedAt: Instant, val activities: Int, val books: Int, val prayerLogEntries: Int)

enum class BackupError { NOT_A_BACKUP, NEWER_VERSION, CORRUPT_DATA }

sealed interface BackupParseResult {
    data class Valid(val file: BackupFile, val summary: BackupSummary) : BackupParseResult
    data class Invalid(val error: BackupError) : BackupParseResult
}

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class SnapshotFile

@Singleton
class BackupManager @Inject constructor(
    private val db: MindfulDatabase,
    private val settings: SettingsRepository,
    @SnapshotFile private val snapshotFile: File,
    private val clock: Clock,
) {

    suspend fun exportJson(): String {
        val file = BackupFile(
            schemaVersion = CURRENT_SCHEMA_VERSION,
            exportedAt = clock.instant(),
            activities = db.activityDao().getAll(),
            overrides = db.overrideDao().getAll(),
            prayerLog = db.prayerLogDao().getAll(),
            books = db.bookDao().getAll(),
            settings = settings.current(),
        )
        return MindfulJson.encodeToString(BackupFile.serializer(), file)
    }

    /** Validates the whole file without touching stored data. */
    fun parse(json: String): BackupParseResult {
        val root = runCatching { MindfulJson.parseToJsonElement(json).jsonObject }.getOrNull()
            ?: return BackupParseResult.Invalid(BackupError.NOT_A_BACKUP)
        val version = root["schemaVersion"]?.jsonPrimitive?.intOrNull
            ?: return BackupParseResult.Invalid(BackupError.NOT_A_BACKUP)
        if (version > CURRENT_SCHEMA_VERSION) return BackupParseResult.Invalid(BackupError.NEWER_VERSION)
        if (version < 1) return BackupParseResult.Invalid(BackupError.NOT_A_BACKUP)
        val file = runCatching { MindfulJson.decodeFromJsonElement(BackupFile.serializer(), root) }.getOrNull()
            ?: return BackupParseResult.Invalid(BackupError.CORRUPT_DATA)
        val ids = file.activities.map { it.id }.toSet()
        val consistent = file.overrides.all { it.activityId in ids } &&
            file.activities.all { runCatching { RuleJson.decode(it.ruleJson) }.isSuccess } &&
            file.books.all { it.totalPages > 0 && it.currentPage in 0..it.totalPages }
        if (!consistent) return BackupParseResult.Invalid(BackupError.CORRUPT_DATA)
        return BackupParseResult.Valid(
            file,
            BackupSummary(file.exportedAt, file.activities.size, file.books.size, file.prayerLog.size),
        )
    }

    /** Replaces all data with [file], keeping a snapshot of the current data for [undoLast]. */
    suspend fun import(file: BackupFile) {
        writeSnapshot()
        replaceAll(file)
    }

    suspend fun resetAll() {
        writeSnapshot()
        replaceAll(BackupFile(CURRENT_SCHEMA_VERSION, clock.instant(), emptyList(), emptyList(), emptyList(), emptyList(), AppSettings()))
    }

    suspend fun undoLast(): Boolean {
        val json = withContext(Dispatchers.IO) { snapshotFile.takeIf { it.exists() }?.readText() } ?: return false
        val parsed = parse(json) as? BackupParseResult.Valid ?: return false
        replaceAll(parsed.file)
        withContext(Dispatchers.IO) { snapshotFile.delete() }
        return true
    }

    fun hasUndo(): Boolean = snapshotFile.exists()

    private suspend fun writeSnapshot() {
        val json = exportJson()
        withContext(Dispatchers.IO) { snapshotFile.writeText(json) }
    }

    private suspend fun replaceAll(file: BackupFile) {
        db.withTransaction {
            db.overrideDao().deleteAll()
            db.activityDao().deleteAll()
            db.prayerLogDao().deleteAll()
            db.bookDao().deleteAll()
            db.activityDao().insertAll(file.activities)
            db.overrideDao().insertAll(file.overrides)
            db.prayerLogDao().insertAll(file.prayerLog)
            db.bookDao().insertAll(file.books)
        }
        settings.replace(file.settings)
    }
}
```

Add to `app/src/main/java/so/mindful/di/DataModule.kt` (inside `object DataModule`, with the imports `java.io.File` and `so.mindful.data.backup.SnapshotFile`):

```kotlin
    @Provides @Singleton @SnapshotFile
    fun snapshotFile(@ApplicationContext context: Context): File = File(context.filesDir, "pre-import-snapshot.json")
```

- [ ] **Step 4: Run it to verify it passes**

Run: `./gradlew testDebugUnitTest --tests 'so.mindful.data.backup.BackupManagerTest'`
Expected: PASS (3 tests).

- [ ] **Step 5: Run the full suite and build**

Run: `./gradlew testDebugUnitTest assembleDebug`
Expected: all tests pass (85 tests), `BUILD SUCCESSFUL`.

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/so/mindful/data/backup app/src/main/java/so/mindful/di/DataModule.kt app/src/test/java/so/mindful/data/backup
git commit -m "Add backup export, validated import, reset and one-step undo

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

## Spec coverage for this plan

| Spec section | Covered here | Deferred |
|---|---|---|
| §2 Platform and stack | Task 1 | Per-app locale switching → Plan 2 |
| §3 Code layout | Tasks 1–12 | `notify/`, `ui/` → Plans 2–3 |
| §4.1 Islamic day | Task 2 | — |
| §4.2 Task placement | Task 4 | Live drag recompute → Plan 2 (calls `DayPlanner`) |
| §4.3 Recurrence | Task 3 | — |
| §4.4 Habits | Task 8 | Strip UI → Plan 2 |
| §4.5 Stats | Task 9 | Charts → Plan 2 |
| §4.6 Categories | Task 5 | — |
| §5 Data model | Tasks 10–11 | — |
| §6 Screens incl. smart quick add | Parser and resolver: Tasks 6–7 | All screens → Plan 2 |
| §7 Notifications | — | Plan 3 |
| §8 Design tokens | — | Plan 2 |
| §9 Backup | Logic: Task 12 | Auto Backup rules and SAF UI → Plan 3 |
| §10 Error handling | Data-layer cases in Tasks 2, 7, 10, 12 | UI states → Plan 2 |
| §11 Testing | JVM and Robolectric tests throughout | Emulator screenshot checks → Plans 2–3 |
| §12 Delivery | — | Plan 3 |
