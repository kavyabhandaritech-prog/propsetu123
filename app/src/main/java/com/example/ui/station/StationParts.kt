package com.example.ui.station

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.R

/*
 * The small set of pieces every station screen is built from.
 * Rules: no cards, no shadows, no rounded boxes. Yellow only means "this station", "selected" or "main button".
 */

val Anek = FontFamily(
    Font(R.font.anek_regular, FontWeight.Normal),
    Font(R.font.anek_medium, FontWeight.Medium),
    Font(R.font.anek_semibold, FontWeight.SemiBold),
    Font(R.font.anek_bold, FontWeight.Bold)
)

val SignYellow = Color(0xFFFFC800)
val SignInk = Color(0xFF17181A)

@Immutable
internal class StationPaint(val bg: Color, val ink: Color, val grey: Color, val line: Color, val quiet: Color)

private val LightPaint = StationPaint(Color(0xFFFFFFFF), SignInk, Color(0xFF5E6167), Color(0xFFDCDEE1), Color(0xFFF0F1F2))
private val DarkPaint = StationPaint(Color(0xFF1B1C1F), Color(0xFFF4F4F2), Color(0xFFB4B6BA), Color(0xFF3A3C41), Color(0xFF292B2F))

@Composable
internal fun stationPaint(): StationPaint = if (isSystemInDarkTheme()) DarkPaint else LightPaint

internal fun anek(size: Float, weight: FontWeight, color: Color, lineHeight: Float = 1.2f, tight: Boolean = false) = TextStyle(
    fontFamily = Anek,
    fontSize = size.sp,
    fontWeight = weight,
    color = color,
    lineHeight = lineHeight.em,
    letterSpacing = if (tight) (-0.02).em else 0.em,
    platformStyle = PlatformTextStyle(includeFontPadding = false)
)

@Composable
internal fun Words(
    text: String,
    size: Float,
    modifier: Modifier = Modifier,
    weight: FontWeight = FontWeight.Normal,
    color: Color = stationPaint().ink,
    lineHeight: Float = 1.25f,
    tight: Boolean = false,
    align: TextAlign = TextAlign.Start,
    underline: Boolean = false
) {
    Text(
        text = text,
        modifier = modifier,
        style = anek(size, weight, color, lineHeight, tight).copy(
            textAlign = align,
            textDecoration = if (underline) TextDecoration.Underline else TextDecoration.None
        )
    )
}

/** Rent as large as the screen allows, on one line. It never overflows, even with large system text. */
@Composable
internal fun HugeText(text: String, max: Dp, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val fit = maxWidth / (text.length.coerceAtLeast(4) * 0.58f)
        val chosen = if (fit < max) fit else max
        val size = with(LocalDensity.current) { chosen.toSp() }
        Text(
            text = text,
            maxLines = 1,
            softWrap = false,
            style = anek(10f, FontWeight.Bold, stationPaint().ink, 1.05f).copy(fontSize = size, letterSpacing = (-0.03).em)
        )
    }
}

@Composable
internal fun ThinLine(modifier: Modifier = Modifier) {
    Spacer(modifier.fillMaxWidth().height(1.dp).background(stationPaint().line))
}

internal enum class Sign { BACK, CLOSE, SEARCH, SAVE, FIND, TUNE, PERSON, HOME }

