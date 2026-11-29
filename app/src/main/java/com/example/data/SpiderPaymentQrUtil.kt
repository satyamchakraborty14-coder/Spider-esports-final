package com.example.data

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.net.URLEncoder
import java.security.SecureRandom
import java.util.Locale

object SpiderPaymentQrUtil {

    private val ORDER_SUFFIX_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toCharArray()
    private val secureRandom = SecureRandom()

    fun generateOrderRef(nowMillis: Long = System.currentTimeMillis()): String {
        val suffix = buildString(5) {
            repeat(5) {
                append(ORDER_SUFFIX_CHARS[secureRandom.nextInt(ORDER_SUFFIX_CHARS.size)])
            }
        }
        return "SPDR_${nowMillis}_$suffix"
    }

    fun formatInrAmount(amount: Double): String {
        val rounded = SpiderWalletUtil.roundCoins(amount.coerceAtLeast(0.0))
        return String.format(Locale.US, "%.2f", rounded)
    }

    fun formatCountdown(secondsRemaining: Int): String {
        val clamped = secondsRemaining.coerceAtLeast(0)
        val mins = clamped / 60
        val secs = clamped % 60
        return String.format(Locale.US, "%02d:%02d", mins, secs)
    }

    fun buildUpiPaymentUri(
        upiId: String,
        amount: Double,
        orderRef: String,
        merchantName: String = "Spider Esports"
    ): String? {
        val cleanUpi = upiId.trim()
        val cleanRef = orderRef.trim().replace(Regex("[^A-Za-z0-9_\\-]"), "").take(48)
        if (cleanUpi.isBlank() || !cleanUpi.contains("@") || cleanRef.isBlank()) return null
        val roundedAmount = SpiderWalletUtil.roundCoins(amount)
        if (roundedAmount < 1.0 || roundedAmount > 100000.0) return null

        val cleanMerchant = merchantName.trim().ifBlank { "Spider Esports" }.take(60)
        val formattedAmount = formatInrAmount(roundedAmount)
        val note = "Order $cleanRef"

        return buildString {
            append("upi://pay?")
            append("pa=").append(encodeQueryValue(cleanUpi))
            append("&pn=").append(encodeQueryValue(cleanMerchant))
            append("&tr=").append(encodeQueryValue(cleanRef))
            append("&tn=").append(encodeQueryValue(note))
            append("&am=").append(encodeQueryValue(formattedAmount))
            append("&cu=INR")
        }
    }

    fun formatCombinedReference(utrInput: String, orderRef: String): String {
        val cleanUtr = utrInput.trim().replace(Regex("\\s+"), " ").take(36)
        val cleanOrder = orderRef.trim().take(38)
        return if (cleanUtr.isBlank()) {
            cleanOrder.take(80)
        } else {
            "UTR:$cleanUtr | $cleanOrder".take(80)
        }
    }

    fun encodeQrPixels(content: String, sizePx: Int = 512): IntArray? {
        if (content.isBlank() || sizePx <= 0) return null
        return runCatching {
            val hints = mapOf(
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
                EncodeHintType.MARGIN to 1,
                EncodeHintType.CHARACTER_SET to "UTF-8"
            )
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val pixels = IntArray(sizePx * sizePx)
            for (y in 0 until sizePx) {
                val offset = y * sizePx
                for (x in 0 until sizePx) {
                    pixels[offset + x] = if (matrix[x, y]) 0xFF0B0F17.toInt() else 0xFFFFFFFF.toInt()
                }
            }
            pixels
        }.getOrNull()
    }

    fun generateQrImageBitmap(content: String, sizePx: Int = 512): ImageBitmap? {
        val pixels = encodeQrPixels(content, sizePx) ?: return null
        return runCatching {
            Bitmap.createBitmap(pixels, sizePx, sizePx, Bitmap.Config.ARGB_8888).asImageBitmap()
        }.getOrNull()
    }

    private fun encodeQueryValue(raw: String): String =
        URLEncoder.encode(raw, "UTF-8").replace("+", "%20")

    data class UpiIntentResult(
        val status: String,
        val txnId: String = "",
        val approvalRefNo: String = "",
        val txnRef: String = ""
    ) {
        val bestReference: String
            get() = approvalRefNo.ifBlank { txnId }.ifBlank { txnRef }
    }

    fun parseUpiActivityResponse(rawResponse: String?): UpiIntentResult {
        if (rawResponse.isNullOrBlank()) {
            return UpiIntentResult(status = "CANCELLED")
        }
        val params = mutableMapOf<String, String>()
        rawResponse.split("&").forEach { pair ->
            val idx = pair.indexOf('=')
            if (idx > 0) {
                val key = pair.substring(0, idx).trim().lowercase(Locale.US)
                val value = pair.substring(idx + 1).trim()
                params[key] = value
            }
        }
        val rawStatus = params["status"].orEmpty().uppercase(Locale.US)
        val normalizedStatus = when {
            rawStatus == "SUCCESS" -> "SUCCESS"
            rawStatus == "SUBMITTED" || rawStatus == "PENDING" -> "SUBMITTED"
            rawStatus == "FAILURE" || rawStatus == "FAILED" -> "FAILURE"
            else -> "CANCELLED"
        }
        return UpiIntentResult(
            status = normalizedStatus,
            txnId = params["txnid"].orEmpty(),
            approvalRefNo = params["approvalrefno"].orEmpty(),
            txnRef = params["txnref"].orEmpty()
        )
    }
}
