package com.example.config

import android.content.Context
import com.example.BuildConfig
import com.example.data.local.VyaparDao
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore

object BuildEnvironmentBridge {
    val isDebugFixtureBuild: Boolean
        get() = BuildConfig.DEBUG && BuildConfig.ENABLE_TEST_FIXTURES

    fun resolveEnvironment(requested: AppDataEnvironment): AppDataEnvironment =
        AppDataEnvironment.LIVE_FIREBASE

    fun createFirestoreForEnvironment(
        context: Context,
        environment: AppDataEnvironment,
        liveDatabaseId: String
    ): FirebaseFirestore? {
        val safeDbId = liveDatabaseId.trim()
        if (FirebaseApp.getApps(context).isEmpty() || safeDbId.isBlank()) return null
        return FirebaseFirestore.getInstance(FirebaseApp.getInstance(), safeDbId)
    }

    suspend fun syncTestFixturesForEnvironment(
        dao: VyaparDao,
        environment: AppDataEnvironment
    ) {
        // Release builds never seed test fixtures and always purge any residual test_* rows.
        dao.deletePropertiesWithIdPrefix("test_%")
        dao.deleteFlatmatesWithIdPrefix("test_%")
    }

    fun getEnvironmentDiagnosticSummary(environment: AppDataEnvironment): String =
        "Mode: Live Firebase (Release build — test fixtures disabled)"
}
