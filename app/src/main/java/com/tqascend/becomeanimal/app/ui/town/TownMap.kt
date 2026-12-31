package com.tqascend.becomeanimal.app.ui.town

import android.graphics.Paint
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import com.tqascend.becomeanimal.app.model.Town
import kotlin.random.Random

private val emojiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }

/** Vẽ emoji có tâm tại (x, y); đơn vị theo hệ toạ độ hiện tại của DrawScope. */
fun DrawScope.emoji(text: String, x: Float, y: Float, size: Float) {
    emojiPaint.textSize = size
    val fm = emojiPaint.fontMetrics
    drawContext.canvas.nativeCanvas.drawText(text, x, y - (fm.ascent + fm.descent) / 2f, emojiPaint)
}

private class Deco(val emoji: String, val x: Float, val y: Float, val size: Float)

/** Cây, hoa trang trí: sinh 1 lần với seed cố định nên bản đồ lần nào cũng giống nhau. */
private val decos: List<Deco> by lazy {
    val r = Random(2026)
    val list = ArrayList<Deco>()
    // hàng cây viền quanh bản đồ
    var x = 30f
    while (x < Town.W) { list += Deco(if (r.nextBoolean()) "🌲" else "🌳", x, 24f, 54f); list += Deco("🌲", x, Town.H - 10f, 54f); x += 72f }
    var y = 90f
    while (y < Town.H - 40f) { list += Deco("🌳", 22f, y, 50f); list += Deco("🌲", Town.W - 22f, y, 50f); y += 80f }
    // vườn cây ăn quả
    for (i in 0 until 3) for (j in 0 until 4) list += Deco(if ((i + j) % 2 == 0) "🌳" else "🍎", 870f + j * 80f, 180f + i * 85f, if ((i + j) % 2 == 0) 60f else 34f)
    // hoa rải rác (tránh đường, hồ, quảng trường)
    val flowers = listOf("🌼", "🌷", "🌸", "🌻", "🍄", "🌿")
    var n = 0
    while (n < 70) {
        val fx = 60f + r.nextFloat() * (Town.W - 120f)
        val fy = 80f + r.nextFloat() * (Town.H - 140f)
        val onRoad = (fy in 730f..830f) || (fx in 555f..645f)
        val dx = (fx - Town.pondCenter.x) / (Town.pondRx + 30f)
        val dy = (fy - Town.pondCenter.y) / (Town.pondRy + 30f)
        val inPond = dx * dx + dy * dy < 1f
        val inOrchard = fx in 820f..1180f && fy in 130f..430f
        val nearPlaza = (Offset(fx, fy) - Town.fountain).getDistance() < 150f
        val nearBuilding = Town.spots.any { (Offset(fx, fy) - it.pos).getDistance() < 120f }
        if (!onRoad && !inPond && !inOrchard && !nearPlaza && !nearBuilding) {
            list += Deco(flowers[r.nextInt(flowers.size)], fx, fy, 20f + r.nextFloat() * 10f); n++
        }
    }
    list
}

/** Vẽ nền thị trấn. Gọi trong DrawScope đã scale theo density (1 đơn vị = 1dp) và dịch theo camera. */
fun DrawScope.drawTown(time: Float) {
    // cỏ
    drawRect(Color(0xFF9CCC65), Offset.Zero, Size(Town.W, Town.H))
    val r = Random(7)
    repeat(220) {
        drawCircle(Color(0xFF8BC34A), 3f + r.nextFloat() * 4f, Offset(r.nextFloat() * Town.W, r.nextFloat() * Town.H))
    }
    // đường đi
    val road = Color(0xFFF3D9A4)
    val edge = Color(0xFFE0BE7A)
    drawRect(edge, Offset(0f, 742f), Size(Town.W, 76f))
    drawRect(road, Offset(0f, 745f), Size(Town.W, 70f))
    drawRect(edge, Offset(562f, 0f), Size(76f, Town.H))
    drawRect(road, Offset(565f, 0f), Size(70f, Town.H))
    // nhánh tới các điểm
    for (s in Town.spots) {
        val left = minOf(s.pos.x, 600f); val right = maxOf(s.pos.x, 600f)
        drawRoundRect(road, Offset(left - 25f, s.pos.y - 25f), Size(right - left + 50f, 50f), CornerRadius(25f))
    }
    // quảng trường + đài phun nước
    drawCircle(edge, 134f, Town.fountain)
    drawCircle(road, 130f, Town.fountain)
    drawCircle(Color(0xFFB0BEC5), Town.fountainR + 8f, Town.fountain)
    drawCircle(Color(0xFF4FC3F7), Town.fountainR, Town.fountain)
    emoji("⛲", Town.fountain.x, Town.fountain.y - 10f, 70f)

    // hồ nước
    val pc = Town.pondCenter
    drawOval(Color(0xFFE6C88A), Offset(pc.x - Town.pondRx - 14f, pc.y - Town.pondRy - 14f), Size((Town.pondRx + 14f) * 2, (Town.pondRy + 14f) * 2))
    drawOval(Color(0xFF29B6F6), Offset(pc.x - Town.pondRx, pc.y - Town.pondRy), Size(Town.pondRx * 2, Town.pondRy * 2))
    // gợn sóng chuyển động
    for (i in 0 until 3) {
        val k = ((time * 0.35f + i / 3f) % 1f)
        drawOval(
            Color.White.copy(alpha = 0.35f * (1f - k)),
            Offset(pc.x - 40f - k * 70f, pc.y - 18f - k * 30f), Size(80f + k * 140f, 36f + k * 60f),
            style = Stroke(width = 3f)
        )
    }
    emoji("🪷", pc.x - 90f, pc.y - 40f, 30f)
    emoji("🦆", pc.x + 60f + kotlin.math.sin(time * 0.6f) * 40f, pc.y + 20f, 34f)
    emoji("🪷", pc.x + 100f, pc.y - 60f, 26f)

    // vườn cây ăn quả
    drawRoundRect(Color(0xFF7CB342), Offset(820f, 130f), Size(360f, 300f), CornerRadius(30f))

    // trang trí
    for (d in decos) emoji(d.emoji, d.x, d.y, d.size)

    // toà nhà
    emoji("🏪", 280f, 1110f, 120f)
    emoji("🏡", 930f, 1110f, 120f)
    emoji("📋", 700f, 670f, 46f)

    // vòng sáng đánh dấu chỗ đứng tương tác
    val pulse = 0.5f + 0.5f * kotlin.math.sin(time * 3f)
    for (s in Town.spots) {
        drawCircle(Color.White.copy(alpha = 0.25f + 0.25f * pulse), 30f, s.pos)
        drawCircle(Color.White.copy(alpha = 0.8f), 30f, s.pos, style = Stroke(width = 3f))
        if (s.emoji != "📋") emoji(s.emoji, s.pos.x, s.pos.y, 26f)
    }
}
