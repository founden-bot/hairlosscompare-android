package com.hairlosscompare.tracker

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Light = lightColorScheme(
    primary = Color(0xFF0F766E), onPrimary = Color.White, primaryContainer = Color(0xFFE3F1EF), onPrimaryContainer = Color(0xFF0F766E),
    secondary = Color(0xFF0F766E), onSecondary = Color.White, secondaryContainer = Color(0xFFE3F1EF), onSecondaryContainer = Color(0xFF0F766E),
    background = Color(0xFFF5F6F4), onBackground = Color(0xFF161A19), surface = Color(0xFFF5F6F4), onSurface = Color(0xFF161A19),
    surfaceVariant = Color(0xFFE6E9E7), onSurfaceVariant = Color(0xFF59605E), surfaceTint = Color.White,
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White, surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White, surfaceContainerHighest = Color(0xFFE6E9E7), outline = Color(0xFFB4BBB8), outlineVariant = Color(0xFFE1E5E3),
)
private val Dark = darkColorScheme(
    primary = Color(0xFF2DD4BF), onPrimary = Color(0xFF04302B), primaryContainer = Color(0xFF12302D), onPrimaryContainer = Color(0xFF5EEAD4),
    secondary = Color(0xFF2DD4BF), onSecondary = Color(0xFF04302B), secondaryContainer = Color(0xFF12302D), onSecondaryContainer = Color(0xFF5EEAD4),
    background = Color(0xFF0C0F0F), onBackground = Color(0xFFECEFEE), surface = Color(0xFF0C0F0F), onSurface = Color(0xFFECEFEE),
    surfaceVariant = Color(0xFF262D2C), onSurfaceVariant = Color(0xFFA5AEAB), surfaceTint = Color(0xFF181D1D),
    surfaceContainerLowest = Color(0xFF181D1D), surfaceContainerLow = Color(0xFF181D1D), surfaceContainer = Color(0xFF181D1D),
    surfaceContainerHigh = Color(0xFF202726), surfaceContainerHighest = Color(0xFF262D2C), outline = Color(0xFF59625F), outlineVariant = Color(0xFF2A3130),
)

/** The system's own face, without the wide letter spacing Material gives running text. */
private val Type = Typography().run {
    copy(
        headlineMedium = headlineMedium.copy(fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = 0.sp),
        titleLarge = titleLarge.copy(fontWeight = FontWeight.Bold, lineHeight = 28.sp, letterSpacing = 0.sp),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 17.sp, letterSpacing = 0.sp),
        bodyLarge = bodyLarge.copy(letterSpacing = 0.sp), bodyMedium = bodyMedium.copy(letterSpacing = 0.sp, lineHeight = 21.sp), bodySmall = bodySmall.copy(letterSpacing = 0.sp, fontSize = 13.sp, lineHeight = 18.sp),
    )
}

/** The one filled color: strong enough for white words on it in both modes. */
val filled @Composable get() = if (isSystemInDarkTheme()) Color(0xFF0D9488) else Color(0xFF0F766E)
val quietInk @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
val faintInk @Composable get() = MaterialTheme.colorScheme.outline

@Composable
fun AppTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (dark) Dark else Light, typography = Type, content = content)

/** A screen of cards. */
@Composable
fun Screen(title: String, back: (() -> Unit)? = null, action: @Composable RowScope.() -> Unit = {}, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).imePadding().verticalScroll(rememberScrollState()).statusBarsPadding()
            .then(if (back != null) Modifier.navigationBarsPadding() else Modifier),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = 620.dp).fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 64.dp), verticalAlignment = Alignment.CenterVertically) {
                if (back != null) IconButton(onClick = back, Modifier.padding(end = 4.dp)) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") }
                Text(title, Modifier.weight(1f).semantics { heading() }, style = if (back != null) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium)
                action()
            }
            content()
            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
fun Card(title: String? = null, shape: Shape = RoundedCornerShape(18.dp), content: @Composable ColumnScope.() -> Unit) =
    Surface(Modifier.fillMaxWidth(), shape = shape, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (title != null) Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }

