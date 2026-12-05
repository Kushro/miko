// MIKO --> Link: the QR of the Link address, drawn with zxing (already a dependency for backups).
package eu.kanade.presentation.more.link

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.WriterException
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/**
 * A QR code of [content]. Always black on white with a quiet zone, whatever the theme, so every
 * camera reads it.
 */
@Composable
fun LinkQrCode(
    content: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    size: Dp = 184.dp,
) {
    val matrix = remember(content) { encodeQr(content) } ?: return
    Box(
        modifier = modifier
            .semantics { this.contentDescription = contentDescription }
            .background(Color.White, RoundedCornerShape(8.dp))
            .padding(12.dp),
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val cell = this.size.width / matrix.width
            for (y in 0 until matrix.height) {
                for (x in 0 until matrix.width) {
                    if (matrix[x, y]) {
                        drawRect(
                            color = Color.Black,
                            topLeft = Offset(x * cell, y * cell),
                            // A hair wider than the cell so no seams show between modules.
                            size = Size(cell + 0.5f, cell + 0.5f),
                        )
                    }
                }
            }
        }
    }
}

private fun encodeQr(content: String): BitMatrix? = try {
    QRCodeWriter().encode(
        content,
        BarcodeFormat.QR_CODE,
        0,
        0,
        mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            // The white box around the Canvas is the quiet zone.
            EncodeHintType.MARGIN to 0,
        ),
    )
} catch (_: WriterException) {
    null
} catch (_: IllegalArgumentException) {
    null
}
// MIKO <--
