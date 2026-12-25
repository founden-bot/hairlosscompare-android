package com.hairlosscompare.tracker

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.LocalHospital
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.activity.compose.BackHandler
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate

/** The first screen, then five short questions. The same questions, in one form, change the plan later (PlanScreen). */
@Composable
fun WelcomeScreen(model: AppModel) = Framed(buttons = {
    MainButton("Start", enabled = !model.busy) { model.open(Page.Setup) }
    if (model.busy) Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), Arrangement.Center, Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(24.dp)); Text("Drawing the example", Modifier.padding(start = 12.dp), color = quietInk) }
    else MainButton("See an example first", quiet = true) { model.showExample() }
}) {
    Box(Modifier.padding(top = 36.dp).background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(20.dp)).padding(12.dp)) {
        Icon(painterResource(R.drawable.ic_mark), null, Modifier.size(54.dp), tint = MaterialTheme.colorScheme.primary)
    }
    Text("See if your hair loss treatment is working", Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
    Text("Hair changes too slowly to see in the mirror. One matching photo a month shows it.", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Normal, color = quietInk)
    Point(Icons.Outlined.CenterFocusStrong, "Photos that match", "Your first photo shows faintly over the camera, so every one is from the same spot.")
    Point(Icons.Outlined.CalendarMonth, "The month that counts", "When your treatment can be judged, from its label and its trials.")
    Point(Icons.Outlined.Lock, "Only on this phone", "No account. Your photos are never uploaded.")
}

@Composable
private fun Framed(buttons: (@Composable ColumnScope.() -> Unit)?, content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).widthIn(max = 620.dp).fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(18.dp), content = content)
        if (buttons != null) Column(Modifier.widthIn(max = 620.dp).fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = buttons)
    }

@Composable
private fun Point(icon: ImageVector, title: String?, words: String) = Row(Modifier.semantics(mergeDescendants = true) {}) {
    Icon(icon, null, Modifier.padding(end = 16.dp, top = 2.dp).size(26.dp), tint = MaterialTheme.colorScheme.primary)
    Column {
        if (title != null) Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
        Text(words, style = if (title != null) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge, color = if (title != null) quietInk else MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
fun SetupScreen(model: AppModel) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    var audience by rememberSaveable { mutableStateOf("") }
    var treatment by rememberSaveable { mutableStateOf("") }
    var area by rememberSaveable { mutableStateOf("") }
    var started by rememberSaveable { mutableStateOf(Day.month(LocalDate.now())) }
    val back: () -> Unit = { if (step > 0) step-- else model.back() }
    BackHandler { back() }
    val buttons: (@Composable ColumnScope.() -> Unit)? = if (step < 3) null else ({
        MainButton(if (step == 3) "Next" else "I am 18 or older, start") {
            if (step == 3) step = 4 else { model.pages.clear(); model.tab = Tab.Today; model.diary.start(Plan(treatment, audience, area, started)) }
        }
    })
    Framed(buttons) {
        IconButton(onClick = back) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") }
        LinearProgressIndicator({ (step + 1) / 5f }, Modifier.fillMaxWidth(), color = filled, trackColor = MaterialTheme.colorScheme.surfaceVariant, drawStopIndicator = {})
        AnimatedContent(step, label = "question") { at ->
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(listOf("Whose hair is it?", "What do you use?", "Where is it thinning?", "When did you start?", "Before you start")[at], Modifier.padding(bottom = 6.dp).semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
                when (at) {
                    0 -> {
                        Choice("A man's", audience == "men") { audience = "men"; treatment = ""; step = 1 }
                        Choice("A woman's", audience == "women") { audience = "women"; treatment = ""; step = 1 }
                    }
                    1 -> {
                        Engine.facts.treatments.filter { audience in it.audiences }.forEach { t -> Choice(t.label, treatment == t.key) { treatment = t.key; step = 2 } }
                        Text("Using something else as well? Choose the one you want to judge.", style = MaterialTheme.typography.bodySmall, color = quietInk)
                    }
                    2 -> {
                        Choice("At the crown", area == "crown", "The top of the back of the head") { area = "crown"; step = 3 }
                        Choice("At the hairline", area == "hairline", "The temples or the front") { area = "hairline"; step = 3 }
                        Choice("All over the top", area == "all") { area = "all"; step = 3 }
                    }
                    3 -> {
                        MonthPicker(started) { started = it }
                        Text("Only the month matters. Not started yet? Leave it on this month.", style = MaterialTheme.typography.bodySmall, color = quietInk)
                    }
                    else -> {
                        Point(Icons.Outlined.MedicalServices, null, "This app is not a doctor. It sets your own photos beside what trials measured and does not diagnose anything.")
                        Point(Icons.Outlined.People, null, "Show a doctor your photos before you start, change or stop a treatment.")
                        Point(Icons.Outlined.LocalHospital, null, "Sudden hair loss, round bald patches, pain or a rash need a doctor, not a tracker.")
                    }
                }
            }
        }
    }
}

/** One of a short list behind a button. */
@Composable
fun <T> Chooser(label: String, options: List<T>, chosen: T, words: (T) -> String, modifier: Modifier = Modifier, pick: (T) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box(modifier) {
        Surface(onClick = { open = true }, shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer) {
            Row(Modifier.heightIn(min = 44.dp).padding(start = 14.dp, end = 8.dp).semantics(mergeDescendants = true) { contentDescription = label }, verticalAlignment = Alignment.CenterVertically) {
                Text(words(chosen), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Icon(Icons.Outlined.UnfoldMore, null, Modifier.padding(start = 4.dp).size(20.dp))
            }
        }
        DropdownMenu(open, { open = false }, Modifier.heightIn(max = 420.dp)) {
            options.forEach { option -> DropdownMenuItem({ Text(words(option), fontWeight = if (option == chosen) FontWeight.SemiBold else FontWeight.Normal) }, { open = false; pick(option) }) }
        }
    }
}

/** The month and year someone started, never in the future. */
@Composable
fun MonthPicker(started: String, pick: (String) -> Unit) {
    val now = LocalDate.now()
    val year = started.take(4).toInt()
    val month = started.drop(5).toInt()
    val names = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
    fun give(y: Int, m: Int) = pick("%04d-%02d".format(y, if (y == now.year) minOf(m, now.monthValue) else m))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Chooser("Month", (1..if (year == now.year) now.monthValue else 12).toList(), month, { names[it - 1] }) { give(year, it) }
        Chooser("Year", (now.year downTo now.year - 14).toList(), year, { "$it" }) { give(it, month) }
    }
}
