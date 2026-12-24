package com.example.ui.station

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import coil.compose.AsyncImage

/**
 * The renter's side of PropSetu: pick a station, see homes nearest first, open one, ask on WhatsApp.
 * It draws edge to edge and has its own bottom bar, so it must be the only thing on the screen.
 */
@Composable
fun StationApp(
    homes: List<StationHome>,
    savedIds: Set<String>,
    tab: StationTab,
    isHindi: Boolean,
    isLoading: Boolean,
    hasError: Boolean,
    onTab: (StationTab) -> Unit,
    onLanguage: () -> Unit,
    onRetry: () -> Unit,
    onToggleSave: (StationHome) -> Unit,
    onAsk: (StationHome) -> Unit,
    onShare: (StationHome) -> Unit,
    modifier: Modifier = Modifier
) {
    val words = remember(isHindi) { StationWords(isHindi) }
    val paint = stationPaint()

    var placeKey by rememberSaveable { mutableStateOf("") }
    var homeId by rememberSaveable { mutableStateOf("") }
    var filterOpen by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var kindName by rememberSaveable { mutableStateOf("") }
    var maxRent by rememberSaveable { mutableStateOf(0L) }
    var whoName by rememberSaveable { mutableStateOf("") }
    val filter = HomeFilter(
        kind = HomeKind.entries.firstOrNull { it.name == kindName },
        maxRent = maxRent,
        who = HomeFor.entries.firstOrNull { it.name == whoName }
    )
    fun setFilter(f: HomeFilter) {
        kindName = f.kind?.name.orEmpty()
        maxRent = f.maxRent
        whoName = f.who?.name.orEmpty()
    }

    val findScroll = rememberScrollState()
    val state = when {
        homes.isNotEmpty() -> ListState.READY
        isLoading -> ListState.LOADING
        hasError -> ListState.ERROR
        else -> ListState.EMPTY
    }

    BackHandler(enabled = homeId.isNotEmpty() || placeKey.isNotEmpty() || filterOpen) {
        when {
            filterOpen -> filterOpen = false
            homeId.isNotEmpty() -> homeId = ""
            else -> placeKey = ""
        }
    }

    BoxWithConstraints(modifier.fillMaxSize().background(paint.bg), contentAlignment = Alignment.TopCenter) {
        val margin = if (maxWidth < 360.dp) 16.dp else 20.dp
        Box(Modifier.widthIn(max = 600.dp).fillMaxSize()) {
            // Kept outside the branches below, so coming back from a home keeps your place in the list.
            val stationList = key(placeKey) { rememberLazyListState() }
            val savedList = rememberLazyListState()
            val openHome = homes.firstOrNull { it.id == homeId }
            when {
                homeId.isNotEmpty() -> OneHome(
                    words, margin, openHome, state,
                    isSaved = homeId in savedIds,
                    onBack = { homeId = "" },
                    onToggleSave = onToggleSave, onAsk = onAsk, onShare = onShare
                )
                tab == StationTab.SAVED -> SavedHomes(
                    words, margin, homes.filter { it.id in savedIds }, state, savedList, onTab, onRetry
                ) { homeId = it }
                placeKey.isNotEmpty() -> {
                    val here = remember(homes, placeKey) { homes.filter { it.place.key == placeKey } }
                    val place = here.firstOrNull()?.place ?: StationHomes.stations.firstOrNull { it.key == placeKey }
                    if (filterOpen) {
                        FilterScreen(
                            words, margin, here, filter,
                            onClose = { filterOpen = false },
                            onDone = { setFilter(it); filterOpen = false }
                        )
                    } else {
                        OneStation(
                            words, margin, place, here, filter, state, stationList,
                            onBack = { placeKey = "" },
                            onFilter = { filterOpen = true },
                            onClear = { setFilter(HomeFilter()) },
                            onRetry = onRetry
                        ) { homeId = it }
                    }
                }
                else -> FindStation(
                    words, margin, homes, state, query, filter.kind, findScroll,
                    onQuery = { query = it },
                    onKind = { setFilter(filter.copy(kind = it)) },
                    onLanguage = onLanguage, onRetry = onRetry, onTab = onTab
                ) { placeKey = it }
            }
        }
    }
}

