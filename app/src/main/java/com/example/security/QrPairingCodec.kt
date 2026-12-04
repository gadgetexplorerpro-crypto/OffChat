package com.example.security

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import com.example.domain.model.PairingQrPayload
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.nio.charset.StandardCharsets

object QrPairingCodec {

    private const val SCHEME = "offchat"
    private const val HOST = "pair"

    fun buildSignedPairingUri(
        cryptoManager: CryptoManager,
        displayName: String
    ): String {
        val offChatId = cryptoManager.getOffChatId()
        val pk = cryptoManager.getPublicKeyBase64()
        val ts = System.currentTimeMillis()
        val canonical = canonicalString(offChatId, displayName, pk, ts)
        val sig = cryptoManager.signData(canonical.toByteArray(StandardCharsets.UTF_8))

        return Uri.Builder()
            .scheme(SCHEME)
            .authority(HOST)
            .appendQueryParameter("v", "1")
            .appendQueryParameter("id", offChatId)
            .appendQueryParameter("name", displayName.take(40))
            .appendQueryParameter("pk", pk)
            .appendQueryParameter("ts", ts.toString())
            .appendQueryParameter("sig", sig)
            .build()
            .toString()
    }

    fun parseAndVerifyPairingUri(
        rawUri: String,
        cryptoManager: CryptoManager
    ): Result<PairingQrPayload> {
        return runCatching {
            val uri = Uri.parse(rawUri.trim())
            require(uri.scheme == SCHEME && uri.host == HOST) {
                "Invalid OffChat pairing code format."
            }
            val id = uri.getQueryParameter("id").orEmpty()
            val name = uri.getQueryParameter("name").orEmpty().ifBlank { "OffChat Peer" }
            val pk = uri.getQueryParameter("pk").orEmpty()
            val ts = uri.getQueryParameter("ts")?.toLongOrNull() ?: 0L
            val sig = uri.getQueryParameter("sig").orEmpty()

            require(id.isNotBlank() && pk.isNotBlank() && sig.isNotBlank()) {
                "Incomplete OffChat contact card."
            }
            val expectedId = cryptoManager.deriveOffChatId(pk)
            require(expectedId == id) {
                "Contact ID does not match public key."
            }
            val canonical = canonicalString(id, name, pk, ts)
            val verified = cryptoManager.verifySignature(
                pk,
                canonical.toByteArray(StandardCharsets.UTF_8),
                sig
            )
            require(verified) {
                "Cryptographic signature verification failed."
            }
            PairingQrPayload(
                version = 1,
                offChatId = id,
                displayName = name,
                publicKeyBase64 = pk,
                timestamp = ts,
                signatureBase64 = sig
            )
        }
    }

    fun generateQrBitmap(content: String, sizePx: Int = 640): Bitmap {
        val hints = mapOf(
            EncodeHintType.MARGIN to 2,
            EncodeHintType.CHARACTER_SET to "UTF-8"
        )
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        for (x in 0 until sizePx) {
            for (y in 0 until sizePx) {
                bmp.setPixel(x, y, if (matrix.get(x, y)) Color.BLACK else Color.WHITE)
            }
        }
        return bmp
    }

    private fun canonicalString(
        offChatId: String,
        displayName: String,
        publicKeyBase64: String,
        timestamp: Long
    ): String = "offchat:pair:v1|$offChatId|${displayName.take(40)}|$publicKeyBase64|$timestamp"
}
