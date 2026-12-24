package com.example.ui.station

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.state.MarketplaceViewModel
import com.example.ui.theme.LocalAppStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** PropSetu's own public WhatsApp number. Never put a flat owner's number here. */
private const val PROPSETU_WHATSAPP = "917977541354"

/** Connects the station screens to the app's live data. */
@Composable
fun StationRoute(viewModel: MarketplaceViewModel, tab: StationTab, isGuest: Boolean, onTab: (StationTab) -> Unit) {
    val context = LocalContext.current
    val isHindi = LocalAppStrings.current.languageCode == "hi"
    val words = remember(isHindi) { StationWords(isHindi) }

    val properties by viewModel.allProperties.collectAsStateWithLifecycle()
    val flatmates by viewModel.allFlatmates.collectAsStateWithLifecycle()
    val propertyFeed by viewModel.publicPropertiesFeed.collectAsStateWithLifecycle()
    val flatmateFeed by viewModel.publicFlatmatesFeed.collectAsStateWithLifecycle()
    val accountSaved by viewModel.savedPropertyIds.collectAsStateWithLifecycle()

    // The station counts must cover every public home, so load all pages for all cities, not only the first 20.
    val session = System.identityHashCode(viewModel)
    var propertiesFor by rememberSaveable { mutableStateOf(0) }
    LaunchedEffect(session, propertyFeed.isLoadingInitial, propertyFeed.isLoadingMore, propertyFeed.items.size, propertyFeed.hasMore) {
        if (propertyFeed.isLoadingInitial || propertyFeed.isLoadingMore) return@LaunchedEffect
        if (propertiesFor != session) {
            propertiesFor = session
            viewModel.loadPublicPropertiesPage(reset = true, city = "")
        } else if (propertyFeed.hasMore) {
            viewModel.loadPublicPropertiesPage(reset = false, city = "")
        }
    }
    var flatmatesFor by rememberSaveable { mutableStateOf(0) }
    LaunchedEffect(session, flatmateFeed.isLoadingInitial, flatmateFeed.isLoadingMore, flatmateFeed.items.size, flatmateFeed.hasMore) {
        if (flatmateFeed.isLoadingInitial || flatmateFeed.isLoadingMore) return@LaunchedEffect
        if (flatmatesFor != session) {
            flatmatesFor = session
            viewModel.loadPublicFlatmatesPage(reset = true, city = "")
        } else if (flatmateFeed.hasMore) {
            viewModel.loadPublicFlatmatesPage(reset = false, city = "")
        }
    }

    val homes by produceState<List<StationHome>?>(null, properties, flatmates, propertyFeed.items, flatmateFeed.items) {
        value = withContext(Dispatchers.Default) {
            StationHomes.all(properties + propertyFeed.items, flatmates + flatmateFeed.items)
        }
    }

    var phoneSaved by remember { mutableStateOf(readSaved(context)) }

    StationApp(
        homes = homes.orEmpty(),
        savedIds = remember(phoneSaved, accountSaved) { phoneSaved + accountSaved },
        tab = tab,
        isHindi = isHindi,
        isLoading = homes == null || propertyFeed.isLoadingInitial || flatmateFeed.isLoadingInitial,
        hasError = propertyFeed.errorMessage != null || flatmateFeed.errorMessage != null,
        onTab = onTab,
        onLanguage = { viewModel.setPreferredLanguage(if (isHindi) "en" else "hi") },
        onRetry = {
            viewModel.loadPublicPropertiesPage(reset = true, city = "")
            viewModel.loadPublicFlatmatesPage(reset = true, city = "")
        },
        onToggleSave = { home ->
            val inAccount = home.id in accountSaved
            val wasSaved = inAccount || home.id in phoneSaved
            if (!isGuest && !home.isFlatmatePost) {
                // Signed in: keep it in the account. Also clear an older copy that was saved on this phone.
                if (wasSaved == inAccount) viewModel.toggleSaveProperty(home.id)
                phoneSaved = phoneSaved - home.id
            } else {
                phoneSaved = if (wasSaved) phoneSaved - home.id else phoneSaved + home.id
            }
            writeSaved(context, phoneSaved)
        },
        onAsk = { home ->
            val link = Uri.parse("https://wa.me/$PROPSETU_WHATSAPP?text=" + Uri.encode(words.enquiry(home)))
            open(context, Intent(Intent.ACTION_VIEW, link), words.noWhatsApp)
        },
        onShare = { home ->
            val text = words.line(home) + "\nPropSetu WhatsApp: https://wa.me/$PROPSETU_WHATSAPP" +
                (if (home.code.isBlank()) "" else "?text=" + Uri.encode(home.code))
            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
            open(context, Intent.createChooser(send, words.share), words.share)
        }
    )
}

private fun open(context: Context, intent: Intent, problem: String) {
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, problem, Toast.LENGTH_LONG).show()
    }
}

private fun savedPrefs(context: Context) = context.getSharedPreferences("propsetu_saved_homes", Context.MODE_PRIVATE)
private fun readSaved(context: Context): Set<String> = savedPrefs(context).getStringSet("ids", emptySet()).orEmpty().toSet()
private fun writeSaved(context: Context, ids: Set<String>) = savedPrefs(context).edit().putStringSet("ids", ids).apply()
