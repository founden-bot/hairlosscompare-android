package com.hairlosscompare.tracker

import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import android.util.AtomicFile
import androidx.core.util.writeText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import java.io.File
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlin.math.max
import kotlin.math.min

@Serializable data class Plan(val treatment: String, val audience: String, val area: String, val started: String, val state: String? = null, val monthly: Double? = null)
@Serializable data class Shot(val id: String, val view: String, val day: String, val measure: Measure)
@Serializable data class ShedCount(val id: String, val day: String, val hairs: Int)
@Serializable data class Votes(val now: Int = 0, val then: Int = 0, val same: Int = 0, val thenId: String, val nowId: String) {
    val total get() = now + then + same
}

/** Daily: minutes after midnight. Photo: a day of the month, 1 to 28. */
@Serializable data class ReminderTimes(val daily: Int? = null, val photo: Int? = null)
@Serializable data class Kept(
    val plan: Plan? = null, val shots: List<Shot> = emptyList(), val counts: List<ShedCount> = emptyList(), val done: List<String> = emptyList(),
    val votes: Votes? = null, val reminders: ReminderTimes = ReminderTimes(), val example: Boolean = false,
)

enum class Pick { Now, Then, Same }

/** The places a person photographs, in the words that fit them. */
object Spot {
    val all = listOf("crown", "hairline", "top")
    fun name(view: String, audience: String) = when (view) {
        "crown" -> "Crown"
        "hairline" -> "Hairline"
        else -> if (audience == "women") "Part line" else "Top"
    }

    fun tip(view: String, audience: String) = when (view) {
        "crown" -> "Stand under the same lamp with your back to a wall. Hold the phone above the back of your head, or ask someone to take it."
        "hairline" -> "Face a window, pull your hair back and lift your eyebrows. Hold the phone level with your forehead."
        else -> if (audience == "women") "Part your hair in the middle, tip your head down and hold the phone straight above the part." else "Tip your head down and hold the phone straight above it."
    }
}

