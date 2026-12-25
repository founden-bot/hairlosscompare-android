package com.hairlosscompare.tracker

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import androidx.exifinterface.media.ExifInterface
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

object Photo {
    const val SIDE = 1400
    private const val SAMPLE = 160
    private val smooth = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)

    /** Upright and no larger than asked, so a 48-megapixel photo never fills the memory. */
    fun open(raw: ByteArray, largest: Int = 2800, mirrored: Boolean = false): Bitmap? {
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(raw, 0, raw.size, size)
        if (size.outWidth <= 0) return null
        var step = 1
        while (max(size.outWidth, size.outHeight) / (step * 2) >= largest) step *= 2
        val image = BitmapFactory.decodeByteArray(raw, 0, raw.size, BitmapFactory.Options().apply { inSampleSize = step }) ?: return null
        val turn = Matrix()
        when (runCatching { ExifInterface(raw.inputStream()).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> turn.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> turn.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> turn.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> turn.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> turn.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { turn.postRotate(90f); turn.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_TRANSVERSE -> { turn.postRotate(270f); turn.postScale(-1f, 1f) }
        }
        if (mirrored) turn.postScale(-1f, 1f)
        val fit = largest.toFloat() / max(image.width, image.height)
        if (fit < 1f) turn.postScale(fit, fit)
        return if (turn.isIdentity) image else Bitmap.createBitmap(image, 0, 0, image.width, image.height, turn, true)
    }

    /** The day a picture says it was taken. */
    fun day(raw: ByteArray): String? = runCatching {
        ExifInterface(raw.inputStream()).getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)?.take(10)?.replace(':', '-')?.let { LocalDate.parse(it) }
    }.getOrNull()?.takeIf { it.year >= 2000 && !it.isAfter(LocalDate.now()) }?.toString()

    /** The light and sharpness of the middle of a picture and the light around it, measured as the website measures them. */
    fun measure(image: Bitmap): Measure {
        fun grey(part: Float): FloatArray {
            val side = (min(image.width, image.height) * part).toInt().coerceAtLeast(1)
            val left = (image.width - side) / 2
            val top = (image.height - side) / 2
            // Halved step by step, so every pixel of a large photo counts in the small one.
            var small = Bitmap.createBitmap(image, left, top, side, side)
            while (small.width >= SAMPLE * 2) small = Bitmap.createScaledBitmap(small, small.width / 2, small.height / 2, true)
            small = Bitmap.createScaledBitmap(small, SAMPLE, SAMPLE, true)
            val pixels = IntArray(SAMPLE * SAMPLE)
            small.getPixels(pixels, 0, SAMPLE, 0, 0, SAMPLE, SAMPLE)
            return FloatArray(pixels.size) { 0.299f * Color.red(pixels[it]) + 0.587f * Color.green(pixels[it]) + 0.114f * Color.blue(pixels[it]) }
        }
        return Engine.measure(grey(0.7f), grey(1f), SAMPLE)
    }

    /** The square a person lined up: the picture filling it, zoomed and moved (in shares of the side) under the first photo. */
    fun square(image: Bitmap, zoom: Float, x: Float, y: Float, side: Int = SIDE): Bitmap {
        val scale = max(side.toFloat() / image.width, side.toFloat() / image.height) * zoom
        val width = image.width * scale
        val height = image.height * scale
        val left = (side - width) / 2 + x * side
        val top = (side - height) / 2 + y * side
        return Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888).also {
            Canvas(it).apply { drawColor(Color.BLACK); drawBitmap(image, null, RectF(left, top, left + width, top + height), smooth) }
        }
    }

    /** The picture that is shared: both photos, their months and nothing else about the person. */
    fun sideBySide(left: Bitmap, right: Bitmap, leftWords: String, rightWords: String, example: Boolean): Bitmap {
        val half = 840
        val gap = 20
        val edge = 40
        val out = Bitmap.createBitmap(edge * 2 + half * 2 + gap, edge + half + 170, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out).apply { drawColor(Color.WHITE) }
        val words = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 48f; textAlign = Paint.Align.CENTER; typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL) }
        listOf(left to leftWords, right to rightWords).forEachIndexed { at, (image, label) ->
            val x = edge + at * (half + gap)
            canvas.save()
            canvas.clipPath(Path().apply { addRoundRect(RectF(x.toFloat(), edge.toFloat(), (x + half).toFloat(), (edge + half).toFloat()), 28f, 28f, Path.Direction.CW) })
            canvas.drawBitmap(image, null, Rect(x, edge, x + half, edge + half), smooth)
            canvas.restore()
            canvas.drawText(label, x + half / 2f, edge + half + 66f, words)
        }
        canvas.drawText(if (example) "Example from Hair Loss Tracker" else "Made with Hair Loss Tracker", out.width / 2f, edge + half + 128f, Paint(words).apply { color = Color.rgb(102, 102, 102); textSize = 30f })
        return out
    }

    /** The example's pictures: a crown seen from above, drawn hair by hair. Nobody's photo. */
    fun crown(fullness: Double, side: Int = 1000): Bitmap {
        val dice = Random(20261224)
        val image = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(image)
        canvas.drawColor(Color.rgb(204, 212, 209))
        val x0 = side * 0.5f
        val y0 = side * 0.48f
        canvas.clipPath(Path().apply { addOval(RectF(side * 0.03f, -side * 0.06f, side * 0.97f, side * 1.06f), Path.Direction.CW) })
        canvas.drawPaint(Paint().apply { shader = RadialGradient(x0, y0, side * 0.55f, Color.rgb(204, 163, 138), Color.rgb(179, 135, 110), Shader.TileMode.CLAMP) })
        val hair = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
        val path = Path()
        repeat(15000) {
            val r = sqrt(dice.nextDouble()) * 0.66
            val angle = dice.nextDouble() * 2 * PI
            val edge = min(1.0, r / (0.29 * (1 + 0.22 * sin(angle * 3 + 0.6))))
            val chance = fullness + (1 - fullness) * edge.pow(2.6)
            if (dice.nextDouble() > chance) return@repeat
            val fromX = x0 + (cos(angle) * r * side).toFloat()
            val fromY = y0 + (sin(angle) * r * side).toFloat()
            val turn = angle + 1.05 - min(r, 0.4) * 1.4 + (dice.nextDouble() - 0.5) * 0.6
            val length = ((0.05 + min(r, 0.35) * 0.24 + dice.nextDouble() * 0.03) * side * (0.55 + 0.45 * chance)).toFloat()
            val toX = fromX + cos(turn).toFloat() * length
            val toY = fromY + sin(turn).toFloat() * length
            val shade = dice.nextDouble()
            hair.color = Color.argb(235, ((0.13 + shade * 0.17) * 255).toInt(), ((0.085 + shade * 0.11) * 255).toInt(), ((0.06 + shade * 0.08) * 255).toInt())
            hair.strokeWidth = side / 1000f * (1.5f + 1.5f * chance.toFloat())
            path.rewind()
            path.moveTo(fromX, fromY)
            path.quadTo((fromX + toX) / 2 + cos(turn - PI / 2).toFloat() * length * 0.16f, (fromY + toY) / 2 + sin(turn - PI / 2).toFloat() * length * 0.16f, toX, toY)
            canvas.drawPath(path, hair)
        }
        return image
    }
}