@Composable
fun MainButton(words: String, modifier: Modifier = Modifier, quiet: Boolean = false, enabled: Boolean = true, icon: ImageVector? = null, onClick: () -> Unit) =
    Button(
        onClick = onClick, enabled = enabled, modifier = modifier.fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (quiet) MaterialTheme.colorScheme.primaryContainer else filled,
            contentColor = if (quiet) MaterialTheme.colorScheme.onPrimaryContainer else Color.White,
        ),
    ) {
        if (icon != null) Icon(icon, null, Modifier.padding(end = 8.dp).size(20.dp))
        Text(words, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }

/** One choice of a short list: the whole row is the button. */
@Composable
fun Choice(title: String, chosen: Boolean, note: String? = null, pick: () -> Unit) =
    Surface(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).selectable(chosen, role = Role.RadioButton, onClick = pick),
        shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainer, border = if (chosen) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
    ) {
        Row(Modifier.heightIn(min = 58.dp).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                if (note != null) Text(note, style = MaterialTheme.typography.bodyMedium, color = quietInk)
            }
            Icon(if (chosen) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked, null, tint = if (chosen) MaterialTheme.colorScheme.primary else faintInk)
        }
    }

/** A reason with the study, label or page it was read from. */
@Composable
fun ReasonLine(reason: Because) = Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
    Text(reason.text, style = MaterialTheme.typography.bodyMedium)
    reason.source?.let { Text("Source: ${it.name}", style = MaterialTheme.typography.bodySmall, color = quietInk) }
}

/** Twelve months or more as a line: where the person is, when the first signs showed and when it can be judged. */
@Composable
fun MonthLine(month: Int, first: Int, judge: Int) {
    val fill = filled
    val track = MaterialTheme.colorScheme.surfaceVariant
    val card = MaterialTheme.colorScheme.surfaceContainer
    val ring = faintInk
    val says = "You are at month $month. The trials began to see a difference at month $first. It can be judged at month $judge."
    Column(Modifier.padding(top = 4.dp).clearAndSetSemantics { contentDescription = says }, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Canvas(Modifier.fillMaxWidth().height(24.dp)) {
            val end = maxOf(12, month, judge).toFloat()
            fun at(m: Int) = (size.width * m / end).coerceIn(12.dp.toPx(), size.width - 12.dp.toPx())
            val middle = size.height / 2
            val thick = 8.dp.toPx()
            drawRoundRect(track, Offset(0f, middle - thick / 2), Size(size.width, thick), CornerRadius(thick))
            drawRoundRect(fill, Offset(0f, middle - thick / 2), Size(at(month), thick), CornerRadius(thick))
            for (mark in listOf(first, judge)) {
                drawCircle(if (mark <= month) fill else card, 8.dp.toPx(), Offset(at(mark), middle))
                drawCircle(if (mark <= month) fill else ring, 7.dp.toPx(), Offset(at(mark), middle), style = Stroke(2.5.dp.toPx()))
            }
            drawCircle(Color.White, 12.dp.toPx(), Offset(at(month), middle))
            drawCircle(fill, 9.dp.toPx(), Offset(at(month), middle), style = Stroke(6.dp.toPx()))
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for ((mark, words) in listOf(first to "the trials began to see a difference", judge to "it can be judged")) {
                Text(buildAnnotatedString { withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append("Month $mark") }; withStyle(SpanStyle(color = quietInk)) { append(": $words") } }, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** Says that what is on the screen is made up, with the way to a record of one's own. */
@Composable
fun ExampleNote(model: AppModel) {
    if (!model.diary.example || storePictures) return
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onSurface) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("This is an example", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text("Drawn pictures and made-up counts", style = MaterialTheme.typography.bodySmall, color = quietInk)
            }
            Button(onClick = { model.deleteEverything() }, colors = ButtonDefaults.buttonColors(containerColor = filled, contentColor = Color.White)) { Text("Start mine") }
        }
    }
}

/** One of the person's photos, read from the phone's storage at the size it is shown. */
@Composable
fun shotImage(diary: Diary, id: String?, side: Int = Photo.SIDE) =
    produceState(id?.let { diary.held(it, side) }, id, side) { value = id?.let { diary.image(it, side) } }

@Composable
fun SquarePhoto(diary: Diary, id: String?, words: String?, modifier: Modifier = Modifier, side: Int = Photo.SIDE, corner: Int = 14) {
    val image by shotImage(diary, id, side)
    Box(modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(corner.dp)).background(MaterialTheme.colorScheme.primaryContainer)) {
        image?.let { Image(it.asImageBitmap(), words, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
    }
}

/** A line of a list that opens something. */
@Composable
fun LinkRow(words: String, note: String? = null, strong: Boolean = false, end: @Composable () -> Unit = {}, open: () -> Unit) =
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClick = open, role = Role.Button).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(words, style = if (strong) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge)
            if (note != null) Text(note, style = MaterialTheme.typography.bodyMedium, color = quietInk)
        }
        end()
    }
