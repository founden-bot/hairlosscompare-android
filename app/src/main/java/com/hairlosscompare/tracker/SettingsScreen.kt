package com.hairlosscompare.tracker

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ArrowOutward
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun SettingsScreen(model: AppModel) = Screen("Settings", back = model::back) {
    val diary = model.diary
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sure by rememberSaveable { mutableStateOf(false) }
    val more = @Composable { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = quietInk) }
    val out = @Composable { Icon(Icons.Outlined.ArrowOutward, null, tint = quietInk) }
    Card("My treatment") { LinkRow("Treatment and start", end = more) { model.open(Page.MyPlan) } }
    Card("Reminders") {
        val times = diary.reminders
        Column {
            ReminderSwitch("Every day", times.daily != null) { diary.reminders = diary.reminders.copy(daily = if (it) 21 * 60 else null) }
            times.daily?.let { at -> Setting("At") { TimeButton(at) { diary.reminders = diary.reminders.copy(daily = it) } } }
            ReminderSwitch("A photo every month", times.photo != null) { diary.reminders = diary.reminders.copy(photo = if (it) minOf(28, LocalDate.now().dayOfMonth) else null) }
            times.photo?.let { day -> Setting("On day") { Chooser("On day $day of the month", (1..28).toList(), day, { "$it" }) { diary.reminders = diary.reminders.copy(photo = it) } } }
        }
        Text("A reminder never names your treatment.", style = MaterialTheme.typography.bodySmall, color = quietInk)
    }
    Card("For your doctor") {
        LinkRow("Make a one-page summary", "A PDF with your photos and counts", end = { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = quietInk) }) {
            scope.launch { Summary.write(context, diary) }
        }
    }
    Card("About") {
        Column {
            LinkRow("Sources", end = more) { model.open(Page.Sources) }
            HorizontalDivider()
            LinkRow("Help", end = out) { context.browse(Site.help) }
            HorizontalDivider()
            LinkRow("Privacy policy", end = out) { context.browse(Site.privacy) }
        }
    }
    TextButton(onClick = { sure = true }) { Text("Delete everything", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyLarge) }
    Text(
        "Your photos, counts and dates are kept on this phone only. Hair Loss Tracker is made by HairLossCompare. It is for adults, it is not a doctor and it does not diagnose. Show a doctor your photos before you start, change or stop a treatment.",
        Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodySmall, color = quietInk,
    )
    if (sure) AlertDialog(
        onDismissRequest = { sure = false }, title = { Text("Delete every photo, count and reminder from the app?") },
        confirmButton = { TextButton({ sure = false; model.deleteEverything() }) { Text("Delete everything", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton({ sure = false }) { Text("Keep it") } },
    )
}

@Composable
private fun Setting(words: String, control: @Composable () -> Unit) = Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(words, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
    control()
}

@Composable
fun PlanScreen(model: AppModel) = Screen("My treatment", back = model::back) {
    val diary = model.diary
    val plan = diary.plan ?: return@Screen
    val areas = mapOf("crown" to "Crown", "hairline" to "Hairline", "all" to "All over the top")
    Card {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Labelled("Whose hair") {
                Chooser("Whose hair", listOf("men", "women"), plan.audience, { if (it == "men") "A man's" else "A woman's" }) { to ->
                    diary.change { it.copy(audience = to, treatment = if (to in Engine.treatment(it.treatment).audiences) it.treatment else "minoxidil") }
                }
            }
            Labelled("Treatment") {
                Chooser("Treatment", Engine.facts.treatments.filter { plan.audience in it.audiences }, diary.treatment, { it.label }) { to -> diary.change { it.copy(treatment = to.key) } }
            }
            Labelled("Thinning") { Chooser("Thinning", areas.keys.toList(), plan.area, areas::getValue) { to -> diary.change { it.copy(area = to) } } }
            Labelled("Month you started") { MonthPicker(plan.started) { to -> diary.change { it.copy(started = to) } } }
        }
    }
}

@Composable
private fun Labelled(words: String, control: @Composable () -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Text(words, style = MaterialTheme.typography.bodyMedium, color = quietInk)
    control()
}

@Composable
fun SourcesScreen(model: AppModel) = Screen("Sources", back = model::back) {
    SelectionContainer {
        Card {
            Engine.facts.sources.forEachIndexed { at, source ->
                if (at > 0) HorizontalDivider()
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(source.name.replaceFirstChar(Char::uppercase), style = MaterialTheme.typography.bodyLarge)
                    source.address?.let { Text(it.removePrefix("https://").removePrefix("www."), style = MaterialTheme.typography.bodySmall, color = quietInk) }
                }
            }
        }
    }
    Text("Read by HairLossCompare on ${Day.words(Engine.facts.readOn)}. Hold an address to copy it.", Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodySmall, color = quietInk)
}

@Composable
private fun Pill(words: String, open: () -> Unit) = Surface(onClick = open, shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer) {
    Text(words, Modifier.padding(horizontal = 14.dp, vertical = 11.dp), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
}

/** A day that can be corrected, never one still to come. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayButton(day: String, set: (String) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Pill(Day.brief(day)) { open = true }
    if (!open) return
    val state = rememberDatePickerState(
        initialSelectedDateMillis = Day.date(day).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        yearRange = 2000..LocalDate.now().year,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = !Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate().isAfter(LocalDate.now())
            override fun isSelectableYear(year: Int) = year <= LocalDate.now().year
        },
    )
    DatePickerDialog(
        onDismissRequest = { open = false },
        confirmButton = { TextButton({ open = false; state.selectedDateMillis?.let { set(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString()) } }) { Text("OK") } },
        dismissButton = { TextButton({ open = false }) { Text("Cancel") } },
    ) { DatePicker(state, showModeToggle = false) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeButton(minutes: Int, set: (Int) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Pill(LocalTime.of(minutes / 60, minutes % 60).format(DateTimeFormatter.ofPattern("h:mm a", Locale.US))) { open = true }
    if (!open) return
    val state = rememberTimePickerState(minutes / 60, minutes % 60, is24Hour = false)
    AlertDialog(
        onDismissRequest = { open = false }, title = { Text("Remind me at") }, text = { TimePicker(state) },
        confirmButton = { TextButton({ open = false; set(state.hour * 60 + state.minute) }) { Text("OK") } },
        dismissButton = { TextButton({ open = false }) { Text("Cancel") } },
    )
}
