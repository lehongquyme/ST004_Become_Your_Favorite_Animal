package com.tqascend.becomeanimal.app.ui.mask

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import com.tqascend.becomeanimal.app.model.EarShape
import com.tqascend.becomeanimal.app.model.MaskStyle
import com.tqascend.becomeanimal.app.model.NoseShape
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Một lớp trên ảnh. Toạ độ tính theo PIXEL CỦA ẢNH GỐC, nên vẽ lên màn hình hay xuất ra file đều dùng chung.
 * [size] là bề rộng khuôn mặt (mặt nạ) hoặc cỡ chữ (sticker), [rotation] tính bằng độ, chiều kim đồng hồ.
 */
sealed class Layer {
    abstract val id: Long
    abstract val center: Offset
    abstract val size: Float
    abstract val rotation: Float
    abstract fun moved(center: Offset = this.center, size: Float = this.size, rotation: Float = this.rotation): Layer

    /** Bán kính vùng chạm để chọn lớp. */
    val hitRadius: Float get() = if (this is MaskLayer) size * 0.85f else size * 0.65f

    fun contains(p: Offset): Boolean = hypot(p.x - center.x, p.y - center.y) <= hitRadius

    data class MaskLayer(
        override val id: Long, val animalId: String, val style: MaskStyle,
        override val center: Offset, override val size: Float, override val rotation: Float
    ) : Layer() {
        override fun moved(center: Offset, size: Float, rotation: Float) = copy(center = center, size = size, rotation = rotation)
    }

    data class StickerLayer(
        override val id: Long, val emoji: String,
        override val center: Offset, override val size: Float, override val rotation: Float
    ) : Layer() {
        override fun moved(center: Offset, size: Float, rotation: Float) = copy(center = center, size = size, rotation = rotation)
    }
}

private val emojiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textAlign = Paint.Align.CENTER
    typeface = Typeface.DEFAULT
}

fun DrawScope.drawLayer(layer: Layer) {
    withTransform({
        translate(layer.center.x, layer.center.y)
        rotate(layer.rotation, Offset.Zero)
    }) {
        when (layer) {
            is Layer.MaskLayer -> drawMask(layer.style, layer.size)
            is Layer.StickerLayer -> {
                emojiPaint.textSize = layer.size
                val fm = emojiPaint.fontMetrics
                drawContext.canvas.nativeCanvas.drawText(layer.emoji, 0f, -(fm.ascent + fm.descent) / 2f, emojiPaint)
            }
        }
    }
}

/** Khung chọn quanh lớp đang được chọn; [scale] = tỉ lệ ảnh → màn hình để nét vẽ luôn mảnh như nhau. */
fun DrawScope.drawSelection(layer: Layer, scale: Float, color: Color) {
    val r = layer.hitRadius
    val dash = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(14f / scale, 10f / scale))
    drawCircle(color, r, layer.center, style = Stroke(width = 3f / scale, pathEffect = dash))
}

/**
 * Vẽ mặt nạ con vật quanh gốc toạ độ (0,0) = giữa mặt. [w] là bề rộng khuôn mặt; chiều cao mặt h = 1.25w.
 * Tai nằm trên đỉnh đầu, mũi giữa mặt, ria hai bên má.
 */
