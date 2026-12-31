package com.tqascend.becomeanimal.app.util

import android.content.Context
import android.widget.Toast
import com.tqascend.becomeanimal.app.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Thưởng 💎 (điểm chung scores/{uid}, dùng để tắt quảng cáo) và XP cho các hoạt động.
 * Mỗi hoạt động có giới hạn số lần được thưởng trong ngày để tránh cày điểm.
 * 💎 cộng vào phần chờ đồng bộ (pts_pending) — Cloud tự đẩy lên khi đăng nhập/có mạng.
 */
object Rewards {
    enum class Kind(val gems: Int, val xp: Int, val dailyCap: Int) {
        QUIZ(10, 20, 3),         // làm xong "Bạn là con gì?"
        SELFIE(10, 15, 5),       // lưu ảnh Selfie hoá thú
        ANIMAL(2, 3, 12),        // xem một con vật (mỗi con 1 lần/ngày)
        FISH(2, 0, 40),          // câu được cá (XP đã cộng sẵn trong thị trấn)
        FRUIT(5, 0, 20),         // chơi xong hái quả
        QUEST(10, 0, 10),        // nhận thưởng nhiệm vụ
        FRIEND(100, 0, Int.MAX_VALUE) // có bạn mới (mỗi người bạn chỉ 1 lần, Cloud kiểm tra)
    }

    private fun today() = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
    private fun prefs(ctx: Context) = TownPrefs.prefs(ctx)

    /** Còn được thưởng [kind] hôm nay không ([key] để phân biệt, vd. từng con vật). */
    fun canGet(ctx: Context, kind: Kind, key: String? = null): Boolean {
        val d = today()
        if (key != null && prefs(ctx).getBoolean("rw_${kind.name}_${key}_$d", false)) return false
        return prefs(ctx).getInt("rw_${kind.name}_$d", 0) < kind.dailyCap
    }

    /**
     * Thưởng nếu còn lượt hôm nay. Trả về số 💎 đã thưởng (0 nếu hết lượt).
     * [toast] = true thì hiện "+N 💎 · +M XP".
     */
    fun give(ctx: Context, kind: Kind, key: String? = null, toast: Boolean = false): Int {
        if (!canGet(ctx, kind, key)) return 0
        val d = today()
        prefs(ctx).edit().apply {
            putInt("rw_${kind.name}_$d", prefs(ctx).getInt("rw_${kind.name}_$d", 0) + 1)
            if (key != null) putBoolean("rw_${kind.name}_${key}_$d", true)
        }.apply()
        TownPrefs.addPointsPending(ctx, kind.gems)
        if (kind.xp > 0) TownPrefs.addXp(ctx, kind.xp)
        Analytics.log("reward_${kind.name.lowercase()}", kind.gems.toString())
        if (toast) show(ctx, kind.gems, kind.xp)
        return kind.gems
    }

    fun show(ctx: Context, gems: Int, xp: Int) {
        val l = Lang.wrap(ctx)   // theo ngôn ngữ đã chọn trong app
        val msg = if (xp > 0) l.getString(R.string.reward_gems_xp, gems, xp) else l.getString(R.string.reward_gems, gems)
        Toast.makeText(ctx.applicationContext, "🎉 $msg", Toast.LENGTH_SHORT).show()
    }
}
