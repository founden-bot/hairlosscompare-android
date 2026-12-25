package com.hairlosscompare.tracker

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowOutward
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp

/**
 * The lists that answer for a treatment. A spray or pill holding both medicines is made to order and FDA approves none of them, so this app lists
 * no such product: beside those treatments stand the two medicines in them, each FDA-approved, bought apart.
 */
fun ownLists(costKey: String?, label: String, file: PriceFile): List<Pair<String, String>> = when {
    costKey == null -> emptyList()
    file.offers[costKey].orEmpty().isNotEmpty() -> listOf(label to costKey)
    costKey == "both" || costKey == "finasteride-spray" -> listOf("Finasteride pill" to "finasteride", "Minoxidil for the scalp" to "minoxidil:men")
    else -> emptyList()
}.filter { file.offers[it.second].orEmpty().isNotEmpty() }

@Composable
fun PricesScreen(model: AppModel) = Screen("Prices") {
    val diary = model.diary
    val prices = model.prices
    val plan = diary.plan ?: return@Screen
    val reading = remember(diary.kept, diary.today) { diary.reading } ?: return@Screen
    val state = plan.state
    val paid = plan.monthly
    ExampleNote(model)
    You(model)
    val own = ownLists(reading.costKey, diary.treatment.label, prices.file)
    own.forEach { (title, key) ->
        // What someone pays now is the price of their own treatment, so it is only set beside that.
        val mine = paid.takeIf { own.size == 1 }
        val all = prices.offers(key, state)
        val less = mine?.let { pay -> all.filter { it.yearUsd < pay * 12 }.sortedBy { it.yearUsd } }
        Card(title) {
            if (mine != null) {
                Text(buildAnnotatedString { append("A year at what you pay now: "); withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(Money.words(mine * 12)) } }, style = MaterialTheme.typography.bodyLarge)
                if (less?.isEmpty() == true) Text("You pay no more than the prices compared here.", style = MaterialTheme.typography.bodyMedium, color = quietInk)
            }
            Offers(model, (less?.takeIf { it.isNotEmpty() } ?: all).take(4), mine, less?.isEmpty() != true)
        }
    }
    reading.ways.filter { prices.file.offers[it.offers].orEmpty().isNotEmpty() }.forEach { way ->
        Card(way.title) {
            ReasonLine(Because(way.why))
            Offers(model, prices.offers(way.offers, state).take(2), null)
        }
    }
    Card("If you stop") { Text(reading.stopping, style = MaterialTheme.typography.bodyMedium) }
    if (prices.file.caps.isNotEmpty()) Card("Laser caps") {
        Text("Paid for once. FDA clears a laser cap; it does not approve it the way it approves a medicine.", style = MaterialTheme.typography.bodyMedium, color = quietInk)
        prices.file.caps.forEach { cap -> HorizontalDivider(); PriceRow(cap.name, cap.light, cap.price, null, null, cap.page) }
    }
    Column(Modifier.padding(horizontal = 4.dp), Arrangement.spacedBy(6.dp)) {
        Text("Prices checked by HairLossCompare on ${Day.words(prices.file.checked)}. A seller can change one at any time, so check the total before you pay.", style = MaterialTheme.typography.bodySmall, color = quietInk)
        Text(prices.file.disclosure, style = MaterialTheme.typography.bodySmall, color = quietInk)
    }
}

@Composable
private fun You(model: AppModel) = Card {
    val diary = model.diary
    val focus = LocalFocusManager.current
    val plan = diary.plan ?: return@Card
    var typed by rememberSaveable { mutableStateOf(plan.monthly?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() }.orEmpty()) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("Your state", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Chooser("Your state: ${model.prices.stateName(plan.state)}", listOf<String?>(null) + model.prices.file.states.map { it.code }, plan.state, model.prices::stateName) { code -> diary.change { it.copy(state = code) } }
    }
    HorizontalDivider()
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("You pay a month", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        OutlinedTextField(
            typed,
            { words ->
                typed = words.filter { it.isDigit() || it == '.' }.take(7)
                val usd = typed.toDoubleOrNull()?.takeIf { it > 0 && it < 2000 }
                diary.change { it.copy(monthly = usd) }
            },
            Modifier.width(120.dp).semantics { contentDescription = "What you pay a month, in dollars" }, singleLine = true, shape = RoundedCornerShape(12.dp),
            textStyle = MaterialTheme.typography.bodyLarge.copy(textAlign = TextAlign.End), prefix = { Text("$") }, placeholder = { Text("25", Modifier.fillMaxWidth(), textAlign = TextAlign.End, color = faintInk) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
        )
    }
}

@Composable
private fun Offers(model: AppModel, offers: List<Offer>, paid: Double?, compare: Boolean = true) {
    offers.forEach { offer ->
        HorizontalDivider()
        val saves = paid?.takeIf { compare }?.let { it * 12 - offer.yearUsd }?.takeIf { it >= 1 }
        PriceRow(offer.seller, offer.product, offer.price, ", about ${Money.words(offer.yearUsd)} ${offer.yearWords}", saves?.let { "About ${Money.words(it)} less ${offer.yearWords} than you pay" }, offer.page)
    }
    if (offers.isEmpty()) Text("No price here serves ${model.prices.stateName(model.diary.plan?.state)} today.", style = MaterialTheme.typography.bodyMedium, color = quietInk)
}

/** One price: a tap opens its page on hairlosscompare.com. */
@Composable
private fun PriceRow(name: String, what: String, price: String, year: String?, saves: String?, page: String) {
    val context = LocalContext.current
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClickLabel = "Open hairlosscompare.com", role = Role.Button) { context.browse(Site.page(page)) }.heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 10.dp), Arrangement.spacedBy(2.dp)) {
            Text(name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Text(what, style = MaterialTheme.typography.bodySmall, color = quietInk)
            Text(buildAnnotatedString { append(price); if (year != null) withStyle(SpanStyle(color = quietInk)) { append(year) } }, style = MaterialTheme.typography.bodyMedium)
            if (saves != null) Text(saves, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
        }
        Icon(Icons.Outlined.ArrowOutward, null, tint = MaterialTheme.colorScheme.primary)
    }
}
