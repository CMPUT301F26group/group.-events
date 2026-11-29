package com.example.lottcamp.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.provider.MediaStore
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter

/** Creates and saves the promotional QR code of a campsite. */
object QrCode {

    /** The text the entrant scanner expects. Must stay in this exact form. */
    fun campsiteContent(campsiteId: String) = "lottcamp://campsite/$campsiteId"

    /** Black on white square bitmap of [content], with a quiet zone so it scans in dark mode. */
    fun generate(content: String, size: Int = 512): Bitmap {
        val hints = mapOf<EncodeHintType, Any>(
            EncodeHintType.MARGIN to 2,
            EncodeHintType.CHARACTER_SET to "UTF-8",
        )
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size, hints)
        val pixels = IntArray(size * size) { i ->
            if (matrix.get(i % size, i / size)) Color.BLACK else Color.WHITE
        }
        return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    }

    /** Saves [bitmap] to Pictures/LottCamp. Needs Android 10+. Returns true on success. */
    suspend fun saveToGallery(context: Context, bitmap: Bitmap, fileName: String): Boolean =
        FileSaver.save(
            context,
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            "$fileName.png",
            "image/png",
            "Pictures/LottCamp",
        ) { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
}