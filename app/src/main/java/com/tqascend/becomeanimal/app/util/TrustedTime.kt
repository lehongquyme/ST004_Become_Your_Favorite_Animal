package com.tqascend.becomeanimal.app.util

import android.content.Context
import android.os.SystemClock
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.ValueEventListener
import com.tqascend.becomeanimal.app.data.FirebaseHub

/**
 * Đồng hồ không phụ thuộc giờ hệ thống của máy (chống chỉnh giờ để điểm danh nhiều lần).
 *  - Có mạng: lấy độ lệch giờ server Firebase (.info/serverTimeOffset) → mốc giờ server + SystemClock.elapsedRealtime()
 *    (elapsedRealtime không đổi khi người dùng chỉnh giờ).
 *  - Khởi động lại máy khi offline: giờ máy + độ lệch đã biết lần trước.
 */
object TrustedTime {
    private const val PREFS = "trusted_time"
    /** Mốc qua ngày theo giờ Việt Nam (UTC+7), dùng chung với rules "checkin". */
    const val TZ_OFFSET_MS = 7 * 3_600_000L
    @Volatile private var anchorServer = 0L
    @Volatile private var anchorElapsed = -1L
    @Volatile private var savedOffset = 0L
    private var app: Context? = null

    /** Đã có mốc giờ server trong lần bật máy này chưa (điểm danh cần có). */
    val synced: Boolean get() = anchorElapsed >= 0 && SystemClock.elapsedRealtime() >= anchorElapsed

    fun init(ctx: Context) {
        if (app != null) return
        val c = ctx.applicationContext
        app = c
        val p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        savedOffset = p.getLong("offset", 0L)
        // mốc cũ chỉ còn dùng được nếu máy chưa khởi động lại
        val e = p.getLong("anchorElapsed", -1L)
        if (e >= 0 && SystemClock.elapsedRealtime() >= e) { anchorElapsed = e; anchorServer = p.getLong("anchorServer", 0L) }
        runCatching {
            val db = FirebaseHub.db(c) ?: return
            db.getReference(".info/serverTimeOffset").addValueEventListener(object : ValueEventListener {
                override fun onDataChange(s: DataSnapshot) {
                    val off = (s.value as? Number)?.toLong() ?: return
                    if (off == 0L && anchorElapsed >= 0) return
                    anchor(System.currentTimeMillis() + off, off)
                }
                override fun onCancelled(e: DatabaseError) {}
            })
            db.getReference(".info/connected").addValueEventListener(object : ValueEventListener {
                override fun onDataChange(s: DataSnapshot) {
                    if (s.getValue(Boolean::class.java) == true && anchorElapsed < 0) anchor(System.currentTimeMillis() + savedOffset, savedOffset)
                }
                override fun onCancelled(e: DatabaseError) {}
            })
        }
    }

    private fun anchor(server: Long, offset: Long) {
        anchorServer = server; anchorElapsed = SystemClock.elapsedRealtime(); savedOffset = offset
        app?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()
            ?.putLong("offset", offset)?.putLong("anchorServer", anchorServer)?.putLong("anchorElapsed", anchorElapsed)?.apply()
    }

    /** Giờ hiện tại đáng tin (ms, theo giờ server). */
    fun now(): Long =
        if (synced) anchorServer + (SystemClock.elapsedRealtime() - anchorElapsed)
        else System.currentTimeMillis() + savedOffset

    /** Số thứ tự ngày theo giờ Việt Nam (UTC+7). */
    fun dayIndex(t: Long = now()): Long = Math.floorDiv(t + TZ_OFFSET_MS, 86_400_000L)
}
