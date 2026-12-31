package com.tqascend.becomeanimal.app.util

/** Cấp độ: cấp L cần 40·L·(L−1) XP (cấp 2 = 80, cấp 3 = 240, cấp 4 = 480, cấp 5 = 800…). */
object Levels {
    fun xpFor(level: Int): Int = 40 * level * (level - 1)
    fun of(xp: Int): Int { var l = 1; while (xpFor(l + 1) <= xp) l++; return l }
    /** Tiến độ tới cấp kế tiếp, 0..1. */
    fun progress(xp: Int): Float {
        val l = of(xp); val a = xpFor(l); val b = xpFor(l + 1)
        return ((xp - a).toFloat() / (b - a)).coerceIn(0f, 1f)
    }

    // XP thưởng cho từng hoạt động
    const val FISH = 5
    const val QUEST = 20
    const val TALK = 3
    const val CHAT = 1
    const val BUY = 10
}