/** Simple line icons drawn on a 24 by 24 grid. */
@Composable
internal fun SignIcon(sign: Sign, color: Color, modifier: Modifier = Modifier, size: Dp = 24.dp, filled: Boolean = false, thick: Float = 2.4f) {
    Canvas(modifier.size(size)) {
        val u = this.size.width / 24f
        val stroke = Stroke(width = thick * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun lines(close: Boolean, vararg p: Float) = Path().apply {
            moveTo(p[0] * u, p[1] * u)
            for (i in 2 until p.size step 2) lineTo(p[i] * u, p[i + 1] * u)
            if (close) close()
        }
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
            drawLine(color, Offset(x1 * u, y1 * u), Offset(x2 * u, y2 * u), strokeWidth = thick * u, cap = StrokeCap.Round)
        fun ring(x: Float, y: Float, r: Float) {
            if (filled) drawCircle(SignYellow, r * u, Offset(x * u, y * u))
            drawCircle(color, r * u, Offset(x * u, y * u), style = stroke)
        }
        when (sign) {
            Sign.BACK -> drawPath(lines(false, 15f, 4f, 7f, 12f, 15f, 20f), color, style = stroke)
            Sign.CLOSE -> { line(5f, 5f, 19f, 19f); line(19f, 5f, 5f, 19f) }
            Sign.SEARCH -> { ring(10.5f, 10.5f, 6.5f); line(15.5f, 15.5f, 21f, 21f) }
            Sign.SAVE -> {
                val mark = lines(true, 6f, 3f, 18f, 3f, 18f, 21f, 12f, 16.5f, 6f, 21f)
                if (filled) drawPath(mark, SignYellow)
                drawPath(mark, color, style = stroke)
            }
            Sign.FIND -> { line(12f, 2f, 12f, 4f); ring(12f, 8f, 3f); line(12f, 11.5f, 12f, 13.5f); ring(12f, 17f, 3f); line(12f, 20.5f, 12f, 22f) }
            Sign.TUNE -> { line(3f, 7f, 11f, 7f); line(19f, 7f, 21f, 7f); ring(15f, 7f, 3f); line(3f, 17f, 5f, 17f); line(13f, 17f, 21f, 17f); ring(9f, 17f, 3f) }
            Sign.PERSON -> {
                ring(12f, 8f, 4f)
                drawArc(color, 180f, 180f, false, Offset(4.5f * u, 15f * u), Size(15f * u, 12f * u), style = stroke)
                line(4.5f, 21f, 19.5f, 21f)
            }
            Sign.HOME -> drawPath(lines(true, 3f, 11f, 12f, 3f, 21f, 11f, 21f, 21f, 3f, 21f), color, style = stroke)
        }
    }
}

/** A 48 dp touch area with an icon, and words beside it when they are given. */
@Composable
internal fun Tap(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    sign: Sign? = null,
    showLabel: Boolean = sign == null,
    color: Color = stationPaint().ink,
    filled: Boolean = false,
    underline: Boolean = false
) {
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .widthIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { if (!showLabel) contentDescription = label }
            .padding(horizontal = if (showLabel) 12.dp else 0.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
    ) {
        if (sign != null) SignIcon(sign, color, filled = filled)
        if (showLabel) Words(label, 17f, weight = FontWeight.SemiBold, color = color, underline = underline)
    }
}

/** All, Flats, Rooms, Sharing, PG. They move to a second line when the text is large. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun KindTabs(words: StationWords, selected: HomeKind?, onSelect: (HomeKind?) -> Unit, modifier: Modifier = Modifier, size: Float = 17f) {
    val paint = stationPaint()
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(22.dp)) {
        (listOf<HomeKind?>(null) + HomeKind.entries).forEach { kind ->
            val on = kind == selected
            Box(
                modifier = Modifier
                    .heightIn(min = 50.dp)
                    .selectable(selected = on, role = Role.Tab, onClick = { onSelect(kind) })
                    .testTag("station_kind_" + (kind?.name ?: "ALL").lowercase())
                    .drawBehind {
                        if (on) drawRect(SignYellow, Offset(0f, this.size.height - 4.dp.toPx()), Size(this.size.width, 4.dp.toPx()))
                    },
                contentAlignment = Alignment.Center
            ) {
                Words(words.kindTab(kind), size, weight = if (on) FontWeight.Bold else FontWeight.Medium, color = if (on) paint.ink else paint.grey)
            }
        }
    }
}

@Composable
internal fun Note(title: String, text: String, margin: Dp, modifier: Modifier = Modifier, button: String? = null, onClick: () -> Unit = {}) {
    val paint = stationPaint()
    Column(modifier.fillMaxWidth().background(paint.bg).padding(horizontal = margin, vertical = 32.dp)) {
        Words(title, 26f, Modifier.semantics { heading() }, FontWeight.Bold, lineHeight = 1.15f)
        Spacer(Modifier.height(8.dp))
        Words(text, 18f, Modifier.widthIn(max = 340.dp), color = paint.grey, lineHeight = 1.35f)
        if (button != null) {
            Spacer(Modifier.height(8.dp))
            Box(Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.CenterStart) {
                Words(button, 18f, weight = FontWeight.SemiBold, underline = true)
            }
        }
    }
}

@Composable
internal fun LoadingLines(label: String, margin: Dp) {
    val paint = stationPaint()
    Column(
        Modifier.fillMaxWidth().background(paint.bg).padding(horizontal = margin, vertical = 32.dp).semantics { contentDescription = label },
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        listOf(0.7f, 0.45f, 0.6f).forEach { Spacer(Modifier.fillMaxWidth(it).height(22.dp).background(paint.quiet)) }
    }
}

enum class StationTab { FIND, SAVED, ACCOUNT }

/** The bottom bar: Find, Saved, Account. */
@Composable
fun StationBar(selected: StationTab, isHindi: Boolean, onSelect: (StationTab) -> Unit, modifier: Modifier = Modifier) {
    val paint = stationPaint()
    val words = StationWords(isHindi)
    Column(modifier.fillMaxWidth().background(paint.bg)) {
        ThinLine()
        Row(Modifier.fillMaxWidth().navigationBarsPadding()) {
            StationTab.entries.forEach { tab ->
                val on = tab == selected
                val color = if (on) paint.ink else paint.grey
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 64.dp)
                        .selectable(selected = on, role = Role.Tab, onClick = { onSelect(tab) })
                        .testTag(
                            when (tab) {
                                StationTab.FIND -> "nav_tab_home"
                                StationTab.SAVED -> "nav_tab_saved"
                                StationTab.ACCOUNT -> "nav_tab_account"
                            }
                        )
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
                ) {
                    SignIcon(
                        when (tab) {
                            StationTab.FIND -> Sign.FIND
                            StationTab.SAVED -> Sign.SAVE
                            StationTab.ACCOUNT -> Sign.PERSON
                        },
                        color, filled = on, thick = 2f
                    )
                    Words(
                        when (tab) {
                            StationTab.FIND -> words.find
                            StationTab.SAVED -> words.saved
                            StationTab.ACCOUNT -> words.account
                        },
                        14f, weight = if (on) FontWeight.Bold else FontWeight.Medium, color = color, align = TextAlign.Center
                    )
                }
            }
        }
    }
}
