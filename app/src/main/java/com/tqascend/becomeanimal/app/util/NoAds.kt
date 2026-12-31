package com.tqascend.becomeanimal.app.util

import android.content.Context
import com.leking.ads.util.AppOpenManager

/**
 * Tắt quảng cáo TỪNG PHẦN (đổi bằng điểm, lưu ở premium/{uid}/until):
 * khi còn hạn thì KHÔNG hiện inter, banner, native, quảng cáo mở app/splash;
 * quảng cáo có thưởng (xem để nhận xu) VẪN hoạt động vì người dùng tự bấm xem.
 */
object NoAds {
    private fun p(ctx: Context) = ctx.getSharedPreferences("noads", Context.MODE_PRIVATE)

    fun until(ctx: Context): Long = p(ctx).getLong("until", 0L)
    fun active(ctx: Context): Boolean = until(ctx) > System.currentTimeMillis()

    /** Tăng mỗi khi trạng thái đổi: Compose đọc giá trị này để ẩn ngay banner/native đang hiện. */
    val changes = androidx.compose.runtime.mutableIntStateOf(0)

    fun set(ctx: Context, until: Long) {
        p(ctx).edit().putLong("until", until).apply()
        changes.intValue++
        refresh(ctx)
    }

    fun clear(ctx: Context) = set(ctx, 0L)

    /** Bật/tắt quảng cáo mở app (resume) theo trạng thái hiện tại; gọi lúc mở app, sau khi mua và khi app vào nền. */
    fun refresh(ctx: Context) {
        runCatching {
            if (active(ctx)) AppOpenManager.getInstance().disableAppResume() else AppOpenManager.getInstance().enableAppResume()
        }
    }

    /** Các gói tắt quảng cáo: số ngày → số điểm. */
    data class Pack(val id: String, val days: Int, val cost: Int)
    val packs = listOf(Pack("noads_1d", 1, 100), Pack("noads_7d", 7, 500), Pack("noads_30d", 30, 1800))
}
