package com.hairlosscompare.tracker

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.mozilla.javascript.Context
import org.mozilla.javascript.Function
import org.mozilla.javascript.ScriptableObject
import org.mozilla.javascript.Undefined
import java.io.InputStream
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

@Serializable data class Source(val id: String, val name: String, val address: String? = null, val readOn: String)
@Serializable data class Because(val text: String, val source: Source? = null)
@Serializable data class Treatment(val key: String, val label: String, val onIt: String, val noun: String, val audiences: List<String>)
@Serializable data class Facts(val readOn: String, val comb: String, val combSource: Source, val treatments: List<Treatment>, val sources: List<Source>)
@Serializable data class NextCheck(val month: Int, val on: String)
@Serializable data class Way(val key: String, val title: String, val why: String, val offers: String)
@Serializable data class Reading(
    val month: Int, val verdict: String, val title: String, val line: String, val next: NextCheck, val changeFirst: Boolean,
    val first: Int, val judge: Int, val reasons: List<Because>, val costKey: String? = null, val stopping: String, val ways: List<Way>,
)
@Serializable data class Measure(val light: Double, val sharp: Double, val rim: Double? = null)

/** What the reading is made from, in the words of the website's own code. */
@Serializable data class ReadingInput(
    val treatment: String, val audience: String, val area: String, val started: String,
    val votes: Picks?, val pairOn: Pair?, val photosDiffer: String?,
) {
    @Serializable data class Picks(val now: Int, val then: Int, val same: Int)
    @Serializable data class Pair(val then: String, val now: String)
}

/**
 * The website's reading rules (assets/engine.js, bundled from its source by scripts/engine.sh), so the app and the site never say two things of
 * one record. They run in Rhino, a script engine written in Java, one call at a time.
 */
object Engine {
    private val lock = Any()
    private lateinit var scope: ScriptableObject
    private lateinit var api: ScriptableObject
    lateinit var facts: Facts
        private set
    private val answers = LinkedHashMap<List<Any?>, String?>()

    fun load(code: InputStream) = synchronized(lock) {
        if (::facts.isInitialized) return@synchronized
        with(Context.enter()) {
            try {
                begin(this)
                scope = initStandardObjects()
                evaluateString(scope, code.bufferedReader().use { it.readText() }, "engine.js", 1, null)
                api = scope.get("Engine", scope) as ScriptableObject
            } finally { Context.exit() }
        }
        facts = json.decodeFromString(ask("meta")!!)
    }

    private fun begin(context: Context) {
        context.setInterpretedMode(true)
        context.languageVersion = Context.VERSION_ES6
    }

    /** The answer when it is text, else null. A question already asked is not worked out twice. */
    private fun ask(name: String, vararg words: Any?): String? = synchronized(lock) {
        val question = listOf(name, *words)
        if (question in answers) return@synchronized answers[question]
        run(name, *words).also {
            if (answers.size > 600) answers.clear()
            answers[question] = it
        }
    }

    private fun run(name: String, vararg words: Any?): String? = synchronized(lock) {
        val context = Context.enter()
        try {
            begin(context)
            val given = words.map { if (it is FloatArray) context.newArray(scope, Array<Any>(it.size) { at -> it[at].toDouble() }) else it }.toTypedArray()
            val answer = (api.get(name, api) as Function).call(context, scope, api, given)
            if (answer == null || Undefined.isUndefined(answer)) null else Context.toString(answer)
        } finally { Context.exit() }
    }

    fun treatment(key: String) = facts.treatments.firstOrNull { it.key == key } ?: facts.treatments[0]
    fun read(input: ReadingInput, today: String): Reading = json.decodeFromString(ask("read", json.encodeToString(input), today)!!)

    /** "Start", "Month 4", "2 months before". */
    fun place(started: String, day: String): String = ask("place", started, day).orEmpty()

    fun measure(middle: FloatArray, whole: FloatArray, side: Int): Measure = json.decodeFromString(run("measure", middle, whole, side.toDouble())!!)

    /** Why two photos cannot be compared, or null when they can. */
    fun apart(a: Measure, b: Measure): String? = ask("apart", json.encodeToString(a), json.encodeToString(b))
}

/** Days are kept as "2026-12-24" on the person's own calendar, so a photo taken late at night is not tomorrow's. */
object Day {
    private fun format(pattern: String) = DateTimeFormatter.ofPattern(pattern, Locale.US)
    private val long = format("MMMM d, yyyy")
    private val short = format("MMM d, yyyy")
    private val monthLong = format("MMMM yyyy")

    val today: String get() = LocalDate.now().toString()
    fun date(day: String): LocalDate = runCatching { LocalDate.parse(day) }.getOrElse { LocalDate.now() }
    fun month(date: LocalDate): String = YearMonth.from(date).toString()
    fun words(day: String): String = date(day).format(long)
    fun brief(day: String): String = date(day).format(short)
    fun monthWords(month: String): String = date("$month-15").format(monthLong)
    fun ago(days: Int): String = LocalDate.now().minusDays(days.toLong()).toString()
}
