package com.example.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.ExamType
import com.example.data.RepeatLevel
import com.example.data.SubjectKey
import com.example.data.WrongQuestionEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

data class PdfGenerationResult(
    val pdfFile: File,
    val shareUri: Uri,
    val totalRequested: Int,
    val totalIncluded: Int,
    val skippedCount: Int,
    val orderedQuestionIds: List<Long>
)

object PdfTestGenerator {

    private const val PAGE_WIDTH = 595 // A4 width in pt
    private const val PAGE_HEIGHT = 842 // A4 height in pt
    private const val MARGIN_X = 28f
    private const val MARGIN_TOP = 24f
    private const val MARGIN_BOTTOM = 24f
    private const val MAX_DECODE_DIMENSION = 1400
    private const val MAX_CACHE_FILES = 12

    suspend fun generateNumberedPdf(
        context: Context,
        title: String,
        questions: List<WrongQuestionEntity>,
        onProgress: (current: Int, total: Int) -> Unit = { _, _ -> }
    ): PdfGenerationResult = withContext(Dispatchers.IO) {
        val pdfDir = File(context.cacheDir, "pdf")
        if (!pdfDir.exists() && !pdfDir.mkdirs()) {
            throw IllegalStateException("PDF klasörü oluşturulamadı: ${pdfDir.absolutePath}")
        }
        cleanupOldPdfs(pdfDir)

        val dateFormat = SimpleDateFormat("dd MMMM yyyy, HH:mm", Locale("tr", "TR"))
        val now = Date()
        val formattedDate = dateFormat.format(now)
        val total = questions.size

        val subjectSummary = questions
            .groupBy { "${ExamType.fromId(it.examType).shortLabel} ${SubjectKey.fromId(it.subjectId).displayName}" }
            .entries
            .sortedByDescending { it.value.size }
            .take(4)
            .joinToString(" • ") { "${it.key} (${it.value.size})" }

        val document = PdfDocument()
        var skippedCount = 0
        var pageNumber = 1
        var currentPage: PdfDocument.Page? = null
        var canvas: Canvas? = null

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val headerBarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(26, 43, 76) }
        val stripPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(240, 243, 248) }
        val stripBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(212, 220, 232)
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(195, 202, 214)
            style = Paint.Style.STROKE
            strokeWidth = 0.9f
            pathEffect = DashPathEffect(floatArrayOf(5f, 4f), 0f)
        }
        val workLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(224, 228, 235)
            style = Paint.Style.STROKE
            strokeWidth = 0.6f
            pathEffect = DashPathEffect(floatArrayOf(2f, 4f), 0f)
        }
        val checkboxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(55, 65, 81)
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val titleTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 14f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subtitleTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(220, 229, 245)
            textSize = 8.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val stripTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(24, 28, 36)
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(75, 85, 99)
            textSize = 8.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val footerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(120, 128, 142)
            textSize = 8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val placeholderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(252, 242, 240)
            style = Paint.Style.FILL
        }
        val placeholderTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(180, 65, 45)
            textSize = 9.5f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        try {
            val totalPages = ((total + 1) / 2).coerceAtLeast(1)

            questions.forEachIndexed { index, question ->
                val slotOnPage = index % 2
                if (slotOnPage == 0) {
                    if (currentPage != null) {
                        document.finishPage(currentPage)
                    }
                    val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                    val page = document.startPage(pageInfo)
                    currentPage = page
                    canvas = page.canvas
                    canvas?.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), bgPaint)

                    // Draw compact footer with page number
                    canvas?.drawText(
                        "Soru Defteri • Sayfa $pageNumber / $totalPages",
                        PAGE_WIDTH - MARGIN_X - footerTextPaint.measureText("Soru Defteri • Sayfa $pageNumber / $totalPages"),
                        PAGE_HEIGHT - 10f,
                        footerTextPaint
                    )
                    pageNumber++
                }

                val c = canvas ?: return@forEachIndexed
                val isFirstPage = index < 2
                val firstPageHeaderHeight = if (isFirstPage) 64f else 0f

                if (isFirstPage && slotOnPage == 0) {
                    val headerRect = RectF(MARGIN_X, MARGIN_TOP, PAGE_WIDTH - MARGIN_X, MARGIN_TOP + 54f)
                    c.drawRoundRect(headerRect, 8f, 8f, headerBarPaint)
                    c.drawText(
                        truncateText(title.ifBlank { "Takviye Testi" }, titleTextPaint, headerRect.width() - 28f),
                        headerRect.left + 14f,
                        headerRect.top + 22f,
                        titleTextPaint
                    )
                    c.drawText(
                        "$formattedDate  •  $total Soru",
                        headerRect.left + 14f,
                        headerRect.top + 36f,
                        subtitleTextPaint
                    )
                    if (subjectSummary.isNotBlank()) {
                        c.drawText(
                            truncateText(subjectSummary, subtitleTextPaint, headerRect.width() - 28f),
                            headerRect.left + 14f,
                            headerRect.top + 48f,
                            subtitleTextPaint
                        )
                    }
                }

                val availableTop = MARGIN_TOP + firstPageHeaderHeight
                val availableBottom = PAGE_HEIGHT - MARGIN_BOTTOM - 8f
                val slotHeight = (availableBottom - availableTop) / 2f
                val slotTop = availableTop + slotOnPage * slotHeight
                val slotBottom = slotTop + slotHeight - (if (slotOnPage == 0) 8f else 0f)

                if (slotOnPage == 1) {
                    c.drawLine(MARGIN_X, slotTop - 4f, PAGE_WIDTH - MARGIN_X, slotTop - 4f, dividerPaint)
                }

                // Header strip for question
                val stripRect = RectF(MARGIN_X, slotTop + 2f, PAGE_WIDTH - MARGIN_X, slotTop + 24f)
                c.drawRoundRect(stripRect, 4f, 4f, stripPaint)
                c.drawRoundRect(stripRect, 4f, 4f, stripBorderPaint)

                val examLabel = ExamType.fromId(question.examType).shortLabel
                val subjectLabel = SubjectKey.fromId(question.subjectId).displayName
                val levelLabel = RepeatLevel.fromId(question.repeatLevel).label
                val topicPart = if (question.topic.isNotBlank()) "  |  Konu: ${question.topic.trim()}" else ""
                val headerText = "#${index + 1}  |  $examLabel $subjectLabel$topicPart  |  Seviye: $levelLabel"
                c.drawText(
                    truncateText(headerText, stripTextPaint, stripRect.width() - 16f),
                    stripRect.left + 8f,
                    stripRect.top + 15f,
                    stripTextPaint
                )

                // Image area & solution workspace split
                val footerCheckboxHeight = 20f
                val contentTop = stripRect.bottom + 8f
                val contentBottom = slotBottom - footerCheckboxHeight - 6f
                val totalContentHeight = (contentBottom - contentTop).coerceAtLeast(100f)
                val imageMaxHeight = totalContentHeight * 0.68f
                val imageRect = RectF(MARGIN_X, contentTop, PAGE_WIDTH - MARGIN_X, contentTop + imageMaxHeight)

                val decoded = decodeSafeBitmapWithExif(question.photoPath)
                if (decoded != null) {
                    try {
                        val destRect = fitInsideRect(decoded.width, decoded.height, imageRect)
                        c.drawBitmap(decoded, null, destRect, bitmapPaint)
                    } finally {
                        decoded.recycle()
                    }
                } else {
                    skippedCount++
                    c.drawRoundRect(imageRect, 6f, 6f, placeholderPaint)
                    c.drawRoundRect(imageRect, 6f, 6f, stripBorderPaint)
                    c.drawText(
                        "Bu sorunun fotoğraf dosyası cihazda bulunamadı veya okunamadı (#${index + 1}).",
                        imageRect.centerX(),
                        imageRect.centerY() + 3f,
                        placeholderTextPaint
                    )
                }

                // Subtle solution workspace lines below image
                val workTop = imageRect.bottom + 10f
                if (contentBottom - workTop > 24f) {
                    c.drawText("Çözüm Alanı:", MARGIN_X, workTop + 6f, footerTextPaint)
                    var y = workTop + 20f
                    while (y <= contentBottom - 2f) {
                        c.drawLine(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y, workLinePaint)
                        y += 18f
                    }
                }

                // Checkboxes at bottom-right of each slot
                val cbY = slotBottom - 14f
                val wrongLabel = "Yanlış"
                val rightLabel = "Doğru"
                val wrongTextWidth = bodyTextPaint.measureText(wrongLabel)
                val rightTextWidth = bodyTextPaint.measureText(rightLabel)

                val wrongLabelX = PAGE_WIDTH - MARGIN_X - wrongTextWidth
                val wrongBoxLeft = wrongLabelX - 14f
                c.drawRect(wrongBoxLeft, cbY, wrongBoxLeft + 10f, cbY + 10f, checkboxPaint)
                c.drawText(wrongLabel, wrongLabelX, cbY + 8.5f, bodyTextPaint)

                val rightLabelX = wrongBoxLeft - 18f - rightTextWidth
                val rightBoxLeft = rightLabelX - 14f
                c.drawRect(rightBoxLeft, cbY, rightBoxLeft + 10f, cbY + 10f, checkboxPaint)
                c.drawText(rightLabel, rightLabelX, cbY + 8.5f, bodyTextPaint)

                onProgress(index + 1, total)
            }

            if (currentPage != null) {
                document.finishPage(currentPage)
                currentPage = null
            }

            val outputFile = File(pdfDir, "soru_defteri_test_${System.currentTimeMillis()}.pdf")
            FileOutputStream(outputFile).use { out ->
                document.writeTo(out)
            }

            val shareUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outputFile
            )

            PdfGenerationResult(
                pdfFile = outputFile,
                shareUri = shareUri,
                totalRequested = total,
                totalIncluded = (total - skippedCount).coerceAtLeast(0),
                skippedCount = skippedCount,
                orderedQuestionIds = questions.map { it.id }
            )
        } finally {
            document.close()
        }
    }

    private fun decodeSafeBitmapWithExif(filePath: String): Bitmap? {
        if (filePath.isBlank()) return null
        val file = File(filePath)
        if (!file.exists() || !file.canRead() || file.length() == 0L) return null

        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            val srcW = bounds.outWidth
            val srcH = bounds.outHeight
            if (srcW <= 0 || srcH <= 0) return@runCatching null

            var sampleSize = 1
            while (max(srcW / sampleSize, srcH / sampleSize) > MAX_DECODE_DIMENSION) {
                sampleSize *= 2
            }

            val options = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            val rawBitmap = BitmapFactory.decodeFile(file.absolutePath, options) ?: return@runCatching null

            val rotationDegrees = runCatching {
                val exif = ExifInterface(file.absolutePath)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            }.getOrDefault(0f)

            if (rotationDegrees != 0f) {
                val matrix = Matrix().apply { postRotate(rotationDegrees) }
                val rotated = Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true)
                if (rotated !== rawBitmap) rawBitmap.recycle()
                rotated
            } else {
                rawBitmap
            }
        }.getOrNull()
    }

    private fun fitInsideRect(srcW: Int, srcH: Int, bounds: RectF): RectF {
        if (srcW <= 0 || srcH <= 0) return bounds
        val scale = min(bounds.width() / srcW.toFloat(), bounds.height() / srcH.toFloat())
        val drawW = srcW * scale
        val drawH = srcH * scale
        val left = bounds.left + (bounds.width() - drawW) / 2f
        val top = bounds.top + (bounds.height() - drawH) / 2f
        return RectF(left, top, left + drawW, top + drawH)
    }

    private fun truncateText(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var trimmed = text
        while (trimmed.length > 3 && paint.measureText("$trimmed…") > maxWidth) {
            trimmed = trimmed.dropLast(1)
        }
        return "$trimmed…"
    }

    private fun cleanupOldPdfs(pdfDir: File) {
        val files = pdfDir.listFiles { f -> f.isFile && f.extension.equals("pdf", ignoreCase = true) }
            ?.sortedByDescending { it.lastModified() }
            ?: return
        if (files.size > MAX_CACHE_FILES) {
            files.drop(MAX_CACHE_FILES).forEach { it.delete() }
        }
    }
}