internal enum class ListState { READY, LOADING, ERROR, EMPTY }

/** Loading, no internet and nothing yet. Returns false when there are homes to show. */
@Composable
private fun Waiting(words: StationWords, state: ListState, margin: Dp, onRetry: () -> Unit): Boolean {
    when (state) {
        ListState.READY -> return false
        ListState.LOADING -> LoadingLines(words.loading, margin)
        ListState.ERROR -> Note(words.errorTitle, words.errorText, margin, button = words.retry, onClick = onRetry)
        ListState.EMPTY -> Note(words.soonTitle, words.soonText, margin)
    }
    return true
}

// ---------------------------------------------------------------- Which station?

@Composable
private fun FindStation(
    words: StationWords, margin: Dp, homes: List<StationHome>, state: ListState, query: String, kind: HomeKind?,
    scroll: ScrollState, onQuery: (String) -> Unit, onKind: (HomeKind?) -> Unit, onLanguage: () -> Unit,
    onRetry: () -> Unit, onTab: (StationTab) -> Unit, onPlace: (String) -> Unit
) {
    val paint = stationPaint()
    val focus = LocalFocusManager.current
    val groups = remember(homes, kind, query) {
        StationHomes.search(StationHomes.groups(homes.filter { HomeFilter(kind = kind).matches(it) }), query)
    }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).fillMaxWidth().statusBarsPadding().imePadding().verticalScroll(scroll)) {
            Row(
                Modifier.fillMaxWidth().padding(start = margin, end = margin - 12.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Words("PropSetu", 21f, Modifier.weight(1f), FontWeight.Bold)
                Tap(words.otherLanguage, onLanguage, Modifier.testTag("station_language"))
            }
            Words(
                words.ask, 42f,
                Modifier.padding(horizontal = margin).semantics { heading() }.testTag("station_ask"),
                FontWeight.Bold, lineHeight = 1.1f, tight = true
            )
            BasicTextField(
                value = query,
                onValueChange = onQuery,
                singleLine = true,
                textStyle = anek(19f, FontWeight.Medium, paint.ink),
                cursorBrush = SolidColor(paint.ink),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                modifier = Modifier.fillMaxWidth().padding(horizontal = margin).padding(top = 12.dp)
                    .semantics { contentDescription = words.search }.testTag("station_search"),
                decorationBox = { field ->
                    Column {
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 52.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SignIcon(Sign.SEARCH, paint.ink)
                            Box(Modifier.weight(1f)) {
                                if (query.isEmpty()) Words(words.search, 19f, color = paint.grey)
                                field()
                            }
                        }
                        Spacer(Modifier.fillMaxWidth().height(3.dp).background(paint.ink))
                    }
                }
            )
            KindTabs(words, kind, onKind, Modifier.padding(horizontal = margin).padding(top = 8.dp))
            ThinLine(Modifier.padding(top = 8.dp))
            when {
                Waiting(words, state, margin, onRetry) -> Unit
                groups.isEmpty() -> Note(words.nothingTitle, words.nothingText, margin, button = words.showAll) { onQuery(""); onKind(null) }
                else -> StationLine(words, margin, groups, onPlace)
            }
        }
        StationBar(StationTab.FIND, words.isHindi, onTab)
    }
}

