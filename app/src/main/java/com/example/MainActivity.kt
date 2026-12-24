package com.example

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.config.AppDataEnvironment
import com.example.config.BuildEnvironmentBridge
import com.example.data.local.SessionPreferences
import com.example.data.local.VyaparDatabase
import com.example.data.remote.FirestoreSyncRepository
import com.example.data.remote.VyaparAiRepository
import com.example.data.remote.configureAppCheck
import com.example.data.repository.MarketplaceRepository
import com.example.ui.VyaparApp
import com.example.ui.screens.authStateFlow
import com.example.ui.state.MarketplaceViewModel
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.PropSetuTheme
import com.example.ui.theme.stringsForLanguage
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Must execute immediately after super.onCreate and BEFORE setContent / Firebase AI / Firestore usage
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        val isFirebaseInitialized = FirebaseApp.getApps(this).isNotEmpty()
        val firestoreDbId = getString(R.string.firestore_database_id)

        setContent {
            val app = application
            val prefs = remember { SessionPreferences(app) }
            val languageCode by prefs.preferredLanguage.collectAsStateWithLifecycle(initialValue = "en")

            var sessionCleanupDone by remember { mutableStateOf(false) }

            LaunchedEffect(Unit) {
                val cleared = runCatching { prefs.clearSavedOfflineOrDemoSessionOnce() }.getOrDefault(false)
                if (cleared && isFirebaseInitialized) {
                    val user = runCatching { Firebase.auth.currentUser }.getOrNull()
                    val isRealGoogleUser = user?.providerData?.any { it.providerId == "google.com" } == true
                    if (user != null && !isRealGoogleUser) {
                        runCatching { Firebase.auth.signOut() }
                        Log.i("PropSetuMain", "Cleared non-Google saved session; fresh Google Sign-In required.")
                    } else {
                        Log.i("PropSetuMain", "Cleared saved offline/demo preferences; preserving real Google session.")
                    }
                }
                sessionCleanupDone = true
            }

            if (!sessionCleanupDone) {
                return@setContent
            }

            val storedEnvRaw by prefs.debugEnvironmentMode.collectAsStateWithLifecycle(
                initialValue = AppDataEnvironment.LIVE_FIREBASE.name
            )
            val dataEnvironment = remember(storedEnvRaw) {
                BuildEnvironmentBridge.resolveEnvironment(AppDataEnvironment.fromStored(storedEnvRaw))
            }

            val firestoreResult = remember(dataEnvironment, isFirebaseInitialized, firestoreDbId) {
                runCatching {
                    BuildEnvironmentBridge.createFirestoreForEnvironment(
                        context = this,
                        environment = dataEnvironment,
                        liveDatabaseId = firestoreDbId
                    )
                }
            }
            val firestore = firestoreResult.getOrNull()
            val firestoreInitError = firestoreResult.exceptionOrNull()?.let { err ->
                "${err::class.simpleName ?: "Error"}: ${err.message ?: err.localizedMessage ?: "Failed to initialize Firestore"}"
            } ?: when {
                dataEnvironment == AppDataEnvironment.LIVE_FIREBASE && !isFirebaseInitialized ->
                    "FirebaseApp is not initialized (check app/google-services.json)."
                dataEnvironment == AppDataEnvironment.LIVE_FIREBASE && firestoreDbId.isBlank() ->
                    "Named Firestore database ID (R.string.firestore_database_id) is blank."
                else -> null
            }

            LaunchedEffect(dataEnvironment) {
                withContext(Dispatchers.IO) {
                    runCatching {
                        val dao = VyaparDatabase.getInstance(app).dao()
                        BuildEnvironmentBridge.syncTestFixturesForEnvironment(dao, dataEnvironment)
                    }.onFailure { err ->
                        Log.e("PropSetuMain", "Failed syncing fixtures for $dataEnvironment", err)
                    }
                }
            }

            PropSetuTheme {
                CompositionLocalProvider(LocalAppStrings provides stringsForLanguage(languageCode)) {
                    if (dataEnvironment == AppDataEnvironment.LIVE_FIREBASE && firestore == null) {
                        MissingFirebaseConfigScreen(
                            firestoreDbId = firestoreDbId,
                            errorDetail = firestoreInitError ?: "Unknown Firebase initialization failure."
                        )
                    } else {
                        val authFlow = remember(isFirebaseInitialized) {
                            if (isFirebaseInitialized) {
                                runCatching { Firebase.auth.authStateFlow() }.getOrElse { flowOf(null) }
                            } else {
                                flowOf(null)
                            }
                        }
                        val initialAuthUser = remember(isFirebaseInitialized) {
                            if (isFirebaseInitialized) {
                                runCatching { Firebase.auth.currentUser }.getOrNull()
                            } else {
                                null
                            }
                        }
                        val currentUser by authFlow.collectAsStateWithLifecycle(initialValue = initialAuthUser)
                        val uid = currentUser?.uid
                        val sessionKey = "${dataEnvironment.name}_${uid ?: "guest"}"
                        key(sessionKey) {
                            val marketplaceViewModel: MarketplaceViewModel = viewModel(
                                key = sessionKey,
                                factory = viewModelFactory {
                                    initializer {
                                        val db = VyaparDatabase.getInstance(app)
                                        val repo = MarketplaceRepository(db.dao())
                                        val cloudSync = firestore?.let { FirestoreSyncRepository(it) }
                                        val aiRepo = VyaparAiRepository()
                                        MarketplaceViewModel(
                                            repository = repo,
                                            sessionPrefs = prefs,
                                            firestoreSync = cloudSync,
                                            aiRepository = aiRepo,
                                            authUid = uid.orEmpty(),
                                            authDisplayName = currentUser?.displayName.orEmpty(),
                                            authEmail = currentUser?.email.orEmpty(),
                                            dataEnvironment = dataEnvironment,
                                            firestoreDatabaseId = firestoreDbId
                                        )
                                    }
                                }
                            )
                            VyaparApp(viewModel = marketplaceViewModel)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MissingFirebaseConfigScreen(
    firestoreDbId: String,
    errorDetail: String
) {
    Scaffold { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .safeDrawingPadding()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                modifier = Modifier.widthIn(max = 520.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Live Firebase Connection Error",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Text(
                        text = errorDetail,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Text(
                        text = "Configured Firestore database ID: ${firestoreDbId.ifBlank { "(blank)" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }
    }
}
