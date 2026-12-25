package com.hairlosscompare.tracker

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random

@Composable
fun PhotosScreen(model: AppModel) = Screen("Photos") {
    val diary = model.diary
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val own = diary.plan?.area.let { if (it == "all" || it == null) "top" else it }
    var view by rememberSaveable { mutableStateOf(own) }
    var thenId by rememberSaveable(view) { mutableStateOf<String?>(null) }
    var nowId by rememberSaveable(view) { mutableStateOf<String?>(null) }
    var trouble by rememberSaveable { mutableStateOf<String?>(null) }
    val shots = remember(diary.kept, view) { diary.shots(view) }
    val library = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) scope.launch {
            val opened = withContext(Dispatchers.IO) { runCatching { context.contentResolver.openInputStream(uri)!!.use { it.readBytes() }.let { raw -> Photo.open(raw)?.to(Photo.day(raw) ?: Day.today) } }.getOrNull() }
            if (opened == null) trouble = "Try another photo, or take a new one." else model.open(Page.Align(view, opened.first, opened.second, taken = false))
        }
    }

    ExampleNote(model)
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        Spot.all.forEachIndexed { at, spot ->
            SegmentedButton(
                selected = view == spot, onClick = { view = spot }, shape = SegmentedButtonDefaults.itemShape(at, Spot.all.size), icon = {},
                colors = SegmentedButtonDefaults.colors(inactiveContainerColor = MaterialTheme.colorScheme.surfaceContainer, activeBorderColor = MaterialTheme.colorScheme.outlineVariant, inactiveBorderColor = MaterialTheme.colorScheme.outlineVariant),
            ) { Text(Spot.name(spot, diary.audience), fontWeight = if (view == spot) FontWeight.SemiBold else FontWeight.Normal) }
        }
    }
    val then = shots.firstOrNull { it.id == thenId } ?: shots.firstOrNull()
    val now = shots.firstOrNull { it.id == nowId } ?: shots.lastOrNull()
    if (then != null && now != null && then.id != now.id) Comparison(model, shots, then, now, { thenId = it }, { nowId = it })
    else if (then != null) Card {
        SquarePhoto(diary, then.id, "Your photo of ${Day.words(then.day)}", Modifier.clickable(role = Role.Button) { model.open(Page.One(then.id)) })
        Text("${diary.place(then.day)}, ${Day.brief(then.day)}", style = MaterialTheme.typography.titleMedium)
        Text("Your next photo goes beside this one.", style = MaterialTheme.typography.bodyMedium, color = quietInk)
    }
    else Card("Your first photo") {
        Text(Spot.tip(view, diary.audience), style = MaterialTheme.typography.bodyLarge)
        Text("Dry hair, the same lamp every time.", style = MaterialTheme.typography.bodyMedium, color = quietInk)
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        MainButton("Take photo", icon = Icons.Outlined.PhotoCamera) { model.open(Page.Camera(view)) }
        MainButton("Add from library", quiet = true, icon = Icons.Outlined.PhotoLibrary) { library.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    }
    if (shots.size > 1) Card("All ${Spot.name(view, diary.audience).lowercase()} photos") {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            shots.reversed().chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { shot ->
                        val says = "${diary.place(shot.day)}, ${Day.words(shot.day)}"
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button) { model.open(Page.One(shot.id)) }.semantics(mergeDescendants = true) { contentDescription = says }, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            SquarePhoto(diary, shot.id, null, side = 420, corner = 10)
                            Text(diary.place(shot.day), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
    trouble?.let { AlertDialog(onDismissRequest = { trouble = null }, title = { Text("That photo did not open") }, text = { Text(it) }, confirmButton = { TextButton({ trouble = null }) { Text("OK") } }) }
}

@Composable
private fun Comparison(model: AppModel, shots: List<Shot>, then: Shot, now: Shot, pickThen: (String) -> Unit, pickNow: (String) -> Unit) = Card {
    val diary = model.diary
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val left by shotImage(diary, then.id)
    val right by shotImage(diary, now.id)
    CompareSlider(left, right, diary.place(then.day), diary.place(now.day))
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        val words = { s: Shot -> Day.brief(s.day) }
        Chooser("Older photo: ${Day.words(then.day)}", shots, then, words) { pickThen(it.id) }
        Chooser("Newer photo: ${Day.words(now.day)}", shots, now, words) { pickNow(it.id) }
    }
    Engine.apart(then.measure, now.measure)?.let {
        Row {
            Icon(Icons.Outlined.Lightbulb, null, Modifier.padding(end = 10.dp).size(22.dp), tint = quietInk)
            Text("$it, so these two settle nothing. Take the next one in the same light.", style = MaterialTheme.typography.bodyMedium)
        }
    }
    MainButton("Let someone pick, without the dates", quiet = true) { model.open(Page.Blind(then.id, now.id)) }
    diary.votes?.takeIf { it.thenId == then.id && it.nowId == now.id && it.total > 0 }?.let {
        Text("${it.total} ${if (it.total == 1) "pick" else "picks"} so far: ${it.now} for the newer photo, ${it.then} for the older one, ${it.same} for no difference.", style = MaterialTheme.typography.bodyMedium, color = quietInk)
    }
    TextButton(enabled = left != null && right != null, onClick = {
        scope.launch {
            val picture = withContext(Dispatchers.Default) { Photo.sideBySide(left!!, right!!, diary.place(then.day), diary.place(now.day), diary.example) }
            context.share("side-by-side.jpg", "image/jpeg") { file -> file.outputStream().use { picture.compress(Bitmap.CompressFormat.JPEG, 92, it) } }
        }
    }) {
        Icon(Icons.Outlined.Share, null, Modifier.padding(end = 8.dp).size(20.dp))
        Text("Share side by side", fontWeight = FontWeight.SemiBold)
    }
}

/** Two photos on top of each other with a line to drag between them. A finger that moves up or down still scrolls the page. */
@Composable
fun CompareSlider(left: Bitmap?, right: Bitmap?, leftWords: String, rightWords: String) {
    var at by rememberSaveable { mutableFloatStateOf(0.5f) }
    val move = { to: Float -> at = to.coerceIn(0.03f, 0.97f) }
    BoxWithConstraints(
        Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primaryContainer)
            .pointerInput(Unit) { detectHorizontalDragGestures(onDragStart = { move(it.x / size.width) }) { change, _ -> change.consume(); move(change.position.x / size.width) } }
            .clearAndSetSemantics {
                contentDescription = "Two photos: $leftWords and $rightWords"
                progressBarRangeInfo = ProgressBarRangeInfo(at, 0.03f..0.97f)
                setProgress { move(it); true }
            },
    ) {
        right?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        left?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize().drawWithContent { clipRect(right = size.width * at) { this@drawWithContent.drawContent() } }, contentScale = ContentScale.Crop) }
        val line = maxWidth * at
        Box(Modifier.offset(x = line - 1.5.dp).width(3.dp).fillMaxHeight().background(Color.White))
        Box(Modifier.align(Alignment.CenterStart).offset(x = line - 21.dp).size(42.dp).background(Color.White, CircleShape), Alignment.Center) { Icon(Icons.Outlined.SwapHoriz, null, tint = Color(0xFF0F766E)) }
        if (at > 0.2f) Tag(leftWords, Modifier.align(Alignment.TopStart))
        if (at < 0.8f) Tag(rightWords, Modifier.align(Alignment.TopEnd))
    }
}