fun DrawScope.drawMask(m: MaskStyle, w: Float) {
    val h = w * 1.25f
    when (m.ears) {
        EarShape.TRIANGLE -> for (side in listOf(-1f, 1f)) {
            val baseOut = Offset(side * 0.46f * w, -0.36f * h)
            val baseIn = Offset(side * 0.10f * w, -0.56f * h)
            val tip = Offset(side * 0.44f * w, -0.86f * h)
            drawPath(triangle(baseOut, baseIn, tip), m.earColor)
            val c = Offset((baseOut.x + baseIn.x + tip.x) / 3f, (baseOut.y + baseIn.y + tip.y) / 3f)
            drawPath(triangle(shrink(baseOut, c), shrink(baseIn, c), shrink(tip, c)), m.innerColor)
        }
        EarShape.ROUND -> for (side in listOf(-1f, 1f)) {
            val c = Offset(side * 0.38f * w, -0.52f * h)
            drawCircle(m.earColor, 0.19f * w, c)
            drawCircle(m.innerColor, 0.10f * w, c)
        }
        EarShape.LONG -> for (side in listOf(-1f, 1f)) {
            rotate(side * 12f, Offset(side * 0.18f * w, -0.55f * h)) {
                drawOval(m.earColor, Offset(side * 0.18f * w - 0.11f * w, -1.25f * h), Size(0.22f * w, 0.72f * h))
                drawOval(m.innerColor, Offset(side * 0.18f * w - 0.055f * w, -1.17f * h), Size(0.11f * w, 0.56f * h))
            }
        }
        EarShape.FLOPPY -> for (side in listOf(-1f, 1f)) {
            val pivot = Offset(side * 0.42f * w, -0.42f * h)
            rotate(side * -18f, pivot) {
                drawOval(m.earColor, Offset(pivot.x - 0.13f * w, pivot.y - 0.04f * h), Size(0.26f * w, 0.6f * h))
            }
        }
        EarShape.MANE -> {
            // bờm: vòng tròn các búi lông quanh mặt (chừa phần giữa mặt)
            val n = 18
            for (i in 0 until n) {
                val a = (i.toFloat() / n) * 2f * Math.PI.toFloat()
                // bỏ các búi ở phần cằm để không che miệng
                if (sin(a) > 0.75f) continue
                val c = Offset(cos(a) * 0.62f * w, sin(a) * 0.62f * h - 0.05f * h)
                drawCircle(m.maneColor.copy(alpha = 0.92f), 0.17f * w, c)
            }
            for (side in listOf(-1f, 1f)) {
                val c = Offset(side * 0.36f * w, -0.62f * h)
                drawCircle(m.earColor, 0.13f * w, c)
                drawCircle(m.innerColor, 0.07f * w, c)
            }
        }
    }

    if (m.stripes) {
        val stroke = Stroke(width = 0.035f * w, cap = StrokeCap.Round)
        for (dx in listOf(-0.09f, 0f, 0.09f)) {
            drawLine(Color(0xFF3E2723), Offset(dx * w, -0.52f * h), Offset(dx * w * 0.8f, -0.40f * h), stroke.width, StrokeCap.Round)
        }
        for (side in listOf(-1f, 1f)) for (dy in listOf(0f, 0.07f)) {
            drawLine(Color(0xFF3E2723), Offset(side * 0.5f * w, (0.02f + dy) * h), Offset(side * 0.36f * w, (0.04f + dy) * h), stroke.width, StrokeCap.Round)
        }
    }

    if (m.blush) for (side in listOf(-1f, 1f)) {
        drawCircle(Color(0xFFFF6F91).copy(alpha = 0.38f), 0.09f * w, Offset(side * 0.28f * w, 0.14f * h))
    }

    val noseY = 0.08f * h
    if (m.whiskers) for (side in listOf(-1f, 1f)) for (k in -1..1) {
        drawLine(
            Color(0xFF3E2723).copy(alpha = 0.85f),
            Offset(side * 0.13f * w, noseY + 0.03f * h + k * 0.015f * h),
            Offset(side * 0.5f * w, noseY + 0.02f * h + k * 0.07f * h),
            strokeWidth = 0.012f * w, cap = StrokeCap.Round
        )
    }

    when (m.nose) {
        NoseShape.TRIANGLE -> {
            val p = triangle(Offset(-0.075f * w, noseY - 0.02f * h), Offset(0.075f * w, noseY - 0.02f * h), Offset(0f, noseY + 0.05f * h))
            drawPath(p, m.noseColor)
        }
        NoseShape.ROUND -> {
            drawOval(m.noseColor, Offset(-0.08f * w, noseY - 0.03f * h), Size(0.16f * w, 0.09f * h))
            drawCircle(Color.White.copy(alpha = 0.5f), 0.02f * w, Offset(-0.03f * w, noseY - 0.01f * h))
        }
        NoseShape.SNOUT -> {
            drawOval(m.noseColor, Offset(-0.15f * w, noseY - 0.05f * h), Size(0.3f * w, 0.16f * h))
            drawOval(Color(0xFFAD1457), Offset(-0.08f * w, noseY - 0.01f * h), Size(0.05f * w, 0.07f * h))
            drawOval(Color(0xFFAD1457), Offset(0.03f * w, noseY - 0.01f * h), Size(0.05f * w, 0.07f * h))
        }
    }
}

private fun triangle(a: Offset, b: Offset, c: Offset) = Path().apply {
    moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); close()
}

private fun shrink(p: Offset, c: Offset, k: Float = 0.55f) = Offset(c.x + (p.x - c.x) * k, c.y + (p.y - c.y) * k)

/** Dịch chuyển tiện dụng cho preview trong ô vuông (con vật mẫu ở danh sách). */
fun DrawScope.drawMaskPreview(m: MaskStyle) {
    val w = size.minDimension * 0.42f
    translate(size.width / 2f, size.height * 0.62f) {
        drawOval(Color(0xFFFFE0C7), Offset(-w / 2f, -w * 0.625f), Size(w, w * 1.25f))
        drawMask(m, w)
        for (side in listOf(-1f, 1f)) drawCircle(Color(0xFF3E2723), 0.05f * w, Offset(side * 0.18f * w, -0.08f * w))
    }
}
