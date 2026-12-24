package com.example.config

import android.content.Context
import android.os.Build
import android.util.Log
import com.example.BuildConfig
import com.example.data.local.VyaparDao
import com.example.debug.DebugTestFixtures
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MemoryCacheSettings
import com.google.firebase.firestore.firestoreSettings

private const val DEMO_APP_NAME = "propsetu-demo-emulator"
private const val TAG = "PropSetuEnvBridge"

object BuildEnvironmentBridge {
    val isDebugFixtureBuild: Boolean
        get() = BuildConfig.DEBUG && BuildConfig.ENABLE_TEST_FIXTURES

    fun resolveEnvironment(requested: AppDataEnvironment): AppDataEnvironment =
        if (isDebugFixtureBuild) requested else AppDataEnvironment.LIVE_FIREBASE

    fun createFirestoreForEnvironment(
        context: Context,
        environment: AppDataEnvironment,
        liveDatabaseId: String
    ): FirebaseFirestore? {
        val safeDbId = liveDatabaseId.trim()
        if (!isDebugFixtureBuild) {
            if (FirebaseApp.getApps(context).isEmpty() || safeDbId.isBlank()) return null
            return FirebaseFirestore.getInstance(FirebaseApp.getInstance(), safeDbId)
        }
        return when (environment) {
            AppDataEnvironment.LOCAL_TEST_FIXTURES -> {
                // Strict offline isolation: return null so NO FirebaseFirestore calls or listeners
                // can ever connect to live production Firestore during local test-data testing.
                Log.i(TAG, "Offline preview mode active: Firestore client intentionally detached (zero cloud connections).")
                null
            }
            AppDataEnvironment.FIRESTORE_EMULATOR -> {
                if (safeDbId.isBlank()) return null
                val demoApp = getOrCreateDemoEmulatorApp(context)
                val host = resolveEmulatorHostForDevice()
                val port = BuildConfig.FIRESTORE_EMULATOR_PORT.takeIf { it > 0 } ?: 8085
                val fs = FirebaseFirestore.getInstance(demoApp, safeDbId)
                runCatching {
                    fs.useEmulator(host, port)
                    fs.firestoreSettings = firestoreSettings {
                        setLocalCacheSettings(MemoryCacheSettings.newBuilder().build())
                    }
                }.onFailure { err ->
                    Log.w(TAG, "Emulator binding notice ($host:$port): ${err.message}")
                }
                Log.i(TAG, "Connected strictly to Firebase Emulator (${BuildConfig.EMULATOR_PROJECT_ID} / $safeDbId @ $host:$port).")
                fs
            }
            AppDataEnvironment.LIVE_FIREBASE -> {
                if (FirebaseApp.getApps(context).isEmpty() || safeDbId.isBlank()) return null
                FirebaseFirestore.getInstance(FirebaseApp.getInstance(), safeDbId)
            }
        }
    }

    suspend fun syncTestFixturesForEnvironment(
        dao: VyaparDao,
        environment: AppDataEnvironment
    ) {
        if (!isDebugFixtureBuild || environment == AppDataEnvironment.LIVE_FIREBASE) {
            dao.deletePropertiesWithIdPrefix("test_%")
            dao.deleteFlatmatesWithIdPrefix("test_%")
            return
        }
        dao.upsertProperties(DebugTestFixtures.allPropertyFixtures())
        dao.upsertFlatmates(DebugTestFixtures.allFlatmateFixtures())
    }

    fun getEnvironmentDiagnosticSummary(environment: AppDataEnvironment): String = when (environment) {
        AppDataEnvironment.LOCAL_TEST_FIXTURES ->
            "Offline preview • Cloud Sync: Disabled • 40 [TEST DATA] listings loaded locally"
        AppDataEnvironment.FIRESTORE_EMULATOR ->
            "Emulator preview • Project: ${BuildConfig.EMULATOR_PROJECT_ID} • Host: ${resolveEmulatorHostForDevice()}:${BuildConfig.FIRESTORE_EMULATOR_PORT}"
        AppDataEnvironment.LIVE_FIREBASE ->
            "Mode: Live Firebase (Test fixtures purged from local cache)"
    }

    private fun resolveEmulatorHostForDevice(): String {
        val isAndroidEmulator = Build.FINGERPRINT.contains("generic", ignoreCase = true) ||
            Build.FINGERPRINT.contains("emulator", ignoreCase = true) ||
            Build.MODEL.contains("Emulator", ignoreCase = true) ||
            Build.MODEL.contains("Android SDK built for", ignoreCase = true) ||
            Build.HARDWARE.contains("ranchu", ignoreCase = true) ||
            Build.HARDWARE.contains("goldfish", ignoreCase = true)
        return if (isAndroidEmulator) "10.0.2.2" else BuildConfig.FIRESTORE_EMULATOR_HOST.ifBlank { "127.0.0.1" }
    }

    private fun getOrCreateDemoEmulatorApp(context: Context): FirebaseApp {
        FirebaseApp.getApps(context).firstOrNull { it.name == DEMO_APP_NAME }?.let { return it }
        val demoProjectId = BuildConfig.EMULATOR_PROJECT_ID.ifBlank { "demo-propsetu-local" }
        val demoOptions = FirebaseOptions.Builder()
            .setProjectId(demoProjectId)
            .setApplicationId("1:000000000000:android:demopropsetu")
            .setApiKey("demo-api-key-not-for-production")
            .setStorageBucket("$demoProjectId.appspot.com")
            .build()
        return FirebaseApp.initializeApp(context.applicationContext, demoOptions, DEMO_APP_NAME)
    }
}