@Composable
private fun Tag(words: String, modifier: Modifier) =
    Text(words, modifier.padding(10.dp).background(Color.Black.copy(alpha = 0.6f), CircleShape).padding(horizontal = 11.dp, vertical = 5.dp), Color.White, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)

/** One photo, with its day to correct and the way to delete it. */
@Composable
fun OneScreen(model: AppModel, page: Page.One) {
    val diary = model.diary
    val shot = diary.shot(page.id) ?: return
    var sure by rememberSaveable { mutableStateOf(false) }
    Screen(Spot.name(shot.view, diary.audience), back = model::back) {
        SquarePhoto(diary, shot.id, "Your photo of ${Day.words(shot.day)}", corner = 18)
        Card {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Taken on", style = MaterialTheme.typography.bodyLarge)
                    Text(diary.place(shot.day), style = MaterialTheme.typography.bodyMedium, color = quietInk)
                }
                DayButton(shot.day) { diary.move(shot, it) }
            }
        }
        TextButton(onClick = { sure = true }) { Text("Delete this photo", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyLarge) }
    }
    if (sure) AlertDialog(
        onDismissRequest = { sure = false }, title = { Text("Delete this photo from the app?") },
        confirmButton = { TextButton({ sure = false; model.back(); diary.remove(shot) }) { Text("Delete photo", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton({ sure = false }) { Text("Keep it") } },
    )
}

/** The trials' own way of judging: someone picks the fuller head without knowing which photo is newer. */
@Composable
fun BlindScreen(model: AppModel, page: Page.Blind) {
    val diary = model.diary
    val then = diary.shot(page.then) ?: return
    val now = diary.shot(page.now) ?: return
    var stage by rememberSaveable { mutableStateOf("ask") }
    var newerFirst by rememberSaveable { mutableStateOf(Random.nextBoolean()) }
    val vote = { pick: Pick -> diary.vote(pick, then, now); stage = "thanks" }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(insets()), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().padding(8.dp)) {
            if (stage == "thanks") TextButton(onClick = model::back) { Text("Done", fontWeight = FontWeight.SemiBold) } else IconButton(onClick = model::back) { Icon(Icons.Outlined.Close, "Close") }
        }
        if (stage == "pick") Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Which one has more hair?", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            for ((letter, shot) in listOf("A" to if (newerFirst) now else then, "B" to if (newerFirst) then else now)) {
                val says = "Photo $letter has more hair"
                Box(Modifier.fillMaxWidth(0.82f).clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button) { vote(if (shot.id == now.id) Pick.Now else Pick.Then) }.semantics(mergeDescendants = true) { contentDescription = says }) {
                    SquarePhoto(diary, shot.id, null, corner = 16)
                    Text(says, Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color.Black.copy(alpha = 0.6f)).padding(vertical = 10.dp), Color.White, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
                }
            }
            MainButton("I see no difference", Modifier.padding(bottom = 16.dp), quiet = true) { vote(Pick.Same) }
        } else {
            val thanks = stage == "thanks"
            Column(Modifier.weight(1f).padding(horizontal = 28.dp), Arrangement.spacedBy(16.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
                Icon(if (thanks) Icons.Outlined.CheckCircle else Icons.Outlined.People, null, Modifier.size(58.dp), tint = MaterialTheme.colorScheme.primary)
                Text(if (thanks) "Thank you" else "Hand your phone to someone", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                Text(
                    if (thanks) "Two or three people say more than one. Hand it to the next person, or give the phone back."
                    else "They see two photos without the dates and say which has more hair. Do not tell them which is newer: that is how the trials judge photos.",
                    style = MaterialTheme.typography.bodyLarge, color = quietInk, textAlign = TextAlign.Center,
                )
            }
            Box(Modifier.padding(24.dp)) { MainButton(if (thanks) "Next person" else "Show the photos") { newerFirst = Random.nextBoolean(); stage = "pick" } }
        }
    }
}
