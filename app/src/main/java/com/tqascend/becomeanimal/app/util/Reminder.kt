package com.tqascend.becomeanimal.app.util

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.tqascend.becomeanimal.app.R
import com.tqascend.becomeanimal.app.ui.onboarding.splash.SplashActivity
import java.util.Calendar

/**
 * Thông báo nhắc theo giờ cố định mỗi ngày (sáng / trưa / tối), nội dung xoay vòng theo ngày.
 * Dùng AlarmManager (không cần thư viện thêm): mỗi lần báo xong tự hẹn khung giờ kế tiếp;
 * mở app / khởi động lại máy / cập nhật app / đổi giờ đều hẹn lại.
 * Bỏ qua nếu người dùng vừa mở app trong [QUIET_MS] để đỡ làm phiền.
 */
object Reminder {
    private const val CHANNEL = "daily"
    private const val ACTION = "com.tqascend.becomeanimal.app.REMINDER"
    private const val QUIET_MS = 2 * 60 * 60 * 1000L

    /** Các khung giờ (giờ, phút) trong ngày — chỉnh tại đây. */
    val SLOTS = listOf(9 to 0, 12 to 30, 19 to 30)

    /** Nội dung theo khung giờ, mỗi khung 2 mẫu xoay theo ngày: (tiêu đề, nội dung). */
    private val MESSAGES = listOf(
        listOf(R.string.notif_m1_t to R.string.notif_m1_b, R.string.notif_m2_t to R.string.notif_m2_b),
        listOf(R.string.notif_n1_t to R.string.notif_n1_b, R.string.notif_n2_t to R.string.notif_n2_b),
        listOf(R.string.notif_e1_t to R.string.notif_e1_b, R.string.notif_e2_t to R.string.notif_e2_b)
    )

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("reminder", Context.MODE_PRIVATE)

    /** Gọi khi người dùng đang mở app (BaseActivity.onResume). */
    fun markOpened(ctx: Context) = prefs(ctx).edit().putLong("last_open", System.currentTimeMillis()).apply()

    fun createChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val ch = NotificationChannel(CHANNEL, Str.get(R.string.notif_channel), NotificationManager.IMPORTANCE_DEFAULT)
            ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }
    }

    /** Khung giờ kế tiếp tính từ [now]: trả về (chỉ số khung, thời điểm ms). */
    fun next(now: Long = System.currentTimeMillis()): Pair<Int, Long> {
        val best = (0..1).flatMap { day ->
            SLOTS.mapIndexed { i, (h, m) ->
                val c = Calendar.getInstance().apply {
                    timeInMillis = now; add(Calendar.DAY_OF_YEAR, day)
                    set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, m); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }
                i to c.timeInMillis
            }
        }.filter { it.second > now + 30_000 }.minBy { it.second }
        return best
    }

    /** Hẹn báo cho khung giờ kế tiếp (thay lịch cũ nếu có). */
    fun schedule(ctx: Context) {
        val (slot, at) = next()
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val pi = PendingIntent.getBroadcast(
            ctx, 7001, Intent(ctx, ReminderReceiver::class.java).setAction(ACTION).putExtra("slot", slot),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        // máy cho phép báo thức chính xác thì báo đúng giờ; không thì báo trong khoảng 10 phút sau giờ hẹn
        // (không xin quyền SCHEDULE_EXACT_ALARM vì app không phải đồng hồ báo thức)
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        else am.setWindow(AlarmManager.RTC_WAKEUP, at, 10 * 60 * 1000L, pi)
    }

    fun show(ctx: Context, slot: Int) {
        if (System.currentTimeMillis() - prefs(ctx).getLong("last_open", 0L) < QUIET_MS) return
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        createChannel(ctx)
        val options = MESSAGES[slot.coerceIn(0, MESSAGES.lastIndex)]
        val (t, b) = options[Calendar.getInstance().get(Calendar.DAY_OF_YEAR) % options.size]
        val pi = PendingIntent.getActivity(
            ctx, 7002, Intent(ctx, SplashActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val text = Str.get(b)
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_paw)
            .setColor(0xFF7C4DFF.toInt())
            .setContentTitle(Str.get(t))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        try { NotificationManagerCompat.from(ctx).notify(7000, n) } catch (_: SecurityException) {}
        Analytics.log("notif_show_slot$slot")
    }
}

/** Nhận báo thức của Reminder, và hẹn lại sau khi khởi động máy / cập nhật app / đổi giờ. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Str.app = ctx.applicationContext
        if (intent.action == "com.tqascend.becomeanimal.app.REMINDER") Reminder.show(ctx, intent.getIntExtra("slot", 0))
        Reminder.schedule(ctx)
    }
}
