package id.biz.litexly.lirih.app.feature.pairing.presentation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Pure 2D boolean QR matrix (`true` = dark module). */
data class QrMatrix(
    val size: Int,
    val modules: List<Boolean>,
) {
    fun get(
        x: Int,
        y: Int,
    ): Boolean = modules[y * size + x]
}

/** Injectable QR matrix encoder (wired to ZXing or platform encoder once approved). */
fun interface QrMatrixEncoder {
    fun encode(content: String): QrMatrix
}

/**
 * Deterministic fallback placeholder QR-like visual matrix (with valid 3 finder
 * patterns) used when no external QR encoder is injected yet (previews/tests).
 */
object FallbackQrMatrixEncoder : QrMatrixEncoder {
    override fun encode(content: String): QrMatrix {
        val n = 21
        val grid = BooleanArray(n * n)

        fun drawFinder(
            ox: Int,
            oy: Int,
        ) {
            for (y in 0..6) {
                for (x in 0..6) {
                    val border = x == 0 || x == 6 || y == 0 || y == 6
                    val center = x in 2..4 && y in 2..4
                    grid[(oy + y) * n + (ox + x)] = border || center
                }
            }
        }
        drawFinder(0, 0)
        drawFinder(n - 7, 0)
        drawFinder(0, n - 7)
        val hash = content.hashCode()
        for (i in grid.indices) {
            if (!grid[i] && ((hash xor (i * 2654435761L.toInt())) and 1) == 1) {
                val x = i % n
                val y = i / n
                val inQuiet = (x < 8 && y < 8) || (x >= n - 8 && y < 8) || (x < 8 && y >= n - 8)
                if (!inQuiet) grid[i] = true
            }
        }
        return QrMatrix(n, grid.toList())
    }
}

/** High-contrast Compose Canvas QR renderer with white quiet zone (I-12). */
@Composable
fun QrCodeCanvas(
    matrix: QrMatrix,
    modifier: Modifier = Modifier,
    sizeDp: Dp = 220.dp,
) {
    Canvas(
        modifier =
            modifier
                .size(sizeDp)
                .background(Color.White, RoundedCornerShape(16.dp))
                .padding(16.dp)
                .semantics { contentDescription = "Pairing QR code" },
    ) {
        val cell = size.minDimension / matrix.size.toFloat()
        for (y in 0 until matrix.size) {
            for (x in 0 until matrix.size) {
                if (matrix.get(x, y)) {
                    drawRect(
                        color = Color.Black,
                        topLeft = Offset(x * cell, y * cell),
                        size = Size(cell, cell),
                    )
                }
            }
        }
    }
}