@Composable
private fun StationLine(words: StationWords, margin: Dp, groups: List<PlaceGroup>, onPlace: (String) -> Unit) {
    val paint = stationPaint()
    val stops = groups.filter { it.place.isStation }
    val areas = groups.filter { !it.place.isStation }
    val busiest = if (stops.size > 1) stops.maxByOrNull { it.count } else null
    // The line draws itself once. Phones with animations turned off show it at once.
    var drawn by rememberSaveable { mutableStateOf(false) }
    val grow = remember { Animatable(if (drawn) 1f else 0f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, tween(300)); drawn = true }

    if (stops.isNotEmpty()) {
        Column(
            Modifier.fillMaxWidth().drawBehind {
                drawRect(paint.ink, Offset((margin + 18.dp).toPx(), 0f), Size(6.dp.toPx(), size.height * grow.value))
            }.padding(vertical = 4.dp)
        ) {
            stops.forEach { g -> Stop(words, margin, g, isBusiest = g === busiest) { onPlace(g.place.key) } }
            Spacer(Modifier.height(16.dp))
        }
    }
    if (areas.isNotEmpty()) {
        ThinLine()
        Words(
            words.areas, 17f,
            Modifier.padding(horizontal = margin).padding(top = 20.dp, bottom = 4.dp).semantics { heading() },
            FontWeight.SemiBold, paint.grey
        )
        areas.forEach { g ->
            Column(Modifier.padding(horizontal = margin).clickable(role = Role.Button) { onPlace(g.place.key) }) {
                Row(Modifier.fillMaxWidth().heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically) {
                    Words(g.place.name, 21f, Modifier.weight(1f).padding(end = 16.dp), FontWeight.SemiBold, lineHeight = 1.1f)
                    Words(words.homes(g.count), 15f, weight = FontWeight.Medium, color = paint.grey)
                }
                ThinLine()
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Stop(words: StationWords, margin: Dp, group: PlaceGroup, isBusiest: Boolean, onClick: () -> Unit) {
    val paint = stationPaint()
    val dot = if (isBusiest) 38.dp else if (group.count > 9) 26.dp else 20.dp
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("station_" + group.place.key.replace(' ', '_'))
            .heightIn(min = if (isBusiest) 100.dp else 60.dp)
            .padding(horizontal = margin, vertical = if (isBusiest) 6.dp else 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.width(42.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(dot).background(if (isBusiest) SignYellow else paint.bg, CircleShape).border(5.dp, paint.ink, CircleShape))
        }
        Spacer(Modifier.width(20.dp))
        FlowRow(
            modifier = Modifier
                .weight(1f)
                .background(if (isBusiest) SignYellow else Color.Transparent)
                .padding(horizontal = if (isBusiest) 14.dp else 0.dp, vertical = if (isBusiest) 12.dp else 0.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val color = if (isBusiest) SignInk else paint.ink
            Column(Modifier.padding(end = 12.dp).align(Alignment.CenterVertically)) {
                if (isBusiest) Words(words.otherName(group.place), 17f, weight = FontWeight.SemiBold, color = color)
                Words(
                    words.name(group.place), if (isBusiest) 34f else 23f,
                    weight = if (isBusiest) FontWeight.Bold else FontWeight.SemiBold, color = color, lineHeight = 1.1f
                )
            }
            Column(Modifier.align(Alignment.CenterVertically), horizontalAlignment = Alignment.End) {
                Words(words.homes(group.count), 15f, weight = FontWeight.SemiBold, color = color)
                group.lowestRent?.let { Words(words.from(it), 15f, color = if (isBusiest) color else paint.grey) }
            }
        }
    }
}

// ---------------------------------------------------------------- One station

/** The yellow sign goes behind the clock and battery, so those icons must be dark while it is showing. */
@Composable
private fun DarkStatusIcons() {
    val view = LocalView.current
    DisposableEffect(view) {
        val bars = (view.context as? Activity)?.window?.let { WindowCompat.getInsetsController(it, view) }
        val before = bars?.isAppearanceLightStatusBars ?: true
        bars?.isAppearanceLightStatusBars = true
        onDispose { bars?.isAppearanceLightStatusBars = before }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OneStation(
    words: StationWords, margin: Dp, place: Place?, here: List<StationHome>, filter: HomeFilter, state: ListState,
    listState: LazyListState, onBack: () -> Unit, onFilter: () -> Unit, onClear: () -> Unit, onRetry: () -> Unit,
    onHome: (String) -> Unit
) {
    val paint = stationPaint()
    DarkStatusIcons()
    val list = remember(here, filter) { StationHomes.sorted(here.filter { filter.matches(it) }) }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().background(SignYellow).statusBarsPadding().padding(start = 4.dp, end = margin, top = 8.dp, bottom = 14.dp)
        ) {
            Tap(words.back, onBack, sign = Sign.BACK, color = SignInk)
            FlowRow(Modifier.weight(1f).padding(top = 10.dp, start = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.padding(end = 12.dp)) {
                    if (place != null && place.isStation) Words(words.otherName(place), 20f, weight = FontWeight.SemiBold, color = SignInk)
                    Words(
                        place?.let { words.name(it) } ?: "PropSetu", if ((place?.name?.length ?: 0) > 11) 34f else 46f,
                        Modifier.semantics { heading() }, FontWeight.Bold, SignInk, lineHeight = 1.05f, tight = true
                    )
                }
                if (state == ListState.READY) {
                    Words(words.homes(list.size), 17f, Modifier.align(Alignment.Bottom).padding(bottom = 6.dp), FontWeight.SemiBold, SignInk)
                }
            }
        }
        if (Waiting(words, state, margin, onRetry)) return@Column
        FlowRow(
            Modifier.fillMaxWidth().padding(start = margin, end = margin - 12.dp).padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Words(
                if (list.any { it.distance != null }) words.near else words.cheap, 17f,
                Modifier.align(Alignment.CenterVertically).padding(vertical = 8.dp), FontWeight.Medium
            )
            Tap(words.filter, onFilter, Modifier.testTag("station_filter"), sign = Sign.TUNE, showLabel = true)
        }
        ThinLine()
        when {
            here.isEmpty() -> Note(words.soonTitle, words.soonText, margin, button = words.seeAll, onClick = onBack)
            list.isEmpty() -> Note(words.noMatchTitle, words.noMatchText, margin, button = words.showAll, onClick = onClear)
            else -> LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState) {
                items(list, key = { it.id }) { HomeRow(words, margin, it, onLine = true) { onHome(it.id) } }
                item { Spacer(Modifier.navigationBarsPadding().height(24.dp)) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeRow(words: StationWords, margin: Dp, home: StationHome, onLine: Boolean, onClick: () -> Unit) {
    val paint = stationPaint()
    val more = listOfNotNull(
        home.furnishing?.let { words.furnishing(it) },
        home.people?.let { words.people(it) },
        home.locality.takeIf { it.isNotBlank() && it != home.place.name }
    ).joinToString(", ")
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("home_row_" + home.id)
            .drawBehind {
                if (onLine) {
                    val x = (margin + 7.dp).toPx()
                    drawRect(paint.ink, Offset(x - 2.dp.toPx(), 0f), Size(4.dp.toPx(), size.height))
                    drawCircle(paint.ink, 7.dp.toPx(), Offset(x, 33.dp.toPx()))
                    drawCircle(paint.bg, 3.5.dp.toPx(), Offset(x, 33.dp.toPx()))
                }
            }
            .padding(start = if (onLine) margin + 32.dp else margin, end = margin)
    ) {
        Column(Modifier.weight(1f)) {
            Row(Modifier.padding(top = 16.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        FlowRow(Modifier.padding(end = 12.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            Words(
                                if (home.rent > 0) StationHomes.rupees(home.rent) else words.askRent, 30f,
                                Modifier.alignByBaseline(), FontWeight.Bold, lineHeight = 1.1f
                            )
                            if (home.rent > 0) Words(words.per(home.per) ?: words.aMonth, 16f, Modifier.alignByBaseline(), FontWeight.Medium, paint.grey)
                        }
                        home.distance?.let { Words(words.distance(it), 17f, Modifier.align(Alignment.CenterVertically), FontWeight.SemiBold) }
                    }
                    Words(words.what(home), 18f, Modifier.padding(top = 3.dp), FontWeight.SemiBold)
                    if (more.isNotEmpty()) Words(more, 16f, Modifier.padding(top = 1.dp), color = paint.grey)
                }
                home.photos.firstOrNull()?.let {
                    AsyncImage(
                        model = it, contentDescription = null, contentScale = ContentScale.Crop,
                        modifier = Modifier.size(84.dp).background(paint.quiet)
                    )
                }
            }
            ThinLine()
        }
    }
}

// ---------------------------------------------------------------- Budget and type

private val rentSteps = listOf(12000L, 15000L, 20000L, 30000L, 50000L, 0L)

@Composable
private fun FilterScreen(
    words: StationWords, margin: Dp, here: List<StationHome>, start: HomeFilter,
    onClose: () -> Unit, onDone: (HomeFilter) -> Unit
) {
    val paint = stationPaint()
    var kindName by rememberSaveable { mutableStateOf(start.kind?.name.orEmpty()) }
    var maxRent by rememberSaveable { mutableStateOf(start.maxRent) }
    var whoName by rememberSaveable { mutableStateOf(start.who?.name.orEmpty()) }
    val draft = HomeFilter(
        HomeKind.entries.firstOrNull { it.name == kindName }, maxRent, HomeFor.entries.firstOrNull { it.name == whoName }
    )
    val count = here.count { draft.matches(it) }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = margin - 12.dp, top = 8.dp)) {
            Tap(words.close, onClose, sign = Sign.CLOSE)
            Spacer(Modifier.weight(1f))
            Tap(words.startAgain, { kindName = ""; maxRent = 0L; whoName = "" }, underline = true)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = margin)) {
            Words(words.upTo, 24f, Modifier.padding(top = 20.dp).semantics { heading() }, FontWeight.SemiBold, lineHeight = 1.15f)
            HugeText(if (maxRent > 0) StationHomes.rupees(maxRent) else words.anyRent, 70.dp)
            Row(
                Modifier.fillMaxWidth().padding(top = 14.dp).drawBehind {
                    drawRect(paint.ink, Offset(0f, 21.dp.toPx()), Size(size.width, 6.dp.toPx()))
                }
            ) {
                rentSteps.forEach { step ->
                    val on = step == maxRent
                    val label = if (step > 0) StationHomes.rupees(step) else words.anyRent
                    Column(
                        Modifier.weight(1f)
                            .selectable(selected = on, role = Role.RadioButton, onClick = { maxRent = step })
                            .semantics { contentDescription = label },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                            Box(
                                Modifier.size(if (on) 38.dp else 20.dp)
                                    .background(if (on) SignYellow else paint.bg, CircleShape).border(5.dp, paint.ink, CircleShape)
                            )
                        }
                        Words(
                            if (step > 0) "${step / 1000}k" else words.kindTab(null), 16f,
                            weight = if (on) FontWeight.Bold else FontWeight.Medium, align = TextAlign.Center
                        )
                    }
                }
            }
            Words(words.whoFor, 24f, Modifier.padding(top = 32.dp, bottom = 10.dp).semantics { heading() }, FontWeight.SemiBold, lineHeight = 1.15f)
            ThinLine()
            (listOf<HomeFor?>(null) + HomeFor.entries).forEach { who ->
                val on = who?.name.orEmpty() == whoName
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 58.dp)
                        .selectable(selected = on, role = Role.RadioButton, onClick = { whoName = who?.name.orEmpty() }),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Words(words.who(who), 22f, Modifier.weight(1f), if (on) FontWeight.Bold else FontWeight.Medium)
                    Box(Modifier.size(30.dp).border(3.dp, paint.ink, CircleShape), contentAlignment = Alignment.Center) {
                        if (on) Box(Modifier.size(18.dp).background(SignYellow, CircleShape).border(1.5.dp, paint.ink, CircleShape))
                    }
                }
                ThinLine()
            }
            Words(words.whatKind, 24f, Modifier.padding(top = 32.dp).semantics { heading() }, FontWeight.SemiBold, lineHeight = 1.15f)
            KindTabs(words, draft.kind, { kindName = it?.name.orEmpty() }, Modifier.padding(top = 6.dp), 19f)
            Spacer(Modifier.height(24.dp))
        }
        Box(Modifier.navigationBarsPadding().padding(horizontal = margin).padding(top = 12.dp, bottom = 20.dp)) {
            Box(
                Modifier.fillMaxWidth().heightIn(min = 64.dp).background(SignYellow)
                    .clickable(role = Role.Button) { onDone(draft) }.testTag("station_filter_show").padding(12.dp),
                contentAlignment = Alignment.Center
            ) { Words(words.show(count), 22f, weight = FontWeight.Bold, color = SignInk, align = TextAlign.Center) }
        }
    }
}

