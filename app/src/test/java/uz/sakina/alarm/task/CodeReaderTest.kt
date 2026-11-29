package uz.sakina.alarm.task

import com.google.common.truth.Truth.assertThat
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import kotlin.random.Random
import org.junit.Test

class CodeReaderTest {
    private val w = 640
    private val h = 480

    /** A grey picture of the code on a light wall, as the camera's brightness plane gives it. */
    private fun picture(text: String, format: BarcodeFormat, stride: Int = w, turned: Boolean = false, inverted: Boolean = false): ByteArray {
        val (cw, ch) = if (format == BarcodeFormat.QR_CODE) 260 to 260 else 360 to 160
        val m = MultiFormatWriter().encode(text, format, cw, ch)
        val data = ByteArray(stride * h) { 200.toByte() }
        for (y in 0 until m.height) for (x in 0 until m.width) {
            val dark = m.get(x, y) != inverted
            val (px, py) = if (turned) (w / 2 - m.height / 2 + y) to (h / 2 - m.width / 2 + x) else (w / 2 - m.width / 2 + x) to (h / 2 - m.height / 2 + y)
            data[py * stride + px] = (if (dark) 30 else 220).toByte()
        }
        return data
    }

    private fun read(data: ByteArray, stride: Int = w) = CodeReader().read(data, stride, w, h)

    @Test fun readsTheUsualCodes() {
        assertThat(read(picture("4780000000014", BarcodeFormat.EAN_13))).isEqualTo("4780000000014")
        assertThat(read(picture("SAKINA-42", BarcodeFormat.CODE_128))).isEqualTo("SAKINA-42")
        assertThat(read(picture("https://example.com/soap", BarcodeFormat.QR_CODE))).isEqualTo("https://example.com/soap")
    }

    @Test fun readsThemTurnedOnTheirSide() {
        assertThat(read(picture("4780000000014", BarcodeFormat.EAN_13, turned = true))).isEqualTo("4780000000014")
        assertThat(read(picture("SAKINA-42", BarcodeFormat.CODE_128, turned = true))).isEqualTo("SAKINA-42")
    }

    @Test fun readsLightOnDark() {
        assertThat(read(picture("fridge", BarcodeFormat.QR_CODE, inverted = true))).isEqualTo("fridge")
    }

    /** Some cameras pad each row. */
    @Test fun readsAPaddedPicture() {
        assertThat(read(picture("fridge", BarcodeFormat.QR_CODE, stride = 768), 768)).isEqualTo("fridge")
    }

    @Test fun aBlankOrNoisyPictureHasNoCode() {
        assertThat(read(ByteArray(w * h) { 128.toByte() })).isNull()
        val r = Random(4)
        assertThat(read(ByteArray(w * h) { r.nextInt(256).toByte() })).isNull()
    }

    /** The last row of a padded plane can be shorter than the stride. */
    @Test fun aShortLastRowIsFine() {
        val full = picture("fridge", BarcodeFormat.QR_CODE, stride = 768)
        assertThat(read(full.copyOf(768 * (h - 1) + w), 768)).isEqualTo("fridge")
    }

    @Test fun theReaderCanBeUsedAgain() {
        val reader = CodeReader()
        assertThat(reader.read(ByteArray(w * h), w, w, h)).isNull()
        assertThat(reader.read(picture("fridge", BarcodeFormat.QR_CODE), w, w, h)).isEqualTo("fridge")
    }
}
