package uz.sakina.alarm.task

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.HybridBinarizer

/**
 * Reads a barcode or QR code from the camera's brightness plane, on the phone. ITF, Codabar and RSS are left out: they
 * "read" stripes in curtains and bookshelves, and products don't carry them.
 */
class CodeReader {
    private val reader = MultiFormatReader().apply {
        setHints(
            mapOf(
                DecodeHintType.TRY_HARDER to true,
                DecodeHintType.ALSO_INVERTED to true,
                DecodeHintType.POSSIBLE_FORMATS to listOf(
                    BarcodeFormat.QR_CODE, BarcodeFormat.DATA_MATRIX, BarcodeFormat.AZTEC, BarcodeFormat.PDF_417,
                    BarcodeFormat.EAN_13, BarcodeFormat.EAN_8, BarcodeFormat.UPC_A, BarcodeFormat.UPC_E,
                    BarcodeFormat.CODE_128, BarcodeFormat.CODE_39, BarcodeFormat.CODE_93,
                ),
            ),
        )
    }

    /** The code's text, or null when there is none. Upright first, then turned on its side. */
    fun read(luma: ByteArray, rowStride: Int, width: Int, height: Int): String? =
        decode(luma, rowStride, width, height) ?: decode(turned(luma, rowStride, width, height), height, height, width)

    private fun decode(data: ByteArray, rowStride: Int, width: Int, height: Int): String? = try {
        val source = PlanarYUVLuminanceSource(data, rowStride, height, 0, 0, width, height, false)
        reader.decodeWithState(BinaryBitmap(HybridBinarizer(source))).text?.takeIf { it.isNotBlank() }
    } catch (_: ReaderException) {
        null
    } catch (_: RuntimeException) {
        null // ZXing indexes past its own arrays on some damaged codes
    } finally {
        reader.reset()
    }

    private fun turned(data: ByteArray, rowStride: Int, width: Int, height: Int): ByteArray {
        val out = ByteArray(width * height)
        for (y in 0 until height) {
            val row = y * rowStride
            for (x in 0 until width) out[x * height + (height - 1 - y)] = data[row + x]
        }
        return out
    }
}