// ---------------------------------------------------------------- One home

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OneHome(
    words: StationWords, margin: Dp, home: StationHome?, state: ListState, isSaved: Boolean,
    onBack: () -> Unit, onToggleSave: (StationHome) -> Unit, onAsk: (StationHome) -> Unit, onShare: (StationHome) -> Unit
) {
    val paint = stationPaint()
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 4.dp, end = margin - 12.dp, top = 8.dp)) {
            Tap(words.back, onBack, sign = Sign.BACK)
            Spacer(Modifier.weight(1f))
            if (home != null) {
                Tap(
                    if (isSaved) words.saved else words.save, { onToggleSave(home) },
                    Modifier.testTag("home_save"), sign = Sign.SAVE, showLabel = true, filled = isSaved
                )
            }
        }
        if (home == null) {
            if (state == ListState.LOADING) LoadingLines(words.loading, margin)
            else Note(words.goneTitle, words.goneText, margin, button = words.seeAll, onClick = onBack)
            return@Column
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            if (home.photos.isNotEmpty()) {
                BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp)) {
                    val wide = if (home.photos.size == 1) maxWidth else maxWidth * 0.88f
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(home.photos) { url ->
                            AsyncImage(
                                model = url, contentDescription = words.what(home), contentScale = ContentScale.Crop,
                                modifier = Modifier.width(wide).aspectRatio(4f / 3f).background(paint.quiet)
                            )
                        }
                    }
                }
            }
            HugeText(
                if (home.rent > 0) StationHomes.rupees(home.rent) else words.askRent, if (home.rent > 0) 76.dp else 46.dp,
                Modifier.padding(horizontal = margin).padding(top = 6.dp)
            )
            if (home.rent > 0) {
                Words(listOfNotNull(words.aMonth, words.per(home.per)).joinToString(", "), 19f, Modifier.padding(horizontal = margin), FontWeight.Medium, paint.grey)
            }
            Words(
                words.what(home), 27f, Modifier.padding(horizontal = margin).padding(top = 16.dp).semantics { heading() },
                FontWeight.SemiBold, lineHeight = 1.18f
            )
            if (home.place.isStation) Strip(words, home, Modifier.padding(horizontal = margin).padding(top = 24.dp))

            Column(Modifier.padding(horizontal = margin).padding(top = 26.dp)) {
                ThinLine()
                if (home.locality.isNotBlank()) Fact(words.area, home.locality)
                Fact(words.deposit, if (home.deposit > 0) StationHomes.rupees(home.deposit) else words.notStated)
                StationHomes.toMoveIn(home)?.let { Fact(words.toMoveIn, StationHomes.rupees(it)) }
                home.people?.let { Fact(words.sharing, words.people(it)) }
                Fact(words.furniture, home.furnishing?.let { words.furnishing(it) } ?: words.notStated)
                home.areaSqFt?.let { Fact(words.carpetArea, words.sqFt(it)) }
                home.freeFrom?.let { Fact(words.freeFrom, words.date(it)) }
                Fact(words.brokerage, home.brokerage?.let { words.yesNo(it) } ?: words.notStated)
            }
            if (home.about.isNotBlank()) Words(home.about, 18f, Modifier.padding(horizontal = margin).padding(top = 18.dp), lineHeight = 1.4f)
            Words(
                (if (home.photos.isEmpty()) words.noPhotos + " " else "") + words.tip, 17f,
                Modifier.padding(horizontal = margin).padding(top = 14.dp, bottom = 24.dp), color = paint.grey, lineHeight = 1.4f
            )
        }
        Row(Modifier.fillMaxWidth().navigationBarsPadding().height(IntrinsicSize.Min)) {
            BottomButton(words.share, paint.ink, paint.bg, Modifier.weight(0.32f).testTag("home_share")) { onShare(home) }
            BottomButton(words.whatsApp, SignYellow, SignInk, Modifier.weight(0.68f).testTag("home_ask")) { onAsk(home) }
        }
    }
}

