package com.greenstage.certificates

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.greenstage.data.model.EventCertificate
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CertificatePdfExporter {

    fun createAndShareCertificate(context: Context, certificate: EventCertificate): Result<Intent> = runCatching {
        val pdfDocument = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(842, 595, 1).create() // A4 Landscape
        val page = pdfDocument.startPage(pageInfo)
        val canvas = page.canvas

        // Cream background matching GreenStage theme
        canvas.drawColor(Color.parseColor("#FFFFFDF5"))

        val borderPaint = Paint().apply {
            color = Color.parseColor("#171717")
            style = Paint.Style.STROKE
            strokeWidth = 6f
        }
        canvas.drawRect(28f, 28f, 814f, 567f, borderPaint)

        val accentPaint = Paint().apply {
            color = Color.parseColor("#166534")
            style = Paint.Style.FILL
        }
        canvas.drawRect(28f, 28f, 814f, 112f, accentPaint)

        val headerTextPaint = Paint().apply {
            color = Color.WHITE
            textSize = 26f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            isAntiAlias = true
        }
        canvas.drawText("GREEN STAGE • CERTIFICATE OF PARTICIPATION", 60f, 80f, headerTextPaint)

        val labelPaint = Paint().apply {
            color = Color.parseColor("#555555")
            textSize = 16f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            isAntiAlias = true
        }
        canvas.drawText("THIS CERTIFIES THAT", 60f, 185f, labelPaint)

        val namePaint = Paint().apply {
            color = Color.parseColor("#171717")
            textSize = 38f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            isAntiAlias = true
        }
        canvas.drawText(certificate.studentName, 60f, 240f, namePaint)

        val bodyPaint = Paint().apply {
            color = Color.parseColor("#171717")
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            isAntiAlias = true
        }
        canvas.drawText("attended and successfully participated in", 60f, 290f, bodyPaint)

        val eventPaint = Paint().apply {
            color = Color.parseColor("#166534")
            textSize = 26f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            isAntiAlias = true
        }
        canvas.drawText(certificate.eventTitle, 60f, 336f, eventPaint)

        canvas.drawText("Organised by ${certificate.organisationName}", 60f, 382f, bodyPaint)

        val dateFormat = SimpleDateFormat("MMMM d, yyyy", Locale.getDefault())
        canvas.drawText(
            "Event Date: ${dateFormat.format(Date(certificate.eventDate))}",
            60f,
            450f,
            labelPaint
        )
        canvas.drawText(
            "Verification Code: ${certificate.certificateCode}",
            60f,
            482f,
            labelPaint
        )
        canvas.drawText(
            "Issued: ${dateFormat.format(Date(certificate.issuedAt))}",
            60f,
            514f,
            labelPaint
        )

        pdfDocument.finishPage(page)

        val dir = File(context.cacheDir, "certificates").apply { mkdirs() }
        val file = File(dir, "certificate_${certificate.certificateCode}.pdf")
        FileOutputStream(file).use { out ->
            pdfDocument.writeTo(out)
        }
        pdfDocument.close()

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Certificate: ${certificate.eventTitle}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
