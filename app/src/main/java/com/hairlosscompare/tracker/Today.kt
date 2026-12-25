package com.hairlosscompare.tracker

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun TodayScreen(model: AppModel) = Screen("Today", action = { IconButton(onClick = { model.open(Page.Settings) }) { Icon(Icons.Outlined.Settings, "Settings") } }) {
    val diary = model.diary
    val reading = remember(diary.kept, diary.today) { diary.reading } ?: return@Screen
    var allReasons by rememberSaveable { mutableStateOf(false) }
    ExampleNote(model)
    Card {
        Text("Month ${reading.month} ${diary.treatment.onIt}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
        Text(reading.title.replaceFirstChar(Char::uppercase), style = MaterialTheme.typography.titleLarge)
        Text(reading.line, style = MaterialTheme.typography.bodyLarge)
        MonthLine(reading.month, reading.first, reading.judge)
        val last = diary.kept.shots.maxOfOrNull { it.day }
        MainButton(when { last == null -> "Take your first photo"; last <= Day.ago(26) -> "Take this month's photo"; else -> "See my photos" }) { model.tab = Tab.Photos }
    }
    Daily(diary)
    Card("Next check") {
        Text("${Day.words(reading.next.on)}, at month ${reading.next.month}", style = MaterialTheme.typography.bodyLarge)
        ReminderSwitch("Remind me of a photo every month", diary.reminders.photo != null) { on -> diary.reminders = diary.reminders.copy(photo = if (on) minOf(28, LocalDate.now().dayOfMonth) else null) }
    }
    Card("Why it says this") {
        Column(Modifier.animateContentSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            reading.reasons.take(if (allReasons) 99 else 2).forEachIndexed { at, reason ->
                if (at > 0) HorizontalDivider()
                ReasonLine(reason)
            }
        }
        if (reading.reasons.size > 2) TextButton(onClick = { allReasons = !allReasons }) { Text(if (allReasons) "Show less" else "Show all ${reading.reasons.size} reasons", fontWeight = FontWeight.SemiBold) }
    }
    Card {
        LinkRow("What it costs from here", "Your treatment, and what else you could add", strong = true, end = { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = quietInk) }) { model.tab = Tab.Prices }
    }
    Text("Not medical advice. Show a doctor your photos before you start, change or stop a treatment.", Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodySmall, color = quietInk)
}

@Composable
private fun Daily(diary: Diary) = Card {
    val touch = LocalHapticFeedback.current
    val today = diary.today
    val done = diary.isDone(today)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Done today?", style = MaterialTheme.typography.titleMedium)
            Text(diary.steadiness?.let { (days, of) -> "$days of the last $of ${if (of == 1) "day" else "days"}" } ?: "Tick each day you use it", style = MaterialTheme.typography.bodyMedium, color = quietInk)
        }
        IconButton(onClick = { touch.performHapticFeedback(HapticFeedbackType.LongPress); diary.tick(today) }, Modifier.size(56.dp)) {
            Icon(if (done) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked, if (done) "Done today" else "Mark today as done", Modifier.size(46.dp), tint = if (done) filled else faintInk)
        }
    }
    Row(Modifier.fillMaxWidth()) {
        for (back in 6 downTo 0) {
            val day = Day.ago(back)
            val on = diary.isDone(day)
            val says = "${Day.words(day)}, ${if (on) "done" else "not done"}"
            Column(
                Modifier.weight(1f).clip(CircleShape).clickable(role = Role.Checkbox) { diary.tick(day) }.semantics(mergeDescendants = true) { contentDescription = says }.padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(Day.date(day).dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.US), style = MaterialTheme.typography.bodySmall, color = quietInk)
                Box(Modifier.size(24.dp).background(if (on) filled else MaterialTheme.colorScheme.surfaceVariant, CircleShape))
            }
        }
    }
}

/** A switch that asks the phone for leave to notify when it is turned on, and says where to give it when it was refused. */
@Composable
fun ReminderSwitch(words: String, on: Boolean, set: (Boolean) -> Unit) {
    val context = LocalContext.current
    var refused by rememberSaveable { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (Reminders.allowed(context)) set(true) else refused = true }
    val turn = { to: Boolean ->
        when {
            !to || Reminders.allowed(context) -> set(to)
            android.os.Build.VERSION.SDK_INT >= 33 -> ask.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            else -> refused = true
        }
    }
    Row(Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = turn).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(words, Modifier.weight(1f).padding(end = 12.dp), style = MaterialTheme.typography.bodyLarge)
        Switch(on, null, colors = SwitchDefaults.colors(checkedTrackColor = filled, checkedThumbColor = Color.White))
    }
    if (refused) AlertDialog(
        onDismissRequest = { refused = false },
        title = { Text("Notifications are off") },
        text = { Text("Allow notifications for Hair Tracker, then switch the reminder on again.") },
        confirmButton = { TextButton({ refused = false; context.startActivity(android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)) }) { Text("Open settings") } },
        dismissButton = { TextButton({ refused = false }) { Text("Not now") } },
    )
}
