package com.hairlosscompare.tracker

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

@Serializable data class UsState(val code: String, val name: String)
@Serializable data class Offer(
    val id: String, val seller: String, val product: String, val price: String, val monthlyUsd: Double? = null, val yearUsd: Double,
    val yearExact: Boolean, val firstYear: Boolean = false, val notIn: List<String> = emptyList(), val onlyIn: List<String> = emptyList(), val page: String,
) {
    val yearWords get() = if (firstYear) "the first year" else "a year"
    fun serves(state: String?) = state == null || (state !in notIn && (onlyIn.isEmpty() || state in onlyIn))
}
@Serializable data class Cap(val id: String, val maker: String, val name: String, val price: String, val light: String, val cleared: String, val page: String)
@Serializable data class PriceFile(
    val version: Int, val checked: String, val disclosure: String, val states: List<UsState> = emptyList(),
    val offers: Map<String, List<Offer>> = emptyMap(), val caps: List<Cap> = emptyList(),
)

/**
 * The website's prices of FDA-approved products and FDA-cleared caps. The copy inside the app opens with no connection; the current one is read
 * when there is one, the same file for everyone, so nothing about the person is in the request.
 */
class PriceBook(private val context: Context) {
    private val stored = File(context.cacheDir, "prices.json")
    private var readAt = 0L
    var file by mutableStateOf(listOfNotNull(
        decode(context.assets.open("prices.json").use { it.readBytes().decodeToString() }),
        runCatching { stored.readText() }.getOrNull()?.let(::decode),
    ).maxBy { it.checked })
        private set

    fun offers(key: String, state: String?) = file.offers[key].orEmpty().filter { it.serves(state) }
    fun stateName(code: String?) = file.states.firstOrNull { it.code == code }?.name ?: "Every state"

    suspend fun refresh() {
        if (System.currentTimeMillis() - readAt < 3_600_000) return
        val raw = withContext(Dispatchers.IO) {
            runCatching {
                val line = URL(Site.PRICES).openConnection() as HttpURLConnection
                line.connectTimeout = 15_000
                line.readTimeout = 15_000
                try { if (line.responseCode == 200) line.inputStream.use { it.readBytes().decodeToString() } else null } finally { line.disconnect() }
            }.getOrNull()
        } ?: return
        val fresh = decode(raw)?.takeIf { it.checked >= file.checked } ?: return
        file = fresh
        readAt = System.currentTimeMillis()
        withContext(Dispatchers.IO) { runCatching { stored.writeText(raw) } }
    }

    companion object {
        private const val VERSION = 1
        fun decode(raw: String): PriceFile? = runCatching { json.decodeFromString<PriceFile>(raw) }.getOrNull()?.takeIf { it.version == VERSION && it.offers.isNotEmpty() }
    }
}

object Money {
    fun words(usd: Double): String = "$" + NumberFormat.getIntegerInstance(Locale.US).format(usd.roundToInt())
}
