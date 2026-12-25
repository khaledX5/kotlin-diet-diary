package io.github.khaledx5.kalteh.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.core.graphics.withClip
import androidx.core.graphics.withTranslation
import io.github.khaledx5.kalteh.R
import io.github.khaledx5.kalteh.domain.EntryState
import io.github.khaledx5.kalteh.domain.Language
import io.github.khaledx5.kalteh.domain.Report
import io.github.khaledx5.kalteh.domain.ReportEntry
import io.github.khaledx5.kalteh.domain.Texts

const val PAGE_WIDTH = 1080

private const val MARGIN = 40f
private const val PADDING = 40f
private const val CARD_GAP = 28f
private const val CORNER = 40f
private const val FOOTER = 44f
private const val CARD_SPACE = 24f
private const val ENTRY_GAP = 10f
private const val PICTURE = 64
private const val PICTURE_PIXELS = 192
private const val DOT = 15f
private const val DOT_SPACE = 50f
private const val LINES_IN_ROW = 10

private const val PAPER = 0xFFE3EBCB.toInt()
private const val INK = 0xFF26331C.toInt()
private const val SOFT_INK = 0xFF4E5B39.toInt()
private const val GREEN = 0xFF3B6E31.toInt()
private const val AMBER = 0xFFC77A0A.toInt()
private const val GRAY = 0xFF8A9871.toInt()
private const val RED = 0xFFB83D24.toInt()

/** A part of a card. A card too tall for one page breaks between strips, but not after one that [keepsNext]. */
private class Strip(val height: Float, val keepsNext: Boolean = false, val draw: (Canvas, Float) -> Unit)

private class Card(val color: Int, val strips: List<Strip>) {
    val height = 2 * CARD_SPACE + strips.sumOf { it.height.toDouble() }.toFloat()
}

class ReportPage(val height: Int, val draw: (Canvas) -> Unit)

