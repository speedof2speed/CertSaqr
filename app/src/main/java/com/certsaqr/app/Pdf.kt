package com.certsaqr.app

import android.content.Context
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import java.io.IOException
import java.time.LocalDate

/** Writes an A4 list of certificates. Returns false if the file could not be written. */
fun writeReport(context: Context, uri: Uri, company: String, certs: List<Cert>): Boolean {
    val pdf = PdfDocument()
    val paint = Paint().apply { textSize = 12f; isAntiAlias = true }
    val perPage = 30
    certs.chunked(perPage).forEachIndexed { index, rows ->
        val page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, index + 1).create())
        page.canvas.drawText("$company - certificate report, ${LocalDate.now()}", 40f, 50f, paint)
        rows.forEachIndexed { i, c ->
            val n = c.daysLeft()
            val state = if (n < 0) "EXPIRED" else if (n <= 30) "Due soon" else "Valid"
            val y = 90f + i * 24f
            page.canvas.drawText("${c.who} - ${c.type}".take(60), 40f, y, paint)
            page.canvas.drawText("${c.date}   $state", 420f, y, paint)
        }
        pdf.finishPage(page)
    }
    return try {
        context.contentResolver.openOutputStream(uri)?.use { pdf.writeTo(it); true } ?: false
    } catch (e: IOException) {
        false
    } finally {
        pdf.close()
    }
}