/** Everything the person keeps in the app, on this phone only: one JSON file and the photos beside it. */
class Diary(private val context: Context) {
    private val folder = File(context.filesDir, "diary").apply { mkdirs() }
    private val file = AtomicFile(File(folder, "diary.json"))
    private val images = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 6 / 1024).toInt()) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount / 1024
    }

    var kept by mutableStateOf(runCatching { json.decodeFromString<Kept>(file.readFully().decodeToString()) }.getOrElse { Kept() })
        private set

    /** Moves on when the app comes back on another day. */
    var today by mutableStateOf(Day.today)

    private fun keep(next: Kept) {
        kept = next
        file.writeText(json.encodeToString(next))
    }

    // The plan
    val plan get() = kept.plan
    val example get() = kept.example
    val audience get() = kept.plan?.audience ?: "men"
    val treatment get() = Engine.treatment(kept.plan?.treatment.orEmpty())
    var reminders: ReminderTimes
        get() = kept.reminders
        set(value) { keep(kept.copy(reminders = value)); Reminders.set(context, value) }

    fun start(plan: Plan) = keep(kept.copy(plan = plan, example = false))
    fun change(edit: (Plan) -> Plan) { kept.plan?.let { keep(kept.copy(plan = edit(it))) } }

    // Photos
    fun shots(view: String) = kept.shots.filter { it.view == view }.sortedWith(compareBy({ it.day }, { it.id }))
    fun shot(id: String?) = kept.shots.firstOrNull { it.id == id }
    private fun photo(id: String) = File(folder, "$id.jpg")

    fun held(id: String, side: Int): Bitmap? = images.get("$id/$side")
    suspend fun image(id: String, side: Int): Bitmap? = held(id, side) ?: withContext(Dispatchers.IO) {
        runCatching { Photo.open(photo(id).readBytes(), side) }.getOrNull()?.also { images.put("$id/$side", it) }
    }

    suspend fun add(image: Bitmap, view: String, day: String): Shot? = withContext(Dispatchers.Default) {
        runCatching {
            val shot = Shot("${System.currentTimeMillis()}-${UUID.randomUUID()}", view, day, Photo.measure(image))
            photo(shot.id).outputStream().use { check(image.compress(Bitmap.CompressFormat.JPEG, 88, it)) }
            withContext(Dispatchers.Main) { keep(kept.copy(shots = kept.shots + shot)) }
            shot
        }.getOrNull()
    }

    fun move(shot: Shot, day: String) = keep(kept.copy(shots = kept.shots.map { if (it.id == shot.id) it.copy(day = day) else it }))
    fun remove(shot: Shot) {
        photo(shot.id).delete()
        val votes = kept.votes?.takeIf { it.thenId != shot.id && it.nowId != shot.id }
        keep(kept.copy(shots = kept.shots.filter { it.id != shot.id }, votes = votes))
    }

    /** The two photos the reading is about: the two people picked between, else the first and the last of the place they are treating. */
    val pair: Pair<Shot, Shot>?
        get() {
            kept.votes?.let { v -> shot(v.thenId)?.let { a -> shot(v.nowId)?.let { b -> return a to b } } }
            val own = when (kept.plan?.area) { "hairline" -> "hairline"; "crown" -> "crown"; else -> "top" }
            return (listOf(own) + Spot.all).map(::shots).firstOrNull { it.size > 1 && it.first().day < it.last().day }?.let { it.first() to it.last() }
        }
    val votes get() = kept.votes
    fun vote(pick: Pick, then: Shot, now: Shot) {
        val was = kept.votes?.takeIf { it.thenId == then.id && it.nowId == now.id } ?: Votes(thenId = then.id, nowId = now.id)
        keep(kept.copy(votes = when (pick) { Pick.Now -> was.copy(now = was.now + 1); Pick.Then -> was.copy(then = was.then + 1); Pick.Same -> was.copy(same = was.same + 1) }))
    }

    // Counts and days
    val counts get() = kept.counts.sortedWith(compareBy({ it.day }, { it.id }))
    fun add(hairs: Int, day: String = Day.today) = keep(kept.copy(counts = kept.counts + ShedCount("${System.nanoTime()}", day, hairs)))
    fun remove(count: ShedCount) = keep(kept.copy(counts = kept.counts.filter { it.id != count.id }))
    fun isDone(day: String) = day in kept.done
    fun tick(day: String) = keep(kept.copy(done = if (isDone(day)) kept.done - day else kept.done + day))

    /** Days done of the last 30, or of the days since the first one ticked where that is fewer. */
    val steadiness: Pair<Int, Int>?
        get() {
            val first = kept.done.minOrNull() ?: return null
            val days = min(30, max(1, ChronoUnit.DAYS.between(Day.date(first), LocalDate.now()).toInt() + 1))
            return (0 until days).count { isDone(Day.ago(it)) } to days
        }

    // The reading
    val reading: Reading?
        get() {
            val plan = kept.plan ?: return null
            val pair = pair
            return Engine.read(ReadingInput(
                plan.treatment, plan.audience, plan.area, plan.started,
                votes = kept.votes?.let { ReadingInput.Picks(it.now, it.then, it.same) },
                pairOn = pair?.let { ReadingInput.Pair(it.first.day, it.second.day) },
                photosDiffer = pair?.let { Engine.apart(it.first.measure, it.second.measure) },
            ), today)
        }

    fun place(day: String) = Engine.place(kept.plan?.started ?: Day.month(LocalDate.now()), day)

    fun deleteEverything() {
        folder.listFiles().orEmpty().forEach { it.delete() }
        File(context.cacheDir, "shared").deleteRecursively()
        images.evictAll()
        kept = Kept()
        Reminders.set(context, ReminderTimes())
    }

    /** A made-up record with drawn pictures, for someone who wants to see the app before starting. Every screen says it is one. */
    suspend fun showExample() {
        deleteEverything()
        val start = LocalDate.now().minusMonths(7)
        val drawn = withContext(Dispatchers.Default) {
            listOf(7 to 0.16, 5 to 0.20, 3 to 0.34, 1 to 0.50, 0 to 0.62).mapIndexed { at, (month, fullness) ->
                val day = if (month == 7) "${Day.month(start)}-15" else LocalDate.now().minusMonths(month.toLong()).toString()
                val image = Photo.crown(fullness)
                Shot("example-$at", "crown", day, Photo.measure(image)).also { shot -> photo(shot.id).outputStream().use { image.compress(Bitmap.CompressFormat.JPEG, 88, it) } }
            }
        }
        keep(Kept(
            plan = Plan("minoxidil", "men", "crown", Day.month(start)), shots = drawn,
            counts = listOf(196 to 34, 160 to 41, 128 to 27, 96 to 19, 62 to 14, 30 to 12, 2 to 11).mapIndexed { at, (back, hairs) -> ShedCount("example-$at", Day.ago(back), hairs) },
            done = (1 until 30).filter { it != 9 && it != 17 }.map { Day.ago(it) },
            votes = Votes(now = 3, thenId = drawn.first().id, nowId = drawn.last().id), example = true,
        ))
    }
}
