package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.provider.Settings
import android.util.Log
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.data.remote.AppsScriptEmailOtpAuthService
import com.example.data.remote.EmailOtpAuthService
import com.example.data.remote.EmailOtpSendResult
import com.example.data.remote.EmailOtpVerifyResult
import com.example.ui.components.PropSetuBrandLogo
import com.example.ui.theme.AppStrings
import com.example.ui.theme.LocalAppStrings
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val AUTH_TAG = "PropSetuAuth"

enum class GoogleSignInFailureKind {
    NO_GOOGLE_ACCOUNT,
    CANCELLED,
    PLAY_SERVICES_UNAVAILABLE,
    CONFIGURATION_MISSING,
    AUTH_OR_NETWORK_ERROR
}

data class GoogleSignInErrorState(
    val kind: GoogleSignInFailureKind,
    val message: String,
    val showAddAccountAction: Boolean = false
)

fun classifyGoogleSignInFailure(
    throwable: Throwable,
    languageCode: String
): GoogleSignInErrorState {
    val isHi = languageCode == "hi"
    return when (throwable) {
        is NoCredentialException -> GoogleSignInErrorState(
            kind = GoogleSignInFailureKind.NO_GOOGLE_ACCOUNT,
            message = if (isHi) {
                "इस फ़ोन पर कोई Google खाता साइन इन नहीं है। Settings में Google खाता जोड़कर फिर से प्रयास करें, या गेस्ट के रूप में एक्सप्लोर जारी रखें।"
            } else {
                "No Google account is signed in on this phone (or Play Services could not access one). Add a Google account in Settings and tap Retry, or continue exploring as a Guest."
            },
            showAddAccountAction = true
        )
        is GetCredentialCancellationException -> GoogleSignInErrorState(
            kind = GoogleSignInFailureKind.CANCELLED,
            message = if (isHi) {
                "Google साइन इन पूरा होने से पहले बंद कर दिया गया। आप फिर से प्रयास कर सकते हैं या गेस्ट मोड में जारी रख सकते हैं।"
            } else {
                "Google Sign-In was closed before finishing. You can retry anytime or continue browsing as a Guest."
            },
            showAddAccountAction = false
        )
        is GetCredentialProviderConfigurationException, is GetCredentialUnsupportedException -> GoogleSignInErrorState(
            kind = GoogleSignInFailureKind.PLAY_SERVICES_UNAVAILABLE,
            message = if (isHi) {
                "इस डिवाइस पर Google Play Services साइन-इन उपलब्ध नहीं है या अपडेट की आवश्यकता है। आप गेस्ट मोड में ब्राउज़िंग जारी रख सकते हैं।"
            } else {
                "Google Sign-In requires Google Play Services on this device. Update Play Services and retry, or continue browsing as a Guest."
            },
            showAddAccountAction = false
        )
        is GetCredentialException -> GoogleSignInErrorState(
            kind = GoogleSignInFailureKind.AUTH_OR_NETWORK_ERROR,
            message = throwable.localizedMessage?.takeIf { it.isNotBlank() }
                ?: if (isHi) "Google साइन इन विफल रहा। कृपया फिर से प्रयास करें।" else "Google Sign-In could not complete. Please retry.",
            showAddAccountAction = false
        )
        else -> GoogleSignInErrorState(
            kind = GoogleSignInFailureKind.AUTH_OR_NETWORK_ERROR,
            message = throwable.localizedMessage?.takeIf { it.isNotBlank() }
                ?: if (isHi) "साइन इन विफल रहा। कृपया फिर से प्रयास करें।" else "Sign-in failed. Please try again.",
            showAddAccountAction = false
        )
    }
}

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

