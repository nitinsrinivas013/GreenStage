package com.greenstage.qr

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.security.MessageDigest

data class ParsedTicketPayload(
    val eventId: String,
    val ticketToken: String
)

object QrTicketGenerator {

    private val EVENT_ID_REGEX = Regex("\"eventId\"\\s*:\\s*\"([^\"]+)\"")
    private val TOKEN_REGEX = Regex("\"token\"\\s*:\\s*\"([^\"]+)\"")

    fun buildPayload(eventId: String, ticketToken: String, studentUid: String): String {
        val uidDigest = sha256Short(studentUid)
        val safeEventId = escapeJson(eventId)
        val safeToken = escapeJson(ticketToken)
        return "{\"v\":1,\"eventId\":\"$safeEventId\",\"token\":\"$safeToken\",\"ref\":\"$uidDigest\"}"
    }

    fun parsePayload(rawInput: String): ParsedTicketPayload? {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) return null

        if (trimmed.startsWith("{")) {
            val eventId = EVENT_ID_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            val token = TOKEN_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            return if (eventId.isNotBlank() && token.isNotBlank()) {
                ParsedTicketPayload(eventId = eventId, ticketToken = token)
            } else {
                null
            }
        }

        // Support compact manual token entry: "EVENT_ID|TOKEN"
        val parts = trimmed.split("|")
        return if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
            ParsedTicketPayload(eventId = parts[0].trim(), ticketToken = parts[1].trim())
        } else {
            null
        }
    }

    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? {
        if (content.isBlank()) return null
        return runCatching {
            val hints = mapOf(EncodeHintType.MARGIN to 1)
            val bitMatrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val width = bitMatrix.width
            val height = bitMatrix.height
            val pixels = IntArray(width * height)
            for (y in 0 until height) {
                val offset = y * width
                for (x in 0 until width) {
                    pixels[offset + x] = if (bitMatrix[x, y]) Color.BLACK else Color.WHITE
                }
            }
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, width, 0, 0, width, height)
            }
        }.getOrNull()
    }

    private fun escapeJson(value: String): String =
        value.replace("\\", "\\\\").replace("\"", "\\\"")

    private fun sha256Short(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.take(6).joinToString("") { "%02x".format(it) }
    }
}
