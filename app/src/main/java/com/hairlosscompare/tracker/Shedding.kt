package com.hairlosscompare.tracker

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.TextStyle as MonthStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max

@Composable
fun SheddingScreen(model: AppModel) = Screen("Shedding") {
    val diary = model.diary
    val counts = diary.counts
    ExampleNote(model)
    if (counts.size > 1) Card("Hairs in 60 seconds") {
        CountChart(counts)
        val change = counts.last().hairs - counts.first().hairs
        val since = "since ${Day.brief(counts.first().day)}"
        Text(if (change == 0) "The same $since." else "${abs(change)} ${if (change < 0) "fewer" else "more"} $since.", style = MaterialTheme.typography.bodyMedium, color = quietInk)
    }
    Card("The 60-second comb count") {
        Text("Before you wash your hair, comb it forward for 60 seconds over a towel of another color. Then count the hairs on the comb and the towel.", style = MaterialTheme.typography.bodyLarge)
        MainButton("Start the timer") { model.open(Page.Comb) }
    }
    if (diary.audience == "men") Card("What is usual") { ReasonLine(Because(Engine.facts.comb, Engine.facts.combSource)) }
    Card("How to read it") {
        Text("Compare your counts with each other, a week or more apart. Some people shed more in the first weeks of minoxidil. A sudden jump that lasts is a reason to see a doctor.", style = MaterialTheme.typography.bodyMedium)
    }
    if (counts.isNotEmpty()) Card("Your counts") {
        Column {
            counts.reversed().forEach { count ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(Day.brief(count.day), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Text("${count.hairs} ${if (count.hairs == 1) "hair" else "hairs"}", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                    IconButton(onClick = { diary.remove(count) }) { Icon(Icons.Outlined.DeleteOutline, "Delete the count of ${Day.words(count.day)}", tint = quietInk) }
                }
            }
        }
    }
}

@Composable
private fun CountChart(counts: List<ShedCount>) {
    val ink = filled
    val grid = MaterialTheme.colorScheme.outlineVariant
    val label = MaterialTheme.typography.bodySmall.copy(color = quietInk)
    val strong = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    val measurer = rememberTextMeasurer()
    val says = "Your counts over time: " + counts.joinToString { "${it.hairs} on ${Day.brief(it.day)}" }
    Canvas(Modifier.fillMaxWidth().height(210.dp).clearAndSetSemantics { contentDescription = says }) {
        val from = Day.date(counts.first().day)
        val span = max(1L, ChronoUnit.DAYS.between(from, Day.date(counts.last().day)))
        val step = listOf(5, 10, 20, 50, 100, 200, 500).first { counts.maxOf { c -> c.hairs } * 1.2 / it <= 5 || it == 500 }
        val top = step * ceil(counts.maxOf { it.hairs } * 1.2 / step).toFloat().coerceAtLeast(1f)
        val leftSide = 30.dp.toPx()
        val bottom = size.height - 24.dp.toPx()
        val edge = 10.dp.toPx()
        fun x(day: LocalDate) = leftSide + edge + (size.width - leftSide - edge * 2) * ChronoUnit.DAYS.between(from, day) / span
        fun y(hairs: Float) = bottom - (bottom - 8.dp.toPx()) * hairs / top
        for (line in 0..(top / step).toInt()) {
            val at = y(line * step.toFloat())
            drawLine(grid, Offset(leftSide, at), Offset(size.width, at), 1.dp.toPx())
            val words = measurer.measure("${line * step}", label)
            drawText(words, topLeft = Offset(leftSide - words.size.width - 6.dp.toPx(), at - words.size.height / 2f))
        }
        var month = from.withDayOfMonth(1).plusMonths(1)
        val every = max(1L, ChronoUnit.MONTHS.between(from, Day.date(counts.last().day)) / 4 + 1)
        while (!month.isAfter(Day.date(counts.last().day))) {
            val words = measurer.measure(month.month.getDisplayName(MonthStyle.SHORT, Locale.US), label)
            drawText(words, topLeft = Offset((x(month) - words.size.width / 2f).coerceIn(leftSide, size.width - words.size.width), bottom + 6.dp.toPx()))
            month = month.plusMonths(every)
        }
        val points = counts.map { Offset(x(Day.date(it.day)), y(it.hairs.toFloat())) }
        drawPath(Path().apply { points.forEachIndexed { at, p -> if (at == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) } }, ink, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        points.forEachIndexed { at, p ->
            drawCircle(ink, 4.5.dp.toPx(), p)
            if (at == 0 || at == points.lastIndex) {
                val words = measurer.measure("${counts[at].hairs}", strong)
                drawText(words, topLeft = Offset((p.x - words.size.width / 2f).coerceAtMost(size.width - words.size.width), p.y - words.size.height - 7.dp.toPx()))
            }
        }
    }
}

@Composable
fun CombScreen(model: AppModel) {
    val touch = LocalHapticFeedback.current
    val window = LocalView.current
    var end by rememberSaveable { mutableLongStateOf(0L) }
    var left by rememberSaveable { mutableFloatStateOf(60f) }
    var over by rememberSaveable { mutableStateOf(false) }
    var typed by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val save = { typed.toIntOrNull()?.let { model.diary.add(it); model.back() } }

    LaunchedEffect(end) {
        while (end > 0 && !over) {
            left = max(0f, (end - System.currentTimeMillis()) / 1000f)
            if (left == 0f) { touch.performHapticFeedback(HapticFeedbackType.LongPress); over = true }
            delay(50)
        }
    }
    DisposableEffect(end) { window.keepScreenOn = end > 0; onDispose { window.keepScreenOn = false } }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(insets()), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().padding(8.dp)) { IconButton(onClick = model::back) { Icon(Icons.Outlined.Close, "Close") } }
        Column(Modifier.weight(1f).widthIn(max = 520.dp).padding(horizontal = 24.dp), Arrangement.spacedBy(22.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
            if (over) {
                Text("How many hairs?", style = MaterialTheme.typography.headlineMedium)
                Text("Count the comb and the towel.", style = MaterialTheme.typography.bodyLarge, color = quietInk)
                OutlinedTextField(
                    typed, { typed = it.filter(Char::isDigit).take(3) }, Modifier.width(200.dp).focusRequester(focus).semantics { contentDescription = "Hairs counted" }, singleLine = true,
                    textStyle = TextStyle(fontSize = 56.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurface),
                    placeholder = { Text("0", Modifier.fillMaxWidth(), fontSize = 56.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, color = faintInk) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { save() }),
                    colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer, unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer),
                )
                LaunchedEffect(Unit) { focus.requestFocus() }
            } else {
                val ink = filled
                val track = MaterialTheme.colorScheme.surfaceVariant
                val seconds = ceil(left).toInt()
                Box(Modifier.size(250.dp).clearAndSetSemantics { contentDescription = "$seconds seconds left" }, Alignment.Center) {
                    Canvas(Modifier.fillMaxSize().padding(7.dp)) {
                        drawCircle(track, style = Stroke(14.dp.toPx()))
                        drawArc(ink, -90f, 360f * left / 60f, false, style = Stroke(14.dp.toPx(), cap = StrokeCap.Round))
                    }
                    Text("$seconds", fontSize = 84.sp, fontWeight = FontWeight.Bold)
                }
                Text(if (end == 0L) "Comb forward, from the back of the top to the front" else "Keep combing", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Normal, textAlign = TextAlign.Center)
            }
        }
        Column(Modifier.widthIn(max = 520.dp).padding(24.dp), Arrangement.spacedBy(10.dp)) {
            if (over) MainButton("Save", enabled = typed.toIntOrNull() != null) { save() }
            else {
                if (end == 0L) MainButton("Start") { end = System.currentTimeMillis() + 60_000 }
                MainButton("I already counted", quiet = true) { over = true }
            }
        }
    }
}