@Composable
private fun BottomButton(text: String, fill: Color, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.fillMaxHeight().heightIn(min = 72.dp).background(fill).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) { Words(text, 21f, weight = FontWeight.Bold, color = color, lineHeight = 1.1f, align = TextAlign.Center) }
}

/** Station sign, the line, how far, and the home at the end of it. */
@Composable
private fun Strip(words: StationWords, home: StationHome, modifier: Modifier) {
    val paint = stationPaint()
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f, fill = false).background(SignYellow).padding(horizontal = 12.dp, vertical = 8.dp)) {
            Words(words.name(home.place), 19f, weight = FontWeight.Bold, color = SignInk, lineHeight = 1.1f)
        }
        Spacer(Modifier.weight(0.5f).height(6.dp).background(paint.ink))
        home.distance?.let {
            Words(words.distance(it), 19f, Modifier.padding(horizontal = 10.dp), FontWeight.Bold, lineHeight = 1.1f)
            Spacer(Modifier.weight(0.5f).height(6.dp).background(paint.ink))
        }
        SignIcon(Sign.HOME, paint.ink, size = 38.dp, thick = 3f)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Fact(label: String, value: String) {
    FlowRow(Modifier.fillMaxWidth().padding(vertical = 11.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Words(label, 19f, Modifier.padding(end = 16.dp), color = stationPaint().grey)
        Words(value, 19f, weight = FontWeight.SemiBold)
    }
    ThinLine()
}

// ---------------------------------------------------------------- Saved

@Composable
private fun SavedHomes(
    words: StationWords, margin: Dp, saved: List<StationHome>, state: ListState, listState: LazyListState,
    onTab: (StationTab) -> Unit, onRetry: () -> Unit, onHome: (String) -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        Words(
            words.saved, 42f,
            Modifier.statusBarsPadding().padding(horizontal = margin).padding(top = 24.dp, bottom = 12.dp).semantics { heading() }.testTag("station_saved"),
            FontWeight.Bold, lineHeight = 1.1f, tight = true
        )
        ThinLine()
        Column(Modifier.weight(1f).fillMaxWidth()) {
            when {
                state == ListState.LOADING || state == ListState.ERROR -> Waiting(words, state, margin, onRetry)
                saved.isEmpty() -> Note(words.noSavedTitle, words.noSavedText, margin, button = words.seeAll) { onTab(StationTab.FIND) }
                else -> LazyColumn(Modifier.fillMaxSize(), state = listState) {
                    items(saved, key = { it.id }) { HomeRow(words, margin, it, onLine = false) { onHome(it.id) } }
                }
            }
        }
        StationBar(StationTab.SAVED, words.isHindi, onTab)
    }
}