suspend fun attemptAutoSignIn(context: Context): FirebaseUser? {
    val activity = context.findActivity() ?: return null
    if (FirebaseApp.getApps(context).isEmpty()) return null
    val webClientId = runCatching { context.getString(R.string.default_web_client_id) }.getOrDefault("").trim()
    if (webClientId.isBlank()) return null
    val credentialManager = CredentialManager.create(context)
    return try {
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(webClientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()
        val result = credentialManager.getCredential(activity, request)
        val cred = result.credential
        if (cred !is CustomCredential || cred.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            return null
        }
        val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(cred.data)
        val firebaseCred = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
        Firebase.auth.signInWithCredential(firebaseCred).await().user
    } catch (_: NoCredentialException) {
        null
    } catch (_: GetCredentialCancellationException) {
        null
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(AUTH_TAG, "Silent auto sign-in unavailable", e)
        null
    }
}

suspend fun signOutUser(context: Context) {
    withContext(NonCancellable) {
        if (FirebaseApp.getApps(context).isNotEmpty()) {
            runCatching { Firebase.auth.signOut() }
        }
        try {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        } catch (e: Exception) {
            Log.w(AUTH_TAG, "Credential state clear failed", e)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuestAuthPromptSheet(
    pendingActionLabel: String?,
    languageCode: String,
    onLanguageChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onSignedIn: (FirebaseUser) -> Unit,
    emailOtpService: EmailOtpAuthService = remember { AppsScriptEmailOtpAuthService("") }
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (languageCode == "hi") "जारी रखने के लिए साइन इन करें" else "Sign in to continue",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    if (!pendingActionLabel.isNullOrBlank()) {
                        Text(
                            text = pendingActionLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close sign in sheet")
                }
            }

            AuthSignInCard(
                languageCode = languageCode,
                onLanguageChange = onLanguageChange,
                emailOtpService = emailOtpService,
                onSignedIn = onSignedIn,
                onContinueAsGuest = onDismiss
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
fun AuthScreen(
    languageCode: String,
    onLanguageChange: (String) -> Unit,
    onSignedIn: (FirebaseUser) -> Unit,
    emailOtpService: EmailOtpAuthService = remember { AppsScriptEmailOtpAuthService("") }
) {
    val strings: AppStrings = LocalAppStrings.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
            ) {
                val context = LocalContext.current
                val heroPlaceholderColor = MaterialTheme.colorScheme.surfaceVariant
                val heroPlaceholder = remember(heroPlaceholderColor) { ColorPainter(heroPlaceholderColor) }
                val heroRequest = remember(context) {
                    ImageRequest.Builder(context)
                        .data(R.drawable.img_hero_residential_1797619434534)
                        .size(960, 540)
                        .crossfade(180)
                        .build()
                }
                AsyncImage(
                    model = heroRequest,
                    placeholder = heroPlaceholder,
                    error = heroPlaceholder,
                    contentDescription = "PropSetu residential homes across India",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0x66091B33), Color(0xE8091B33))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            PropSetuBrandLogo(
                                badgeSize = 28.dp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = languageCode == "en",
                                onClick = { onLanguageChange("en") },
                                label = { Text("English") }
                            )
                            FilterChip(
                                selected = languageCode == "hi",
                                onClick = { onLanguageChange("hi") },
                                label = { Text("हिन्दी") }
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = strings.signInTitle,
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = strings.signInSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                AuthSignInCard(
                    languageCode = languageCode,
                    onLanguageChange = onLanguageChange,
                    emailOtpService = emailOtpService,
                    onSignedIn = onSignedIn
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AuthSignInCard(
    languageCode: String,
    onLanguageChange: (String) -> Unit,
    emailOtpService: EmailOtpAuthService,
    onSignedIn: (FirebaseUser) -> Unit,
    onContinueAsGuest: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val strings: AppStrings = LocalAppStrings.current
    val webClientId = remember(context) {
        runCatching { context.getString(R.string.default_web_client_id) }.getOrDefault("").trim()
    }
    val deviceFingerprint = remember(context) {
        runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID) ?: "android_client"
        }.getOrDefault("android_client")
    }

    var isGoogleLoading by remember { mutableStateOf(false) }
    var googleErrorState by remember { mutableStateOf<GoogleSignInErrorState?>(null) }

    fun launchGoogleSignIn() {
        val activity = context.findActivity()
        if (activity == null) {
            googleErrorState = GoogleSignInErrorState(
                kind = GoogleSignInFailureKind.CONFIGURATION_MISSING,
                message = "Unable to open Google Sign-In from this screen."
            )
            return
        }
        if (FirebaseApp.getApps(context).isEmpty() || webClientId.isBlank()) {
            googleErrorState = GoogleSignInErrorState(
                kind = GoogleSignInFailureKind.CONFIGURATION_MISSING,
                message = if (languageCode == "hi") {
                    "Firebase Google Sign-In कॉन्फ़िगरेशन उपलब्ध नहीं है। आप गेस्ट मोड में एक्सप्लोर कर सकते हैं।"
                } else {
                    "Google Sign-In configuration is unavailable in this build. You can keep exploring as a Guest."
                }
            )
            return
        }
        scope.launch {
            isGoogleLoading = true
            googleErrorState = null
            try {
                val credentialManager = CredentialManager.create(context)
                val signInOption = GetSignInWithGoogleOption.Builder(webClientId).build()
                val request = GetCredentialRequest.Builder()
                    .addCredentialOption(signInOption)
                    .build()
                val result = credentialManager.getCredential(activity, request)
                val cred = result.credential
                if (cred !is CustomCredential || cred.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    googleErrorState = GoogleSignInErrorState(
                        kind = GoogleSignInFailureKind.AUTH_OR_NETWORK_ERROR,
                        message = "Received an unsupported credential type (${cred.type}). Please try Google Sign-In again."
                    )
                    return@launch
                }
                val tokenCred = GoogleIdTokenCredential.createFrom(cred.data)
                val authCred = GoogleAuthProvider.getCredential(tokenCred.idToken, null)
                val authResult = Firebase.auth.signInWithCredential(authCred).await()
                val user = authResult.user
                if (user != null) {
                    onSignedIn(user)
                } else {
                    googleErrorState = GoogleSignInErrorState(
                        kind = GoogleSignInFailureKind.AUTH_OR_NETWORK_ERROR,
                        message = "Google Sign-In did not return a user session. Please retry."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(AUTH_TAG, "Google Sign-In failed or cancelled", e)
                googleErrorState = classifyGoogleSignInFailure(e, languageCode)
            } finally {
                isGoogleLoading = false
            }
        }
    }

    var showEmailOtp by remember { mutableStateOf(false) }
    var emailInput by remember { mutableStateOf("") }
    var otpDigits by remember { mutableStateOf(List(6) { "" }) }
    var otpSentToEmail by remember { mutableStateOf<String?>(null) }
    var otpLoading by remember { mutableStateOf(false) }
    var otpError by remember { mutableStateOf<String?>(null) }
    var otpInfo by remember { mutableStateOf<String?>(null) }
    var resendCooldownSec by remember { mutableIntStateOf(0) }

    LaunchedEffect(resendCooldownSec) {
        if (resendCooldownSec > 0) {
            delay(1000L)
            resendCooldownSec = (resendCooldownSec - 1).coerceAtLeast(0)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val errState = googleErrorState
        if (errState != null) {
            val isNeutralCancel = errState.kind == GoogleSignInFailureKind.CANCELLED
            Surface(
                color = if (isNeutralCancel) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("google_sign_in_error_card")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = errState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isNeutralCancel) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.testTag("google_sign_in_error_message")
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (errState.showAddAccountAction) {
                            OutlinedButton(
                                onClick = {
                                    val opened = runCatching {
                                        val addIntent = Intent(Settings.ACTION_ADD_ACCOUNT).apply {
                                            putExtra(Settings.EXTRA_ACCOUNT_TYPES, arrayOf("com.google"))
                                        }
                                        context.startActivity(addIntent)
                                    }.isSuccess
                                    if (!opened) {
                                        runCatching { context.startActivity(Intent(Settings.ACTION_SYNC_SETTINGS)) }
                                    }
                                },
                                modifier = Modifier.testTag("google_add_account_btn")
                            ) {
                                Text(if (languageCode == "hi") "Google खाता जोड़ें" else "Add Google Account")
                            }
                        }
                        OutlinedButton(
                            onClick = { launchGoogleSignIn() },
                            enabled = !isGoogleLoading,
                            modifier = Modifier.testTag("google_retry_btn")
                        ) {
                            Text(if (languageCode == "hi") "पुनः प्रयास करें" else "Retry")
                        }
                        if (onContinueAsGuest != null) {
                            TextButton(
                                onClick = onContinueAsGuest,
                                modifier = Modifier.testTag("google_continue_guest_btn")
                            ) {
                                Text(if (languageCode == "hi") "गेस्ट के रूप में जारी रखें" else "Continue as Guest")
                            }
                        }
                    }
                }
            }
        }

        Button(
            onClick = { launchGoogleSignIn() },
            enabled = !isGoogleLoading && !otpLoading,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("google_sign_in_button")
        ) {
            if (isGoogleLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp
                )
                Spacer(Modifier.width(10.dp))
                Text(if (languageCode == "hi") "साइन इन हो रहा है..." else "Signing in...")
            } else {
                Icon(Icons.Outlined.Language, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text(strings.continueWithGoogle, style = MaterialTheme.typography.titleSmall)
            }
        }

        if (emailOtpService.isConfigured) {
            OutlinedButton(
                onClick = { showEmailOtp = !showEmailOtp },
                enabled = !isGoogleLoading && !otpLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("toggle_email_otp_button")
            ) {
                Icon(Icons.Outlined.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    if (languageCode == "hi") "ईमेल पर 6-अंकीय OTP से साइन इन करें"
                    else "Sign in with 6-digit Email OTP"
                )
            }
        }

        AnimatedVisibility(visible = emailOtpService.isConfigured && showEmailOtp) {
            Card(
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (otpSentToEmail == null) "Verify Email Ownership" else "Enter 6-Digit Code",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Outlined.VerifiedUser,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "5 min expiry",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (!emailOtpService.isConfigured) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Apps Script OTP backend URL is not yet linked in this build. Deploy apps-script/PropSetuEmailOtp.gs and configure its Web App URL to activate live Gmail OTP.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    if (otpSentToEmail == null) {
                        OutlinedTextField(
                            value = emailInput,
                            onValueChange = {
                                emailInput = it
                                otpError = null
                            },
                            label = { Text("Email address") },
                            placeholder = { Text("name@example.com") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("otp_email_input")
                        )

                        Button(
                            onClick = {
                                scope.launch {
                                    otpLoading = true
                                    otpError = null
                                    otpInfo = null
                                    when (val res = emailOtpService.requestOtp(emailInput, deviceFingerprint)) {
                                        is EmailOtpSendResult.Sent -> {
                                            otpSentToEmail = res.maskedEmail
                                            resendCooldownSec = res.cooldownSeconds
                                            otpDigits = List(6) { "" }
                                            otpInfo = "6-digit code sent to ${res.maskedEmail}."
                                        }
                                        is EmailOtpSendResult.CooldownActive -> {
                                            otpSentToEmail = emailInput.trim().lowercase()
                                            resendCooldownSec = res.retryAfterSeconds
                                            otpError = res.message
                                        }
                                        is EmailOtpSendResult.QuotaExhausted -> {
                                            otpError = res.message
                                        }
                                        is EmailOtpSendResult.NotConfigured -> {
                                            otpError = res.message
                                        }
                                        is EmailOtpSendResult.Failure -> {
                                            otpError = res.message
                                        }
                                    }
                                    otpLoading = false
                                }
                            },
                            enabled = !otpLoading && emailInput.contains("@"),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("send_otp_button")
                        ) {
                            if (otpLoading) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(
                                if (resendCooldownSec > 0) "Wait ${resendCooldownSec}s" else "Send 6-Digit OTP"
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Code for ${otpSentToEmail}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(onClick = {
                                otpSentToEmail = null
                                otpDigits = List(6) { "" }
                                otpError = null
                                otpInfo = null
                            }) {
                                Text("Change email")
                            }
                        }

                        OtpDigitRow(
                            digits = otpDigits,
                            onDigitsChange = { next ->
                                otpDigits = next
                                otpError = null
                            }
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = {
                                    val target = otpSentToEmail ?: return@TextButton
                                    scope.launch {
                                        otpLoading = true
                                        otpError = null
                                        when (val res = emailOtpService.requestOtp(target, deviceFingerprint)) {
                                            is EmailOtpSendResult.Sent -> {
                                                resendCooldownSec = res.cooldownSeconds
                                                otpDigits = List(6) { "" }
                                                otpInfo = "New 6-digit code sent."
                                            }
                                            is EmailOtpSendResult.CooldownActive -> {
                                                resendCooldownSec = res.retryAfterSeconds
                                                otpError = res.message
                                            }
                                            is EmailOtpSendResult.QuotaExhausted -> otpError = res.message
                                            is EmailOtpSendResult.NotConfigured -> otpError = res.message
                                            is EmailOtpSendResult.Failure -> otpError = res.message
                                        }
                                        otpLoading = false
                                    }
                                },
                                enabled = !otpLoading && resendCooldownSec == 0,
                                modifier = Modifier.testTag("resend_otp_button")
                            ) {
                                Text(
                                    if (resendCooldownSec > 0) "Resend in ${resendCooldownSec}s"
                                    else "Resend code"
                                )
                            }

                            Button(
                                onClick = {
                                    val target = otpSentToEmail ?: return@Button
                                    val code = otpDigits.joinToString("")
                                    scope.launch {
                                        otpLoading = true
                                        otpError = null
                                        when (val res = emailOtpService.verifyOtpAndSignIn(target, code, deviceFingerprint)) {
                                            is EmailOtpVerifyResult.Verified -> onSignedIn(res.user)
                                            is EmailOtpVerifyResult.InvalidCode -> {
                                                otpError = res.message
                                            }
                                            is EmailOtpVerifyResult.NotConfigured -> {
                                                otpError = res.message
                                            }
                                            is EmailOtpVerifyResult.Failure -> {
                                                otpError = res.message
                                            }
                                        }
                                        otpLoading = false
                                    }
                                },
                                enabled = !otpLoading && otpDigits.all { it.length == 1 },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("verify_otp_button")
                            ) {
                                if (otpLoading) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text("Verify & Sign in")
                            }
                        }
                    }

                    if (!otpInfo.isNullOrBlank()) {
                        Text(
                            text = otpInfo!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                    if (!otpError.isNullOrBlank()) {
                        Text(
                            text = otpError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Language / भाषा",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = languageCode == "en",
                    onClick = { onLanguageChange("en") },
                    label = { Text("English") }
                )
                FilterChip(
                    selected = languageCode == "hi",
                    onClick = { onLanguageChange("hi") },
                    label = { Text("हिन्दी") }
                )
            }
        }
    }
}

@Composable
private fun OtpDigitRow(
    digits: List<String>,
    onDigitsChange: (List<String>) -> Unit
) {
    val requesters = remember { List(6) { FocusRequester() } }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        digits.forEachIndexed { index, digit ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(
                        width = if (digit.isNotEmpty()) 1.5.dp else 1.dp,
                        color = if (digit.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        shape = RoundedCornerShape(10.dp)
                    )
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
                contentAlignment = Alignment.Center
            ) {
                BasicTextField(
                    value = digit,
                    onValueChange = { incoming ->
                        val cleaned = incoming.filter { it.isDigit() }
                        if (cleaned.length > 1) {
                            val nextList = digits.toMutableList()
                            cleaned.take(6 - index).forEachIndexed { offset, ch ->
                                nextList[index + offset] = ch.toString()
                            }
                            onDigitsChange(nextList)
                            val targetFocus = (index + cleaned.length).coerceAtMost(5)
                            runCatching { requesters[targetFocus].requestFocus() }
                        } else {
                            val nextList = digits.toMutableList()
                            nextList[index] = cleaned
                            onDigitsChange(nextList)
                            if (cleaned.isNotEmpty() && index < 5) {
                                runCatching { requesters[index + 1].requestFocus() }
                            }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = MaterialTheme.typography.titleLarge.copy(
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(requesters[index])
                        .testTag("otp_digit_$index")
                        .onPreviewKeyEvent { event ->
                            if (event.key == Key.Backspace && digit.isEmpty() && index > 0) {
                                val nextList = digits.toMutableList()
                                nextList[index - 1] = ""
                                onDigitsChange(nextList)
                                runCatching { requesters[index - 1].requestFocus() }
                                true
                            } else {
                                false
                            }
                        }
                )
            }
        }
    }
}
