package com.ariaboost.app.component.browser

import android.graphics.Bitmap
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer

/**
 * Lightweight ZXing-core barcode/QR decoder (no Google Play Services dependency).
 */
object QrCodeHelper {
    private val reader by lazy {
        MultiFormatReader().apply {
            setHints(
                mapOf(
                    DecodeHintType.TRY_HARDER to true,
                ),
            )
        }
    }

    fun decodeBitmap(bitmap: Bitmap): String? = runCatching {
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        val source = RGBLuminanceSource(width, height, pixels)
        val binaryBitmap = BinaryBitmap(HybridBinarizer(source))
        reader.decodeWithState(binaryBitmap).text
    }.also {
        reader.reset()
    }.getOrNull()

    fun decodeYuv(
        data: ByteArray,
        width: Int,
        height: Int,
    ): String? = runCatching {
        val source = PlanarYUVLuminanceSource(data, width, height, 0, 0, width, height, false)
        val binaryBitmap = BinaryBitmap(HybridBinarizer(source))
        reader.decodeWithState(binaryBitmap).text
    }.also {
        reader.reset()
    }.getOrNull()
}
