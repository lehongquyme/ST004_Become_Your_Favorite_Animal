package com.tqascend.becomeanimal.app.util

import android.content.Context
import android.util.Log
import com.google.firebase.database.ServerValue
import com.tqascend.becomeanimal.app.data.Account
import com.tqascend.becomeanimal.app.data.Cloud
import com.tqascend.becomeanimal.app.data.FirebaseHub
import com.tqascend.becomeanimal.app.data.once
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import kotlin.coroutines.resume

/**
 * Điểm danh mỗi ngày: +[POINTS] 💎/ngày, chuỗi [STREAK_DAYS] ngày liên tiếp thì ngày cuối thưởng thêm [STREAK_BONUS].
 * Ngày tính theo GIỜ SERVER ([TrustedTime]) → chỉnh giờ máy không điểm danh thêm được.
 * Đã đăng nhập: ghi checkin/{uid} {day, at = giờ server, streak, count}; rules kiểm tra day đúng "hôm nay" và chuỗi hợp lệ.
 * Chơi tạm (chưa đăng nhập): lưu trên máy (vẫn dùng giờ server). 💎 cộng vào phần chờ đồng bộ, đăng nhập sẽ đẩy lên scores.
 */
object CheckIn {
    const val POINTS = 5
    const val STREAK_DAYS = 7
    const val STREAK_BONUS = 20

    sealed interface Result {
        /** [points] = 💎 được cộng; [streak] = ngày thứ mấy trong chuỗi (1..7). */
        data class Ok(val points: Int, val streak: Int) : Result
        data object Already : Result
        data object NeedNetwork : Result
        data object Failed : Result
    }

    /** Ngày điểm danh gần nhất (TrustedTime.dayIndex); -1 = chưa từng. */
    val day = MutableStateFlow(-1L)
    /** Ngày thứ mấy trong chuỗi ở lần điểm danh gần nhất (0 = chưa có). */
    val streak = MutableStateFlow(0)

    private fun guest(ctx: Context) = ctx.getSharedPreferences("checkin_guest", Context.MODE_PRIVATE)

    /** Số 💎 của lần điểm danh thứ [n] trong chuỗi. */
    fun pointsFor(n: Int) = POINTS + if (n == STREAK_DAYS) STREAK_BONUS else 0

    /** Tải trạng thái điểm danh (gọi khi mở Home / đăng nhập, đăng xuất). */
    suspend fun load(ctx: Context) {
        val uid = if (Account.isLoggedIn(ctx)) Cloud.uid(ctx) else null
        val db = FirebaseHub.db(ctx)
        if (uid == null || db == null) {
            day.value = guest(ctx).getLong("day", -1L); streak.value = guest(ctx).getInt("streak", 0); return
        }
        runCatching { db.getReference("checkin/$uid").once() }.getOrNull()?.let { s ->
            day.value = (s.child("day").value as? Number)?.toLong() ?: -1L
            streak.value = (s.child("streak").value as? Number)?.toInt() ?: 0
        }
    }

    suspend fun checkIn(ctx: Context): Result {
        if (!TrustedTime.synced || !Net.isOnline(ctx)) return Result.NeedNetwork
        val today = TrustedTime.dayIndex()
        if (day.value >= today) return Result.Already
        val uid = if (Account.isLoggedIn(ctx)) Cloud.uid(ctx) else null
        val db = FirebaseHub.db(ctx)
        // chuỗi: hôm qua có điểm danh → nối tiếp (sau ngày 7 quay về ngày 1); bỏ lỡ 1 ngày → bắt đầu lại
        fun next(lastDay: Long, lastStreak: Int) =
            if (lastDay == today - 1 && lastStreak > 0) lastStreak % STREAK_DAYS + 1 else 1
        val n: Int
        if (uid == null || db == null) {
            val g = guest(ctx)
            n = next(g.getLong("day", -1L), g.getInt("streak", 0))
            g.edit().putLong("day", today).putInt("streak", n).apply()
        } else {
            val ref = db.getReference("checkin/$uid")
            val snap = runCatching { withTimeout(15_000) { ref.once() } }.getOrElse { return Result.NeedNetwork }
            val last = (snap.child("day").value as? Number)?.toLong() ?: -1L
            if (last >= today) { day.value = last; return Result.Already }
            val count = (snap.child("count").value as? Number)?.toInt() ?: 0
            n = next(last, (snap.child("streak").value as? Number)?.toInt() ?: 0)
            val ok = runCatching {
                withTimeout(15_000) {
                    suspendCancellableCoroutine { c ->
                        ref.setValue(mapOf("day" to today, "at" to ServerValue.TIMESTAMP, "count" to count + 1,
                            "streak" to n, "deviceTime" to System.currentTimeMillis()))
                            .addOnCompleteListener { t -> if (c.isActive) c.resume(t.isSuccessful) }
                    }
                }
            }.onFailure { Log.w("CheckIn", "write", it) }.getOrDefault(false)
            // server từ chối (sai ngày theo giờ server / đã điểm danh / sai chuỗi) → không cộng
            if (!ok) return Result.Failed
        }
        val pts = pointsFor(n)
        day.value = today; streak.value = n
        TownPrefs.addPointsPending(ctx, pts)
        if (uid != null) Cloud.flushPoints(ctx)
        Analytics.log("checkin_day_$n", pts.toString())
        return Result.Ok(pts, n)
    }
}
