package com.hairlosscompare.tracker

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.graphics.withTranslation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** One page for a doctor: what, since when, the two photos and the counts. */
object Summary {
    suspend fun write(context: Context, diary: Diary) {
        val plan = diary.plan ?: return
        val reading = diary.reading ?: return
        val pair = diary.pair
        val photos = pair?.let { listOf(it.first, it.second).map { shot -> shot to diary.image(shot.id, Photo.SIDE) } }.orEmpty()
        val pdf = PdfDocument()
        withContext(Dispatchers.Default) {
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(612, 792, 1).create())
            val canvas = page.canvas
            val teal = Color.rgb(15, 118, 110)
            canvas.drawRoundRect(48f, 40f, 78f, 70f, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = teal })
            context.getDrawable(R.drawable.ic_mark)?.apply { bounds = Rect(50, 42, 76, 68); draw(canvas) }
            val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            fun ink(size: Float, face: Typeface, shade: Int) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; typeface = face; color = shade }
            canvas.drawText("HairLossCompare", 87f, 60f, ink(14f, medium, teal))
            var y = 92f
            fun words(text: String, size: Float, face: Typeface = Typeface.DEFAULT, gap: Float = 6f, grey: Boolean = false) {
                val layout = StaticLayout.Builder.obtain(text, 0, text.length, ink(size, face, if (grey) Color.rgb(97, 97, 97) else Color.BLACK), 516).setLineSpacing(2f, 1f).build()
                canvas.withTranslation(48f, y) { layout.draw(this) }
                y += layout.height + gap
            }
            words("Hair loss treatment summary", 22f, Typeface.DEFAULT_BOLD, 4f)
            words("${if (diary.example) "Example. " else ""}Made on ${Day.words(Day.today)} from the person's own photos and notes", 10.5f, grey = true)
            y += 10
            words("Treatment: ${diary.treatment.label}", 13f, medium)
            words("Started: ${Day.monthWords(plan.started)}, now month ${reading.month}", 13f)
            diary.steadiness?.let { (done, of) -> words("Used on $done of the last $of days", 13f) }
            y += 10
            if (photos.isNotEmpty()) {
                photos.forEachIndexed { at, (shot, image) ->
                    val left = 48 + at * 264
                    image?.let { canvas.drawBitmap(it, null, Rect(left, y.toInt(), left + 252, y.toInt() + 252), Paint(Paint.FILTER_BITMAP_FLAG)) }
                    canvas.drawText("${diary.place(shot.day)}, ${Day.brief(shot.day)}", left.toFloat(), y + 271, ink(12f, medium, Color.BLACK))
                }
                y += 286
                diary.votes?.takeIf { it.total > 0 }?.let { words("Without the dates, ${it.now} of ${it.total} picked the newer photo as fuller, ${it.then} the older one, and ${it.same} saw no difference.", 12f) }
                Engine.apart(pair!!.first.measure, pair.second.measure)?.let { words("$it, so the two are hard to compare.", 12f) }
                y += 8
            }
            if (diary.counts.isNotEmpty()) {
                words("Hairs shed in a 60-second comb count", 13f, medium)
                words(diary.counts.takeLast(8).joinToString("     ") { "${Day.brief(it.day)}: ${it.hairs}" }, 12f)
                y += 8
            }
            words("Made with Hair Loss Tracker by HairLossCompare. Not a diagnosis.", 10f, grey = true)
            pdf.finishPage(page)
        }
        context.share("Hair treatment summary.pdf", "application/pdf") { file -> file.outputStream().use(pdf::writeTo) }
        pdf.close()
    }
}
