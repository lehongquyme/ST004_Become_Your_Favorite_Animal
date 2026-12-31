package com.tqascend.becomeanimal.app.util

import android.content.Context
import com.tqascend.becomeanimal.app.model.QuestType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Dữ liệu thị trấn: xu, đồ đã mua/đang đeo, con vật đang chơi, tiến độ nhiệm vụ trong ngày. */
object TownPrefs {
    private fun p(ctx: Context) = ctx.getSharedPreferences("town", Context.MODE_PRIVATE)
    private const val START_COINS = 50

    fun coins(ctx: Context) = p(ctx).getInt("coins", START_COINS)
    fun addCoins(ctx: Context, n: Int) = p(ctx).edit().putInt("coins", coins(ctx) + n).apply()
    fun spend(ctx: Context, n: Int): Boolean {
        val c = coins(ctx)
        if (c < n) return false
        p(ctx).edit().putInt("coins", c - n).apply()
        return true
    }

    fun owned(ctx: Context): Set<String> = p(ctx).getStringSet("owned", emptySet()).orEmpty().toSet()
    fun addOwned(ctx: Context, id: String) = p(ctx).edit().putStringSet("owned", owned(ctx) + id).apply()
    fun equipped(ctx: Context): String? = p(ctx).getString("equipped", null)
    fun equip(ctx: Context, id: String?) = p(ctx).edit().putString("equipped", id).apply()

    /** Con vật đang dùng trong thị trấn; chưa chọn thì lấy kết quả quiz, chưa làm quiz thì là cáo. */
    fun animal(ctx: Context): String = p(ctx).getString("animal", null) ?: AppPrefs.myAnimal(ctx) ?: "fox"
    fun setAnimal(ctx: Context, id: String) = p(ctx).edit().putString("animal", id).apply()

    /** Điểm kinh nghiệm; cấp độ tính từ XP (xem [Levels]). Trả về true nếu vừa lên cấp. */
    fun xp(ctx: Context) = p(ctx).getInt("xp", 0)
    fun addXp(ctx: Context, n: Int): Boolean {
        val before = Levels.of(xp(ctx))
        // XP chỉ dùng để lên cấp; 💎 (điểm chung) được thưởng riêng qua Rewards
        p(ctx).edit().putInt("xp", xp(ctx) + n).apply()
        return Levels.of(xp(ctx)) > before
    }
    /** Điểm chung: số dư trên mây lần đồng bộ gần nhất + phần kiếm được chưa đẩy lên. */
    fun points(ctx: Context) = p(ctx).getInt("pts", 0) + pointsPending(ctx)
    fun pointsPending(ctx: Context) = p(ctx).getInt("pts_pending", 0)
    /** Đã đẩy [sent] điểm lên, số dư trên mây giờ là [total]. */
    fun pointsSynced(ctx: Context, total: Int, sent: Int) =
        p(ctx).edit().putInt("pts", total).putInt("pts_pending", (pointsPending(ctx) - sent).coerceAtLeast(0)).apply()
    fun setPointsCache(ctx: Context, total: Int) = p(ctx).edit().putInt("pts", total).apply()
    fun addPointsPending(ctx: Context, n: Int) = p(ctx).edit().putInt("pts_pending", pointsPending(ctx) + n).apply()

    fun setNick(ctx: Context, nick: String) = p(ctx).edit().putString("nick", nick).apply()

    /** Ghi đè toàn bộ dữ liệu từ đám mây (sau khi đăng nhập). */
    fun applyCloud(ctx: Context, nick: String?, animal: String?, acc: String?, coins: Int?, xp: Int?, owned: Set<String>?) {
        val e = p(ctx).edit()
        nick?.let { e.putString("nick", it) }
        animal?.let { e.putString("animal", it) }
        e.putString("equipped", acc?.takeIf { it.isNotEmpty() })
        coins?.let { e.putInt("coins", it) }
        xp?.let { e.putInt("xp", it) }
        owned?.let { e.putStringSet("owned", it) }
        e.apply()
    }

    /** Đăng xuất: xoá dữ liệu thị trấn trên máy (dữ liệu vẫn còn trên mây). */
    fun clear(ctx: Context) = p(ctx).edit().clear().apply()

    fun prefs(ctx: Context) = p(ctx)

    /** Biệt danh online tự sinh (không dùng tên thật), ví dụ "Sunny Fox 42". */
    fun nick(ctx: Context): String = p(ctx).getString("nick", null) ?: run {
        val adj = listOf("Sunny", "Happy", "Brave", "Fluffy", "Lucky", "Jolly", "Tiny", "Sparkly", "Bouncy", "Cozy", "Silly", "Swift").random()
        val animal = listOf("Fox", "Bunny", "Panda", "Kitty", "Puppy", "Tiger", "Koala", "Bear", "Lion", "Piggy", "Mouse", "Wolf").random()
        "$adj $animal ${(10..99).random()}".also { p(ctx).edit().putString("nick", it).apply() }
    }

    /** Người chơi đã bị tắt tiếng (không hiện bong bóng chat của họ). */
    fun muted(ctx: Context): Set<String> = p(ctx).getStringSet("muted", emptySet()).orEmpty().toSet()
    fun setMuted(ctx: Context, uid: String, on: Boolean) =
        p(ctx).edit().putStringSet("muted", if (on) muted(ctx) + uid else muted(ctx) - uid).apply()

    private fun today() = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())

    /** Sang ngày mới thì xoá tiến độ nhiệm vụ. */
    private fun ensureToday(ctx: Context) {
        val t = today()
        if (p(ctx).getString("quest_date", null) != t) {
            val e = p(ctx).edit().putString("quest_date", t)
            QuestType.entries.forEach { e.remove("q_${it.name}").remove("c_${it.name}") }
            e.apply()
        }
    }

    fun progress(ctx: Context, t: QuestType): Int { ensureToday(ctx); return p(ctx).getInt("q_${t.name}", 0) }
    fun addProgress(ctx: Context, t: QuestType, n: Int = 1) {
        ensureToday(ctx)
        p(ctx).edit().putInt("q_${t.name}", progress(ctx, t) + n).apply()
    }
    fun claimed(ctx: Context, t: QuestType): Boolean { ensureToday(ctx); return p(ctx).getBoolean("c_${t.name}", false) }
    fun claim(ctx: Context, t: QuestType) { ensureToday(ctx); p(ctx).edit().putBoolean("c_${t.name}", true).apply() }
}