/** Draws the report on any canvas, so the picture and the PDF look the same. */
class ReportPainter(private val context: Context, private val texts: Texts) {
    private val rtl = texts.language == Language.ARABIC
    private val typeface = ResourcesCompat.getFont(context, R.font.cairo)
    private val pictures = mutableMapOf<Int, Bitmap>()
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val smooth = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val check = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 4f
        strokeCap = Paint.Cap.ROUND
    }
    private val cardLeft = MARGIN
    private val cardRight = PAGE_WIDTH - MARGIN
    private val inner = cardRight - cardLeft - 2 * PADDING

    /** Pages of at most [maxHeight]; with [fixed] every page has that full height, as paper does. */
    fun pages(report: Report, maxHeight: Int, fixed: Boolean): List<ReportPage> {
        val pages = split(cards(report), maxHeight - 2 * MARGIN - FOOTER)
        return pages.mapIndexed { i, cards ->
            val height = if (fixed) maxHeight else (2 * MARGIN + FOOTER + cards.heightWithGaps()).toInt()
            ReportPage(height) { canvas -> drawPage(canvas, cards, height, "${i + 1} / ${pages.size}") }
        }
    }

    private fun List<Card>.heightWithGaps() =
        sumOf { it.height.toDouble() }.toFloat() + (size - 1).coerceAtLeast(0) * CARD_GAP

    /** A day stays whole on its page whenever a page can hold it. */
    private fun split(cards: List<Card>, room: Float): List<List<Card>> =
        cards.flatMap { cut(it, room) }.fold(listOf(emptyList())) { pages, card ->
            val page = pages.last() + card
            if (page.size == 1 ||
                page.heightWithGaps() <= room
            ) {
                pages.dropLast(1) + listOf(page)
            } else {
                pages + listOf(listOf(card))
            }
        }

    private fun cut(card: Card, room: Float): List<Card> {
        if (card.height <= room) return listOf(card)
        val parts = mutableListOf(emptyList<Strip>())
        card.strips.forEach { strip ->
            val part = parts.last()
            if (part.isEmpty() || Card(card.color, part + strip).height <= room) {
                parts[parts.lastIndex] = part + strip
            } else {
                val moved = part.takeLastWhile { it.keepsNext }.takeIf { it.size < part.size }.orEmpty()
                parts[parts.lastIndex] = part.dropLast(moved.size)
                parts += moved + strip
            }
        }
        return parts.map { Card(card.color, it) }
    }

    private fun cards(report: Report): List<Card> {
        val head = buildList {
            addAll(text(texts.appName, 30f, PAPER))
            addAll(text(report.title, 42f, Color.WHITE, bold = true, keepsNext = true))
            report.hours?.let { addAll(text(it, 34f, PAPER)) }
            report.summary.forEach { addAll(text(it, 34f, PAPER)) }
        }
        val days = report.days.map { day ->
            buildList {
                addAll(text(day.title, 40f, INK, bold = true, keepsNext = true))
                day.entries.forEach { addAll(entry(it)) }
                day.totals.forEach { addAll(text(it, 34f, GREEN, bold = true)) }
                day.note?.let { addAll(text(it, 32f, INK)) }
            }
        }
        return listOf(Card(GREEN, head)) + days.map { Card(Color.WHITE, it) }
    }

    private fun entry(entry: ReportEntry): List<Strip> {
        val images = pieces(entry.log)
        val title = layout(
            entry.title,
            36f,
            if (entry.offPlan) RED else INK,
            true,
            inner - DOT_SPACE - images.size * PICTURE,
        )
        val height = maxOf(title.height, PICTURE) + ENTRY_GAP
        val head = Strip(height, keepsNext = entry.details.isNotEmpty()) { canvas, top ->
            val middle = top + (height + ENTRY_GAP) / 2
            drawState(canvas, entry.state, fromStart(DOT), middle)
            val left = if (rtl) cardRight - PADDING - DOT_SPACE - title.width else cardLeft + PADDING + DOT_SPACE
            canvas.withTranslation(left, middle - title.height / 2f) { title.draw(this) }
            images.forEachIndexed { i, image ->
                val center = fromStart(inner - PICTURE * (i + 0.5f))
                val half = PICTURE / 2f - 4
                val box = RectF(center - half, middle - half, center + half, middle + half)
                canvas.drawBitmap(picture(image), null, box, smooth)
            }
        }
        val lines = entry.details.flatMap {
            text(it.text, 32f, if (it.offPlan) RED else SOFT_INK, bold = it.offPlan, indent = DOT_SPACE)
        }
        return listOf(head) + lines
    }

    private fun fromStart(distance: Float) = if (rtl) cardRight - PADDING - distance else cardLeft + PADDING + distance

    private fun drawState(canvas: Canvas, state: EntryState, x: Float, y: Float) {
        fill.color = when (state) {
            EntryState.COMPLETE -> GREEN
            EntryState.PARTIAL -> AMBER
            EntryState.NOT_LOGGED -> GRAY
            EntryState.EXTRA -> RED
        }
        canvas.drawCircle(x, y, DOT, fill)
        if (state != EntryState.COMPLETE) return
        canvas.drawLine(x - 6, y, x - 1, y + 5, check)
        canvas.drawLine(x - 1, y + 5, x + 7, y - 5, check)
    }

    private fun picture(id: Int) = pictures.getOrPut(id) {
        checkNotNull(ResourcesCompat.getDrawable(context.resources, id, null)).toBitmap(PICTURE_PIXELS, PICTURE_PIXELS)
    }

    private fun layout(text: String, size: Float, color: Int, bold: Boolean, width: Float): StaticLayout {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG)
        paint.typeface = typeface
        paint.textSize = size
        paint.color = color
        paint.fontVariationSettings = "'wght' ${if (bold) 700 else 500}"
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width.toInt())
            .setTextDirection(if (rtl) TextDirectionHeuristics.RTL else TextDirectionHeuristics.LTR)
            .build()
    }

    /** A very long note becomes several strips, so it can go on over the next page. */
    private fun text(
        text: String,
        size: Float,
        color: Int,
        bold: Boolean = false,
        keepsNext: Boolean = false,
        indent: Float = 0f,
    ): List<Strip> {
        val layout = layout(text, size, color, bold, inner - indent)
        val left = cardLeft + PADDING + if (rtl) 0f else indent
        return (0 until layout.lineCount).chunked(LINES_IN_ROW).map { lines ->
            val from = layout.getLineTop(lines.first()).toFloat()
            val height = layout.getLineBottom(lines.last()) - from
            Strip(height, keepsNext) { canvas, top ->
                canvas.withClip(0f, top, PAGE_WIDTH.toFloat(), top + height) {
                    withTranslation(left, top - from) { layout.draw(this) }
                }
            }
        }
    }

    private fun drawPage(canvas: Canvas, cards: List<Card>, height: Int, number: String) {
        canvas.drawColor(PAPER)
        cards.fold(MARGIN) { top, card ->
            val bottom = top + card.height
            fill.color = card.color
            canvas.drawRoundRect(cardLeft, top, cardRight, bottom, CORNER, CORNER, fill)
            card.strips.fold(top + CARD_SPACE) { y, strip ->
                strip.draw(canvas, y)
                y + strip.height
            }
            bottom + CARD_GAP
        }
        val footer = TextPaint(Paint.ANTI_ALIAS_FLAG)
        footer.typeface = typeface
        footer.textSize = 28f
        footer.color = SOFT_INK
        footer.textAlign = Paint.Align.CENTER
        canvas.drawText(number, PAGE_WIDTH / 2f, height - MARGIN, footer)
    }
}
