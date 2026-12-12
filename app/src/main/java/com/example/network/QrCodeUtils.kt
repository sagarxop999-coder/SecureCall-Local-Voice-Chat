package com.example.network

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import com.example.model.QrSessionPayload
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import java.util.EnumMap

object QrCodeUtils {

    fun encodePayload(payload: QrSessionPayload): String {
        val builder = Uri.Builder()
            .scheme("securecall")
            .authority("join")
            .appendQueryParameter("ip", payload.ip)
            .appendQueryParameter("port", payload.port.toString())
            .appendQueryParameter("k", payload.sessionKeyBase64)
            .appendQueryParameter("host", payload.hostName)
            .appendQueryParameter("sid", payload.sessionId)
        if (payload.wifiSsidHint.isNotBlank()) {
            builder.appendQueryParameter("ssid", payload.wifiSsidHint)
        }
        return builder.build().toString()
    }

    fun parsePayload(raw: String): QrSessionPayload? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.startsWith("securecall://")) {
            return try {
                val uri = Uri.parse(trimmed)
                val ip = uri.getQueryParameter("ip")?.trim().orEmpty()
                val port = uri.getQueryParameter("port")?.toIntOrNull() ?: 8989
                val key = uri.getQueryParameter("k").orEmpty()
                val host = uri.getQueryParameter("host").orEmpty().ifBlank { "SecureCall Host" }
                val sid = uri.getQueryParameter("sid").orEmpty()
                val ssid = uri.getQueryParameter("ssid").orEmpty()
                if (ip.isBlank()) null else QrSessionPayload(ip, port, key, host, sid, ssid)
            } catch (_: Exception) {
                null
            }
        }

        // Manual IP[:port] fallback
        val parts = trimmed.split(":")
        val ip = parts.firstOrNull()?.trim().orEmpty()
        val port = parts.getOrNull(1)?.toIntOrNull() ?: 8989
        val ipRegex = Regex("""^\d{1,3}(\.\d{1,3}){3}$""")
        return if (ipRegex.matches(ip)) {
            QrSessionPayload(
                ip = ip,
                port = port,
                sessionKeyBase64 = "",
                hostName = "Host ($ip)",
                sessionId = ""
            )
        } else {
            null
        }
    }

    fun generateQrBitmap(content: String, sizePx: Int = 560): Bitmap? = try {
        val hints = EnumMap<EncodeHintType, Any>(EncodeHintType::class.java).apply {
            put(EncodeHintType.MARGIN, 2)
        }
        val bitMatrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val width = bitMatrix.width
        val height = bitMatrix.height
        val pixels = IntArray(width * height)
        val darkColor = Color.parseColor("#05070D")
        val lightColor = Color.parseColor("#F8FAFC")
        for (y in 0 until height) {
            val offset = y * width
            for (x in 0 until width) {
                pixels[offset + x] = if (bitMatrix[x, y]) darkColor else lightColor
            }
        }
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, width, 0, 0, width, height)
        }
    } catch (_: Exception) {
        null
    }

    fun decodeLuminanceFrame(
        yBytes: ByteArray,
        width: Int,
        height: Int
    ): String? = try {
        // Convert grayscale Y plane directly into ZXing PlanarYUVLuminanceSource-like RGB or PlanarYUV
        val source = com.google.zxing.PlanarYUVLuminanceSource(
            yBytes,
            width,
            height,
            0,
            0,
            width,
            height,
            false
        )
        val bitmap = BinaryBitmap(HybridBinarizer(source))
        val hints = mapOf(DecodeHintType.TRY_HARDER to true)
        MultiFormatReader().decode(bitmap, hints).text
    } catch (_: Exception) {
        null
    }
}
