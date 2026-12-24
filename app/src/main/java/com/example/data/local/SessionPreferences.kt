package com.example.data.local

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(
    name = "propsetu_prefs",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

class SessionPreferences(private val context: Context) {
    private val keyActiveUserId = stringPreferencesKey("active_user_id")
    private val keyShowSqMeters = booleanPreferencesKey("show_sq_meters")
    private val keyPreferredLanguage = stringPreferencesKey("preferred_language")
    private val keyListingDraftJson = stringPreferencesKey("listing_draft_autosave_json")
    private val keyAiBatchCheckpointJson = stringPreferencesKey("wa_ai_batch_checkpoint_v1")
    private val keyWelcomeCompleted = booleanPreferencesKey("guest_welcome_completed_v1")
    private val keyPreferredCity = stringPreferencesKey("preferred_city_v1")
    private val keyPreferredLocality = stringPreferencesKey("preferred_locality_v1")
    private val keyDiscoveryMode = stringPreferencesKey("preferred_discovery_mode_v1")
    private val keyDebugEnvironmentMode = stringPreferencesKey("debug_environment_mode_v1")
    private val keyImportedFileFingerprints = stringSetPreferencesKey("wa_imported_file_fingerprints_v1")
    private val keyLiveFirebaseMigrationV1 = booleanPreferencesKey("live_firebase_migration_v1")

    private fun onboardingKey(uid: String) = booleanPreferencesKey("onboarding_done_$uid")
    private fun activeWorkspaceKey(uid: String) = stringPreferencesKey("active_workspace_$uid")

    val activeUserId: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[keyActiveUserId] ?: ""
    }

    val showSqMeters: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[keyShowSqMeters] ?: false
    }

    val preferredLanguage: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[keyPreferredLanguage] ?: "en"
    }

    val listingDraftJson: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[keyListingDraftJson] ?: ""
    }

    val aiBatchCheckpointRaw: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[keyAiBatchCheckpointJson] ?: ""
    }

    val welcomeCompleted: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[keyWelcomeCompleted] ?: false
    }

    val preferredCity: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[keyPreferredCity] ?: ""
    }

    val preferredLocality: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[keyPreferredLocality] ?: ""
    }

    val preferredDiscoveryMode: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[keyDiscoveryMode] ?: "HOME"
    }

    val debugEnvironmentMode: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[keyDebugEnvironmentMode] ?: "LIVE_FIREBASE"
    }

    val importedFileFingerprints: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        prefs[keyImportedFileFingerprints] ?: emptySet()
    }

    fun observeOnboardingCompleted(uid: String): Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[onboardingKey(uid)] ?: false
    }

    fun observeActiveWorkspace(uid: String): Flow<String> = context.dataStore.data.map { prefs ->
        prefs[activeWorkspaceKey(uid)] ?: ""
    }

    suspend fun setActiveUserId(userId: String) {
        context.dataStore.edit { prefs ->
            prefs[keyActiveUserId] = userId
        }
    }

    suspend fun setShowSqMeters(show: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[keyShowSqMeters] = show
        }
    }

    suspend fun setPreferredLanguage(langCode: String) {
        val safe = if (langCode == "hi") "hi" else "en"
        context.dataStore.edit { prefs ->
            prefs[keyPreferredLanguage] = safe
        }
    }

    suspend fun saveListingDraftJson(json: String) {
        context.dataStore.edit { prefs ->
            prefs[keyListingDraftJson] = json
        }
    }

    suspend fun clearListingDraftJson() {
        context.dataStore.edit { prefs ->
            prefs.remove(keyListingDraftJson)
        }
    }

    suspend fun saveAiBatchCheckpointRaw(raw: String) {
        context.dataStore.edit { prefs ->
            prefs[keyAiBatchCheckpointJson] = raw
        }
    }

    suspend fun clearAiBatchCheckpointRaw() {
        context.dataStore.edit { prefs ->
            prefs.remove(keyAiBatchCheckpointJson)
        }
    }

    suspend fun setWelcomeCompleted(completed: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[keyWelcomeCompleted] = completed
        }
    }

    suspend fun setPreferredLocation(city: String, locality: String = "") {
        context.dataStore.edit { prefs ->
            prefs[keyPreferredCity] = city.trim()
            prefs[keyPreferredLocality] = locality.trim()
        }
    }

    suspend fun setPreferredDiscoveryMode(mode: String) {
        val safe = if (mode.equals("FLATMATE", ignoreCase = true)) "FLATMATE" else "HOME"
        context.dataStore.edit { prefs ->
            prefs[keyDiscoveryMode] = safe
        }
    }

    suspend fun setOnboardingCompleted(uid: String, completed: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[onboardingKey(uid)] = completed
        }
    }

    suspend fun setDebugEnvironmentMode(modeName: String) {
        context.dataStore.edit { prefs ->
            prefs[keyDebugEnvironmentMode] = modeName
        }
    }

    suspend fun setActiveWorkspace(uid: String, workspaceName: String) {
        context.dataStore.edit { prefs ->
            prefs[activeWorkspaceKey(uid)] = workspaceName
        }
    }

    suspend fun addImportedFileFingerprints(hashes: Set<String>) {
        if (hashes.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = prefs[keyImportedFileFingerprints] ?: emptySet()
            prefs[keyImportedFileFingerprints] = current + hashes
        }
    }

    /**
     * One-time cleanup removing any previously saved offline preview mode
     * or demo user session so installed builds start in Live Firebase and
     * require a fresh Google Sign-In through Firebase Auth.
     * Subsequent manual toggles into preview mode are preserved.
     */
    suspend fun clearSavedOfflineOrDemoSessionOnce(): Boolean {
        var cleared = false
        context.dataStore.edit { prefs ->
            if (prefs[keyLiveFirebaseMigrationV1] != true) {
                prefs.remove(keyDebugEnvironmentMode)
                prefs.remove(keyActiveUserId)
                prefs[keyLiveFirebaseMigrationV1] = true
                cleared = true
            }
        }
        return cleared
    }

    suspend fun markLiveFirebaseMigrationDone() {
        context.dataStore.edit { prefs ->
            prefs[keyLiveFirebaseMigrationV1] = true
        }
    }

    internal suspend fun resetLiveFirebaseMigrationFlagForTest() {
        context.dataStore.edit { prefs ->
            prefs.remove(keyLiveFirebaseMigrationV1)
        }
    }
}
