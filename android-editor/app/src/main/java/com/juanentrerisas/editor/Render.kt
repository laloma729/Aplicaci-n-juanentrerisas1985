package com.juanentrerisas.editor

import android.content.Context
import android.graphics.*
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import kotlin.math.max
import kotlin.math.min

/** Dibujo compartido por la vista previa y la exportación: lo que se ve es lo que se guarda. */
object Render {
    private const val YELLOW = 0xFFFFD400.toInt()
    private const val RED = 0xFFE5262F.toInt()

    fun logo(context: Context): Bitmap = BitmapFactory.decodeResource(context.resources, R.drawable.logo_juan)

    /** Tamaño de salida. [shortSide] es 720 o 1080. */
    fun size(format: String, shortSide: Int): Pair<Int, Int> {
        val long = shortSide * 16 / 9
        return when (format) { "1:1" -> shortSide to shortSide; "16:9" -> long to shortSide; else -> shortSide to long }
    }

    private fun textPaint(size: Float, color: Int) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color; textSize = size
        typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
        setShadowLayer(size * 0.08f, 0f, size * 0.05f, Color.BLACK)
    }

    private fun layout(text: String, paint: TextPaint, width: Int): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, max(1, width))
            .setAlignment(Layout.Alignment.ALIGN_CENTER).setMaxLines(5).build()

    private fun block(c: Canvas, text: String, size: Float, color: Int, centerX: Float, top: Float, width: Float, box: Int?) {
        if (text.isBlank()) return
        val l = layout(text, textPaint(size, color), width.toInt())
        if (box != null) {
            val pad = size * 0.35f
            c.drawRoundRect(RectF(centerX - width / 2 - pad, top - pad, centerX + width / 2 + pad, top + l.height + pad), pad, pad, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = box })
        }
        c.save(); c.translate(centerX - width / 2, top); l.draw(c); c.restore()
    }

    fun watermark(c: Canvas, w: Int, h: Int, wm: Watermark, logo: Bitmap) {
        if (!wm.enabled) return
        val margin = min(w, h) * 0.035f
        val width = min(w, h) * wm.size
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        var height: Float
        if (wm.useLogo) height = width * logo.height / logo.width
        else {
            paint.color = Color.WHITE; paint.typeface = Typeface.DEFAULT_BOLD; paint.textSize = 100f
            paint.textSize = 100f * width * 1.6f / paint.measureText("@juanentrerisas1985")
            height = paint.textSize * 1.2f
        }
        val realWidth = if (wm.useLogo) width else width * 1.6f
        val x = when { wm.position.endsWith("izq.") -> margin; wm.position == "Centro" -> (w - realWidth) / 2; else -> w - realWidth - margin }
        val y = when { wm.position.startsWith("Arriba") -> margin; wm.position == "Centro" -> (h - height) / 2; else -> h - height - margin }
        paint.alpha = (wm.alpha * 255).toInt().coerceIn(0, 255)
        if (wm.useLogo) c.drawBitmap(logo, null, RectF(x, y, x + realWidth, y + height), paint)
        else c.drawText("@juanentrerisas1985", x, y + paint.textSize, paint)
    }

    /** Capa transparente con plantilla, título, subtítulo y marca de agua. */
    fun overlay(w: Int, h: Int, edit: VideoEdit, subtitle: String, logo: Bitmap): Bitmap {
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val u = min(w, h).toFloat()
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        val title = edit.title
        val cx = w / 2f
        when (edit.template) {
            "Limpia" -> block(c, title, u * 0.06f, Color.WHITE, cx, h * 0.07f, w * 0.8f, 0x99000000.toInt())
            "Reacción a un lado" -> {
                stroke.color = YELLOW; stroke.strokeWidth = u * 0.015f
                val r = RectF(w - u * 0.36f, h * 0.05f, w - u * 0.04f, h * 0.05f + u * 0.42f)
                c.drawRoundRect(r, u * 0.03f, u * 0.03f, stroke)
                block(c, "REACCIÓN", u * 0.04f, Color.WHITE, r.centerX(), r.bottom + u * 0.02f, r.width() * 0.9f, RED)
                block(c, title, u * 0.06f, YELLOW, w * 0.31f, h * 0.07f, w * 0.52f, null)
            }
            "Texto grande arriba" -> {
                fill.color = 0xE6000000.toInt(); c.drawRect(0f, 0f, w.toFloat(), h * 0.2f, fill)
                block(c, title.uppercase(), u * 0.075f, YELLOW, cx, h * 0.045f, w * 0.9f, null)
            }
            "Salseo limpio" -> {
                fill.color = RED; c.drawRect(0f, h * 0.06f, w.toFloat(), h * 0.09f, fill)
                block(c, "¡SALSEO LIMPIO!", u * 0.05f, Color.WHITE, cx, h * 0.06f, w * 0.9f, null)
                block(c, title, u * 0.06f, Color.BLACK, cx, h * 0.13f, w * 0.78f, YELLOW)
            }
            "Expediente" -> {
                stroke.color = 0xFFD9C79A.toInt(); stroke.strokeWidth = u * 0.045f
                c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), stroke)
                block(c, "EXPEDIENTE", u * 0.06f, RED, w * 0.27f, h * 0.05f, w * 0.4f, 0xF2F5ECD5.toInt())
                block(c, title, u * 0.055f, Color.WHITE, cx, h * 0.15f, w * 0.8f, 0x99000000.toInt())
            }
            "Escenario" -> {
                fill.color = 0xFF9E1020.toInt()
                val side = w * 0.07f
                c.drawRect(0f, 0f, side, h.toFloat(), fill); c.drawRect(w - side, 0f, w.toFloat(), h.toFloat(), fill)
                c.drawRect(0f, 0f, w.toFloat(), h * 0.04f, fill)
                fill.color = YELLOW
                for (i in 0..11) c.drawCircle(w * (i + 0.5f) / 12f, h * 0.04f, u * 0.012f, fill)
                block(c, title, u * 0.065f, YELLOW, cx, h * 0.08f, w * 0.76f, null)
            }
            else -> block(c, title, u * 0.065f, YELLOW, cx, h * 0.08f, w * 0.86f, null)
        }
        if (subtitle.isNotBlank()) {
            val size = u * 0.052f
            val height = layout(subtitle, textPaint(size, Color.WHITE), (w * 0.8f).toInt()).height
            block(c, subtitle, size, Color.WHITE, cx, h * 0.8f - height, w * 0.8f, 0xB3000000.toInt())
        }
        watermark(c, w, h, edit.watermark, logo)
        return b
    }

    fun colorMatrix(filter: String): ColorMatrix {
        val m = ColorMatrix()
        when (filter) {
            "Blanco y negro" -> m.setSaturation(0f)
            "Vivo" -> m.setSaturation(1.45f)
            "Cálido" -> m.setScale(1.12f, 1f, 0.84f, 1f)
            "Frío" -> m.setScale(0.86f, 1f, 1.15f, 1f)
            "Cómic" -> { m.setSaturation(1.7f); m.postConcat(contrastMatrix(1.35f, 0f)) }
        }
        return m
    }

    private fun contrastMatrix(c: Float, brightness: Float): ColorMatrix {
        val t = 128f * (1 - c) + brightness * 255f
        return ColorMatrix(floatArrayOf(c, 0f, 0f, 0f, t, 0f, c, 0f, 0f, t, 0f, 0f, c, 0f, t, 0f, 0f, 0f, 1f, 0f))
    }

    /** Reduce los colores a pocos niveles para el efecto cómic. */
    private fun posterize(b: Bitmap) {
        val px = IntArray(b.width * b.height)
        b.getPixels(px, 0, b.width, 0, 0, b.width, b.height)
        val lut = IntArray(256) { min(255, ((it + 32) / 64) * 64) }
        for (i in px.indices) { val p = px[i]; px[i] = Color.argb(Color.alpha(p), lut[Color.red(p)], lut[Color.green(p)], lut[Color.blue(p)]) }
        b.setPixels(px, 0, b.width, 0, 0, b.width, b.height)
    }

    /** Dibuja la foto rellenando [dst]; zoom y desplazamiento (-1..1) deciden el recorte. */
    private fun cover(c: Canvas, src: Bitmap, dst: RectF, zoom: Float, panX: Float, panY: Float, paint: Paint) {
        val scale = max(dst.width() / src.width, dst.height() / src.height) * zoom
        val dw = src.width * scale
        val dh = src.height * scale
        val left = dst.left - (dw - dst.width()) * (panX + 1) / 2
        val top = dst.top - (dh - dst.height()) * (panY + 1) / 2
        c.save(); c.clipRect(dst); c.drawBitmap(src, null, RectF(left, top, left + dw, top + dh), paint); c.restore()
    }

    fun photo(source: Bitmap, e: PhotoEdit, shortSide: Int, logo: Bitmap): Bitmap {
        val matrix = Matrix().apply { postRotate(e.rotation.toFloat()); if (e.mirror) postScale(-1f, 1f) }
        val src = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        val (w, h) = if (e.format == "Original") {
            val s = shortSide.toFloat() / min(src.width, src.height)
            val f = min(1f, 2400f / (max(src.width, src.height) * s))
            (src.width * s * f).toInt() to (src.height * s * f).toInt()
        } else size(e.format, shortSide)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val m = ColorMatrix().apply { setSaturation(e.saturation) }
        m.postConcat(contrastMatrix(e.contrast, e.brightness))
        m.postConcat(colorMatrix(e.filter))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { colorFilter = ColorMatrixColorFilter(m) }
        cover(c, src, RectF(0f, 0f, w.toFloat(), h.toFloat()), e.zoom, e.panX, e.panY, paint)
        if (e.filter == "Cómic") posterize(out)
        val u = min(w, h).toFloat()
        block(c, e.text, u * 0.08f, YELLOW, w / 2f, h * e.textY, w * 0.9f, null)
        watermark(c, w, h, e.watermark, logo)
        return out
    }

    fun panelRects(layout: String, w: Float, h: Float): List<RectF> {
        val g = w * 0.025f
        val midX = w / 2
        return when (layout) {
            "1 viñeta" -> listOf(RectF(g, g, w - g, h - g))
            "3 viñetas" -> listOf(RectF(g, g, w - g, h / 2 - g / 2), RectF(g, h / 2 + g / 2, midX - g / 2, h - g), RectF(midX + g / 2, h / 2 + g / 2, w - g, h - g))
            "4 viñetas" -> listOf(RectF(g, g, midX - g / 2, h / 2 - g / 2), RectF(midX + g / 2, g, w - g, h / 2 - g / 2), RectF(g, h / 2 + g / 2, midX - g / 2, h - g), RectF(midX + g / 2, h / 2 + g / 2, w - g, h - g))
            else -> listOf(RectF(g, g, w - g, h / 2 - g / 2), RectF(g, h / 2 + g / 2, w - g, h - g))
        }
    }

    fun comic(photos: Map<String, Bitmap>, e: ComicEdit, width: Int, logo: Bitmap): Bitmap {
        val w = width
        val h = width * 4 / 3
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawColor(Color.WHITE)
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = w * 0.009f; color = Color.BLACK }
        panelRects(e.layout, w.toFloat(), h.toFloat()).forEachIndexed { i, r ->
            val p = e.panels[i]
            val photo = photos[p.path]
            if (photo != null) {
                val tile = Bitmap.createBitmap(max(1, r.width().toInt()), max(1, r.height().toInt()), Bitmap.Config.ARGB_8888)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                if (e.comicFilter) paint.colorFilter = ColorMatrixColorFilter(colorMatrix("Cómic"))
                cover(Canvas(tile), photo, RectF(0f, 0f, tile.width.toFloat(), tile.height.toFloat()), p.zoom, p.panX, p.panY, paint)
                if (e.comicFilter) posterize(tile)
                c.drawBitmap(tile, null, r, null)
            } else {
                c.drawRect(r, Paint().apply { color = 0xFF182A43.toInt() })
                block(c, "Viñeta ${i + 1}", w * 0.05f, YELLOW, r.centerX(), r.centerY() - w * 0.03f, r.width() * 0.8f, null)
            }
            c.drawRect(r, border)
        }
        e.bubbles.forEach { bubble(c, w.toFloat(), h.toFloat(), it) }
        watermark(c, w, h, e.watermark, logo)
        return out
    }

    private fun bubble(c: Canvas, w: Float, h: Float, b: Bubble) {
        val size = w * 0.038f
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = size; typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD) }
        val tw = w * b.width
        val l = layout(b.text.ifBlank { " " }, paint, tw.toInt())
        val cx = w * b.x
        val cy = h * b.y
        val body = RectF(cx - tw / 2 - size, cy - l.height / 2 - size * 0.8f, cx + tw / 2 + size, cy + l.height / 2 + size * 0.8f)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (b.type == "Narrador") YELLOW else Color.WHITE }
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = w * 0.006f; color = Color.BLACK; strokeJoin = Paint.Join.ROUND }
        val down = b.tail.startsWith("Abajo")
        val left = b.tail.endsWith("izq.")
        val baseX = if (left) body.left + body.width() * 0.3f else body.right - body.width() * 0.3f
        val tipX = baseX + (if (left) -1 else 1) * size * 1.6f
        val edge = if (down) body.bottom else body.top
        val dir = if (down) 1f else -1f
        var shape = Path()
        when (b.type) {
            "Grito" -> {
                val n = 28
                for (i in 0 until n) {
                    val a = Math.PI * 2 * i / n
                    val k = if (i % 2 == 0) 1.45f else 1.18f
                    val x = cx + (Math.cos(a) * body.width() / 2 * k).toFloat()
                    val y = cy + (Math.sin(a) * body.height() / 2 * k).toFloat()
                    if (i == 0) shape.moveTo(x, y) else shape.lineTo(x, y)
                }
                shape.close()
            }
            "Narrador" -> shape.addRect(body, Path.Direction.CW)
            else -> shape.addRoundRect(body, size * 1.6f, size * 1.6f, Path.Direction.CW)
        }
        if (b.type == "Habla" || b.type == "Grito") {
            val tail = Path().apply {
                moveTo(baseX - size * 0.8f, edge - dir * size * 0.4f); lineTo(tipX, edge + dir * size * 2.4f); lineTo(baseX + size * 0.8f, edge - dir * size * 0.4f); close()
            }
            val joined = Path()
            if (joined.op(shape, tail, Path.Op.UNION)) shape = joined
        }
        c.drawPath(shape, fill); c.drawPath(shape, line)
        if (b.type == "Pensamiento") {
            for (i in 1..3) {
                val r = size * (0.6f - i * 0.13f)
                val x = baseX + (tipX - baseX) * i / 2f
                val y = edge + dir * size * i * 0.9f
                c.drawCircle(x, y, r, fill); c.drawCircle(x, y, r, line)
            }
        }
        c.save(); c.translate(cx - tw / 2, cy - l.height / 2); l.draw(c); c.restore()
    }
}
