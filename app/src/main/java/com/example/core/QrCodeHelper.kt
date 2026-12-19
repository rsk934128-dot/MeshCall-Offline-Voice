package com.example.core

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.camera.core.ImageProxy
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter

data class BridgeQrPayload(
    val hostIp: String,
    val port: Int = 49153,
    val hostName: String = ""
)

object QrCodeHelper {

    fun encodeBridgePayload(hostIp: String, port: Int = 49153, hostName: String = ""): String {
        val encodedName = Uri.encode(hostName.trim().take(24))
        return "tarongo://bridge?ip=${hostIp.trim()}&port=$port&name=$encodedName"
    }

    fun parseBridgePayload(raw: String): BridgeQrPayload? {
        val text = raw.trim()
        if (text.startsWith("tarongo://bridge")) {
            val uri = runCatching { Uri.parse(text) }.getOrNull() ?: return null
            val ip = uri.getQueryParameter("ip")?.trim().orEmpty()
            if (!isValidIpv4(ip)) return null
            val port = uri.getQueryParameter("port")?.toIntOrNull() ?: 49153
            val name = uri.getQueryParameter("name").orEmpty()
            return BridgeQrPayload(hostIp = ip, port = port, hostName = name)
        }
        if (isValidIpv4(text)) {
            return BridgeQrPayload(hostIp = text)
        }
        return null
    }

    fun isValidIpv4(ip: String): Boolean {
        val parts = ip.split(".")
        if (parts.size != 4) return false
        return parts.all { part ->
            val n = part.toIntOrNull()
            n != null && n in 0..255
        }
    }

    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? {
        if (content.isBlank()) return null
        return runCatching {
            val hints = mapOf(
                EncodeHintType.MARGIN to 1,
                EncodeHintType.CHARACTER_SET to "UTF-8"
            )
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val pixels = IntArray(sizePx * sizePx)
            for (y in 0 until sizePx) {
                val offset = y * sizePx
                for (x in 0 until sizePx) {
                    pixels[offset + x] = if (matrix.get(x, y)) Color.BLACK else Color.WHITE
                }
            }
            Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
            }
        }.getOrNull()
    }

    fun decodeImageProxy(reader: MultiFormatReader, image: ImageProxy): String? {
        val plane = image.planes.firstOrNull() ?: return null
        val buffer = plane.buffer
        val data = ByteArray(buffer.remaining())
        buffer.get(data)
        val width = image.width
        val height = image.height
        return runCatching {
            val source = PlanarYUVLuminanceSource(
                data,
                plane.rowStride,
                height,
                0,
                0,
                width.coerceAtMost(plane.rowStride),
                height,
                false
            )
            val bitmap = BinaryBitmap(HybridBinarizer(source))
            reader.decodeWithState(bitmap)?.text
        }.getOrNull().also {
            reader.reset()
        }
    }
}
