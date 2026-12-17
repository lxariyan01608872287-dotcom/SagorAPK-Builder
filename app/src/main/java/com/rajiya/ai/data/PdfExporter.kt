package com.rajiya.ai.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

object PdfExporter {

    private fun renderTextToPdf(text: String): PdfDocument {
        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 44f
        val contentWidth = (pageWidth - margin * 2).toInt()

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0A2540")
            textSize = 15f
            isFakeBoldText = true
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1A1A1A")
            textSize = 11.5f
        }

        val cleanText = text.trim().ifBlank { "SAGOR AI Response" }
        val layout = StaticLayout.Builder.obtain(cleanText, 0, cleanText.length, bodyPaint, contentWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(4f, 1.15f)
            .build()

        val totalLines = layout.lineCount
        var lineIdx = 0
        var pageNum = 1

        while (lineIdx < totalLines || pageNum == 1) {
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas

            var y = margin
            if (pageNum == 1) {
                canvas.drawText("SAGOR AI", margin, y + 12f, titlePaint)
                y += 30f
            }

            while (lineIdx < totalLines) {
                val lineTop = layout.getLineTop(lineIdx)
                val lineBottom = layout.getLineBottom(lineIdx)
                val lineHeight = lineBottom - lineTop
                if (y + lineHeight > pageHeight - margin) {
                    break
                }
                val start = layout.getLineStart(lineIdx)
                val end = layout.getLineEnd(lineIdx)
                val lineStr = cleanText.substring(start, end).trimEnd('\n')
                canvas.drawText(lineStr, margin, y - layout.getLineAscent(lineIdx), bodyPaint)
                y += lineHeight
                lineIdx++
            }

            doc.finishPage(page)
            pageNum++
            if (lineIdx >= totalLines) break
        }
        return doc
    }

    fun saveToDownloads(context: Context, text: String): Pair<Boolean, String> {
        val fileName = "SagorAI_${System.currentTimeMillis() / 1000}.pdf"
        val doc = renderTextToPdf(text)
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return false to "Could not create PDF in Downloads."
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    doc.writeTo(out)
                }
                true to "Saved to Downloads/$fileName"
            } else {
                val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                dir.mkdirs()
                val file = File(dir, fileName)
                FileOutputStream(file).use { out -> doc.writeTo(out) }
                true to "Saved to Downloads/$fileName"
            }
        } catch (e: Exception) {
            false to (e.localizedMessage ?: "Failed to save PDF.")
        } finally {
            doc.close()
        }
    }

    fun shareAsPdf(context: Context, text: String) {
        val doc = renderTextToPdf(text)
        try {
            val file = File(context.cacheDir, "SagorAI_Share.pdf")
            FileOutputStream(file).use { out -> doc.writeTo(out) }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, "Shared from SAGOR AI")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share PDF via").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
            shareAsText(context, text)
        } finally {
            doc.close()
        }
    }

    fun shareAsText(context: Context, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "Share via").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
