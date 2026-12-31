package com.tqascend.becomeanimal.app.ui.town

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import com.tqascend.becomeanimal.app.model.Npc
import com.tqascend.becomeanimal.app.model.Spot
import com.tqascend.becomeanimal.app.model.Town
import kotlin.math.hypot
import kotlin.random.Random

/** Một nhân vật trên bản đồ (người chơi hoặc bạn thú). Toạ độ tính bằng dp, là vị trí chân. */
class Entity(val id: String, emoji: String, start: Offset, val npc: Npc? = null) {
    var emoji by mutableStateOf(emoji)
    var pos by mutableStateOf(start)
    var facingLeft by mutableStateOf(false)
    var bubble by mutableStateOf<String?>(null)
    var walking by mutableStateOf(false)
    var bubbleUntil = 0L
    var target: Offset = start
    var waitUntil = 0L
    var lastTalk = 0L
    var lastGreet = 0L
    /** Câu tiếp theo bạn thú sẽ nói (lần lượt, để bé nghe đủ lời hướng dẫn). */
    var lineIdx = 0

    /** Bong bóng chat: tối thiểu [ms], câu dài thì hiện lâu hơn để kịp đọc (tối đa 12 giây). */
    fun say(text: String, now: Long, ms: Long = 6000) {
        bubble = text
        bubbleUntil = now + maxOf(ms, (3000L + text.length * 150L).coerceAtMost(12_000L))
    }
}

/** Thứ người chơi có thể tương tác khi đứng gần: một điểm trên bản đồ hoặc một bạn thú. */
sealed class Target {
    data class AtSpot(val spot: Spot) : Target()
    data class AtNpc(val entity: Entity) : Target()
}

class TownState(playerEmoji: String) {
    val player = Entity("me", playerEmoji, Town.start)
    val npcs = Town.npcs.map { Entity(it.id, it.emoji, it.home, it) }
    /** Hướng joystick, độ dài 0..1. */
    var joystick = Offset.Zero
    private var nextAmbient = 0L

    companion object {
        const val PLAYER_SPEED = 170f   // dp / giây
        const val REACH = 80f           // khoảng cách để tương tác
        const val HEAR = 220f           // khoảng cách bạn thú nghe thấy câu chat
        const val GREET = 140f          // lại gần cỡ này thì bạn thú tự chào / hướng dẫn
        const val GREET_COOLDOWN = 25_000L
    }

    private fun blocked(p: Offset): Boolean {
        if (p.x < 20f || p.y < 40f || p.x > Town.W - 20f || p.y > Town.H - 10f) return true
        val dx = (p.x - Town.pondCenter.x) / Town.pondRx
        val dy = (p.y - Town.pondCenter.y) / Town.pondRy
        if (dx * dx + dy * dy < 1f) return true
        return hypot(p.x - Town.fountain.x, p.y - Town.fountain.y) < Town.fountainR
    }

    /** Di chuyển có trượt theo từng trục khi va vào hồ/tường. */
    private fun moveTo(e: Entity, d: Offset) {
        val p = e.pos
        val full = p + d
        e.pos = when {
            !blocked(full) -> full
            !blocked(Offset(p.x + d.x, p.y)) -> Offset(p.x + d.x, p.y)
            !blocked(Offset(p.x, p.y + d.y)) -> Offset(p.x, p.y + d.y)
            else -> p
        }
        if (d.x < -0.01f) e.facingLeft = true else if (d.x > 0.01f) e.facingLeft = false
    }

    /**
     * [ambientText] trả về 1 câu ngẫu nhiên cho bạn thú tự nói; [greetText] là câu bạn thú nói khi người chơi lại gần.
     * Bạn thú đứng cố định ở chỗ của mình (như người hướng dẫn), chỉ quay mặt về phía người chơi.
     */
    fun step(dt: Float, now: Long, ambientText: () -> String, greetText: (Entity) -> String) {
        val j = joystick
        player.walking = j.getDistance() > 0.1f
        if (player.walking) moveTo(player, j * (PLAYER_SPEED * dt))

        for (n in npcs) {
            n.walking = false
            n.pos = n.npc!!.home
            val d = (player.pos - n.pos).getDistance()
            if (d < HEAR) n.facingLeft = player.pos.x < n.pos.x
            if (d < GREET && now - n.lastGreet > GREET_COOLDOWN && now - n.lastTalk > 4000) {
                n.lastGreet = now
                n.say(greetText(n), now)
            }
        }

        // bạn thú thỉnh thoảng tự nói
        if (nextAmbient == 0L) nextAmbient = now + 4000
        if (now > nextAmbient) {
            // chỉ bạn thú ở xa người chơi mới tự nói, để không đè lời hướng dẫn
            npcs.filter { it.bubble == null && (it.pos - player.pos).getDistance() > GREET }.randomOrNull()?.say(ambientText(), now)
            nextAmbient = now + Random.nextLong(6000, 12000)
        }

        (npcs + player).forEach { if (it.bubble != null && now > it.bubbleUntil) it.bubble = null }
    }

    /** Thứ gần người chơi nhất trong tầm với (bạn thú ưu tiên hơn điểm). */
    fun nearest(): Target? {
        val p = player.pos
        val npc = npcs.map { it to (it.pos - p).getDistance() }.filter { it.second < REACH }.minByOrNull { it.second }
        if (npc != null) return Target.AtNpc(npc.first)
        val spot = Town.spots.map { it to (it.pos - p).getDistance() }.filter { it.second < REACH }.minByOrNull { it.second }
        return spot?.let { Target.AtSpot(it.first) }
    }

    fun npcsInEarshot(): List<Entity> = npcs.filter { (it.pos - player.pos).getDistance() < HEAR }
        .sortedBy { (it.pos - player.pos).getDistance() }
}
