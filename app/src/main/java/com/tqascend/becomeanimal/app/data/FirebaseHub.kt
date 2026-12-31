package com.tqascend.becomeanimal.app.data

import android.content.Context
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.tqascend.becomeanimal.app.BuildConfig
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Điểm truy cập Firebase dùng chung (Auth + Realtime Database).
 * Mặc định dùng project thật (app/google-services.json). Build với -PfirebaseEmulator=true để test với Firebase Emulator.
 */
object FirebaseHub {
    const val DB_URL = "https://become-your-favorite-animal-default-rtdb.asia-southeast1.firebasedatabase.app"

    // Emulator chạy ở 127.0.0.1 trên máy dev; chuyển cổng vào máy ảo bằng: adb reverse tcp:9000 tcp:9000 && adb reverse tcp:9099 tcp:9099
    // (không dùng 10.0.2.2: khi nối lại, SDK chuyển sang địa chỉ host mà emulator báo về nên sẽ lỗi)
    private const val EMU_HOST = "127.0.0.1"
    private const val EMU_PROJECT = "demo-becomeanimal"
    private const val EMU_APP = "town-emulator"
    private var authWired = false

    val emulator: Boolean get() = BuildConfig.DEBUG && BuildConfig.FIREBASE_EMULATOR

    fun app(ctx: Context): FirebaseApp? {
        if (!emulator) return runCatching { FirebaseApp.getInstance() }.getOrNull()
        runCatching { FirebaseApp.getInstance(EMU_APP) }.getOrNull()?.let { return it }
        val opts = FirebaseOptions.Builder()
            .setProjectId(EMU_PROJECT)
            .setApplicationId("1:000000000000:android:0000000000000000")
            .setApiKey("AIzaSyLocalEmulatorKey-000000000000000")
            .setDatabaseUrl("https://$EMU_PROJECT-default-rtdb.firebaseio.com")
            .build()
        return FirebaseApp.initializeApp(ctx.applicationContext, opts, EMU_APP)
    }

    fun auth(ctx: Context): FirebaseAuth? = app(ctx)?.let { a ->
        FirebaseAuth.getInstance(a).also { if (emulator && !authWired) { it.useEmulator(EMU_HOST, 9099); authWired = true } }
    }

    @Volatile private var dbCache: FirebaseDatabase? = null

    /** Luôn trả về cùng một instance: sau useEmulator, FirebaseDatabase.getInstance() có thể tạo instance mới trỏ về server thật. */
    fun db(ctx: Context): FirebaseDatabase? = dbCache ?: synchronized(this) {
        dbCache ?: app(ctx)?.let { a ->
            if (emulator) FirebaseDatabase.getInstance(a).also { it.setLogLevel(com.google.firebase.database.Logger.Level.DEBUG); it.useEmulator(EMU_HOST, 9000) }
            else FirebaseDatabase.getInstance(a, DB_URL)
        }?.also { dbCache = it }
    }
}

suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { c ->
    addOnSuccessListener { c.resume(it) }
    addOnFailureListener { c.resumeWithException(it) }
}

/** Đọc một lần. Dùng listener một lần thay cho Query.get(), vì get() có lúc treo khi nhiều lệnh đọc chờ kết nối cùng lúc. */
suspend fun com.google.firebase.database.Query.once(): com.google.firebase.database.DataSnapshot = suspendCancellableCoroutine { c ->
    addListenerForSingleValueEvent(object : com.google.firebase.database.ValueEventListener {
        override fun onDataChange(s: com.google.firebase.database.DataSnapshot) { if (c.isActive) c.resume(s) }
        override fun onCancelled(e: com.google.firebase.database.DatabaseError) { if (c.isActive) c.resumeWithException(e.toException()) }
    })
}
