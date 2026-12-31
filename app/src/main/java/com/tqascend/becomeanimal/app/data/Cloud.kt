package com.tqascend.becomeanimal.app.data

import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.MutableData
import com.google.firebase.database.ServerValue
import com.google.firebase.database.Transaction
import com.tqascend.becomeanimal.app.util.NoAds
import com.tqascend.becomeanimal.app.util.Levels
import com.tqascend.becomeanimal.app.util.TownPrefs

data class PublicPlayer(val uid: String, val nick: String, val animal: String, val acc: String?, val xp: Int) {
    val level get() = Levels.of(xp)
}
data class Friend(val p: PublicPlayer, val online: Boolean, val room: Int)
/** Một tin nhắn riêng giữa hai người bạn. */
data class DmMessage(val id: String, val from: String, val text: String, val t: Long)
/** Tin cuối của một cuộc trò chuyện trong hộp thư (để hiện xem trước + số tin chưa đọc). */
data class InboxItem(val fid: String, val text: String, val t: Long, val from: String, val read: Boolean)

/**
 * Dữ liệu theo tài khoản trên Realtime Database:
 *  users/{uid}            hồ sơ riêng: nick, animal, acc, coins, xp, owned   (chỉ chủ tài khoản đọc/ghi)
 *  public/{uid}           {n, a, c, xp} cho bảng xếp hạng + danh sách bạn
 *  status/{uid}           {on, room, t} đang online ở phòng nào (TownOnline ghi)
 *  friends/{uid}/{fid}    true
 *  requests/{to}/{from}   lời mời kết bạn {n, a, t}
 *  scores/{uid}           điểm 💎 {name, avatarEmoji, total, redeemed, updatedAt} — cộng/trừ bằng transaction
 *  premium/{uid}          tắt quảng cáo {until, updatedAt, history/{id}}
 *  dms/{a_b}/{push}       tin nhắn riêng {u, m, t} giữa 2 người là bạn (a_b = 2 uid xếp theo thứ tự)
 *  inbox/{uid}/{fid}      tin cuối của từng cuộc trò chuyện {m, t, u, r(đã đọc)}
 * Máy giữ bản sao trong TownPrefs; mỗi lần thay đổi thì tự đẩy lên (gom 1,5 giây).
 */
object Cloud {
    private const val TAG = "Cloud"
    private val synced = setOf("nick", "animal", "equipped", "coins", "xp", "owned", "pts_pending")
    private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null
    private var applying = false
    private val main = Handler(Looper.getMainLooper())
    private var pending: Runnable? = null

    fun uid(ctx: Context) = FirebaseHub.auth(ctx)?.currentUser?.uid

    /** Sau khi đăng nhập: có dữ liệu trên mây thì lấy về, chưa có thì đẩy dữ liệu trên máy lên. */
    suspend fun pull(ctx: Context) {
        val db = FirebaseHub.db(ctx) ?: return
        val uid = uid(ctx) ?: return
        val s = db.getReference("users/$uid").once()
        if (s.exists()) {
            applying = true
            TownPrefs.applyCloud(
                ctx,
                nick = s.child("nick").getValue(String::class.java),
                animal = s.child("animal").getValue(String::class.java),
                acc = s.child("acc").getValue(String::class.java) ?: "",
                coins = s.child("coins").getValue(Long::class.java)?.toInt(),
                xp = s.child("xp").getValue(Long::class.java)?.toInt(),
                owned = s.child("owned").children.mapNotNull { it.key }.toSet()
            )
            applying = false
            pushPublic(ctx)
        } else pushNow(ctx)
        // điểm chung: chưa có bản ghi scores thì lấy toàn bộ XP đã kiếm làm điểm khởi đầu (chỉ 1 lần)
        val sc = db.getReference("scores/$uid").once()
        if (!sc.exists() && TownPrefs.pointsPending(ctx) == 0) TownPrefs.addPointsPending(ctx, TownPrefs.xp(ctx))
        TownPrefs.setPointsCache(ctx, sc.child("total").getValue(Long::class.java)?.toInt() ?: 0)
        flushPoints(ctx)
        // tắt quảng cáo đã đổi
        val until = db.getReference("premium/$uid/until").once().getValue(Long::class.java) ?: 0L
        NoAds.set(ctx, until)
        startAutoSync(ctx)
    }

    fun startAutoSync(ctx: Context) {
        if (listener != null || uid(ctx) == null) return
        val app = ctx.applicationContext
        listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key -> if (!applying && key in synced) schedule(app) }
        TownPrefs.prefs(app).registerOnSharedPreferenceChangeListener(listener)
        startFriendRewards(app)
    }

    // ── Thưởng 💎 khi có bạn mới ──
    private var stopFriendRewards: (() -> Unit)? = null

    /**
     * Mỗi khi có người bạn mới (dù mình gửi hay mình đồng ý, ở màn nào) thì +100 💎, mỗi người bạn chỉ 1 lần
     * (users/{me}/frRewarded/{fid}). Lần đầu chạy: đánh dấu các bạn sẵn có mà không thưởng.
     */
    private fun startFriendRewards(ctx: Context) {
        if (stopFriendRewards != null) return
        val db = FirebaseHub.db(ctx) ?: return
        val me = uid(ctx) ?: return
        val rewardedRef = db.getReference("users/$me/frRewarded")
        val friendsRef = db.getReference("friends/$me")
        var rewarded: MutableSet<String>? = null
        val l = object : com.google.firebase.database.ValueEventListener {
            override fun onDataChange(s: DataSnapshot) {
                val ids = s.children.mapNotNull { it.key }.toSet()
                val done = rewarded ?: return
                for (fid in ids - done) {
                    done += fid
                    rewardedRef.child(fid).setValue(true)
                    TownPrefs.addPointsPending(ctx, com.tqascend.becomeanimal.app.util.Rewards.Kind.FRIEND.gems)
                    com.tqascend.becomeanimal.app.util.Analytics.log("reward_friend")
                    android.widget.Toast.makeText(ctx, com.tqascend.becomeanimal.app.util.Lang.wrap(ctx).getString(com.tqascend.becomeanimal.app.R.string.reward_friend,
                        com.tqascend.becomeanimal.app.util.Rewards.Kind.FRIEND.gems), android.widget.Toast.LENGTH_LONG).show()
                }
            }
            override fun onCancelled(e: DatabaseError) { Log.w(TAG, "friend rewards cancelled: ${e.message}") }
        }
        rewardedRef.get().addOnSuccessListener { r ->
            if (!r.exists()) {
                // lần đầu: các bạn sẵn có không tính là bạn mới
                friendsRef.get().addOnSuccessListener { f ->
                    val ids = f.children.mapNotNull { it.key }
                    rewardedRef.updateChildren(ids.associateWith { true as Any } + ("_init" to true))
                    rewarded = ids.toMutableSet()
                    friendsRef.addValueEventListener(l)
                }
            } else {
                rewarded = r.children.mapNotNull { it.key }.toMutableSet()
                friendsRef.addValueEventListener(l)
            }
        }
        stopFriendRewards = { friendsRef.removeEventListener(l) }
    }

    fun stopAutoSync(ctx: Context) {
        listener?.let { TownPrefs.prefs(ctx.applicationContext).unregisterOnSharedPreferenceChangeListener(it) }
        listener = null
        pending?.let(main::removeCallbacks)
        stopFriendRewards?.invoke(); stopFriendRewards = null
    }

    private fun schedule(ctx: Context) {
        pending?.let(main::removeCallbacks)
        pending = Runnable { pushNow(ctx) }.also { main.postDelayed(it, 1500) }
    }

    fun pushNow(ctx: Context) {
        val db = FirebaseHub.db(ctx) ?: return
        val uid = uid(ctx) ?: return
        val data = mapOf(
            "nick" to TownPrefs.nick(ctx),
            "animal" to TownPrefs.animal(ctx),
            "acc" to (TownPrefs.equipped(ctx) ?: ""),
            "coins" to TownPrefs.coins(ctx),
            "xp" to TownPrefs.xp(ctx),
            "owned" to TownPrefs.owned(ctx).associateWith { true },
            "updated" to ServerValue.TIMESTAMP
        )
        db.getReference("users/$uid").updateChildren(data).addOnFailureListener { Log.w(TAG, "push users failed", it) }
        pushPublic(ctx)
        flushPoints(ctx)
    }

    // ── Điểm chung (scores/{uid}) ──
    private var flushing = false

    /** Cộng phần điểm chưa đồng bộ vào scores/{uid}/total bằng transaction (an toàn khi nhiều máy cùng ghi). */
    fun flushPoints(ctx: Context) {
        val db = FirebaseHub.db(ctx) ?: return
        val uid = uid(ctx) ?: return
        if (flushing) return
        val delta = TownPrefs.pointsPending(ctx)
        flushing = true
        val name = TownPrefs.nick(ctx).take(40)
        val emoji = com.tqascend.becomeanimal.app.model.Animals.byId(TownPrefs.animal(ctx))?.emoji ?: "🦊"
        db.getReference("scores/$uid").runTransaction(object : Transaction.Handler {
            override fun doTransaction(d: MutableData): Transaction.Result {
                val total = (d.child("total").getValue(Long::class.java) ?: 0L) + delta
                d.child("total").value = total
                d.child("name").value = name
                d.child("avatarEmoji").value = emoji
                d.child("updatedAt").value = System.currentTimeMillis()
                return Transaction.success(d)
            }
            override fun onComplete(e: DatabaseError?, ok: Boolean, s: DataSnapshot?) {
                flushing = false
                if (e != null || !ok) { Log.w(TAG, "flush points failed", e?.toException()); return }
                val total = s?.child("total")?.getValue(Long::class.java)?.toInt() ?: return
                TownPrefs.pointsSynced(ctx, total, delta)
                if (TownPrefs.pointsPending(ctx) > 0) schedule(ctx.applicationContext)
            }
        })
    }

    /**
     * Đổi điểm lấy gói tắt quảng cáo: trừ total + cộng redeemed trong 1 transaction,
     * rồi gia hạn premium/{uid}/until và ghi lịch sử. Trả về hạn mới, hoặc ném lỗi nếu không đủ điểm / mất mạng.
     */
    suspend fun redeemNoAds(ctx: Context, pack: NoAds.Pack): Long {
        val db = FirebaseHub.db(ctx) ?: error("no db")
        val uid = uid(ctx) ?: error("not logged in")
        val ref = db.getReference("scores/$uid")
        // không chạy song song với flushPoints, kẻo phần điểm chờ bị cộng 2 lần
        while (flushing) kotlinx.coroutines.delay(100)
        flushing = true
        val pending = TownPrefs.pointsPending(ctx)
        var deducted = false
        val after = try { kotlinx.coroutines.suspendCancellableCoroutine<Int> { c ->
            ref.runTransaction(object : Transaction.Handler {
                override fun doTransaction(d: MutableData): Transaction.Result {
                    deducted = false
                    // lần chạy đầu Firebase đưa bộ đệm rỗng: trả về nguyên trạng để nó lấy dữ liệu thật trên server rồi chạy lại
                    if (d.value == null && pending == 0) return Transaction.success(d)
                    val total = (d.child("total").getValue(Long::class.java) ?: 0L) + pending
                    if (total < pack.cost) return Transaction.abort()
                    deducted = true
                    d.child("total").value = total - pack.cost
                    d.child("redeemed").value = (d.child("redeemed").getValue(Long::class.java) ?: 0L) + pack.cost
                    d.child("name").value = TownPrefs.nick(ctx).take(40)
                    d.child("updatedAt").value = System.currentTimeMillis()
                    return Transaction.success(d)
                }
                override fun onComplete(e: DatabaseError?, ok: Boolean, s: DataSnapshot?) {
                    when {
                        e != null -> c.resumeWith(Result.failure(e.toException()))
                        !ok || !deducted -> c.resumeWith(Result.failure(NotEnoughPoints()))
                        else -> c.resumeWith(Result.success(s?.child("total")?.getValue(Long::class.java)?.toInt() ?: 0))
                    }
                }
            })
        } } finally { flushing = false }
        TownPrefs.pointsSynced(ctx, after, pending)
        val now = System.currentTimeMillis()
        val cur = db.getReference("premium/$uid/until").once().getValue(Long::class.java) ?: 0L
        val start = maxOf(now, cur)
        val end = start + pack.days * 86_400_000L
        val hid = db.getReference("premium/$uid/history").push().key ?: now.toString()
        db.getReference("premium/$uid").updateChildren(mapOf(
            "until" to end,
            "updatedAt" to now,
            "history/$hid" to mapOf("pack" to pack.id, "cost" to pack.cost, "deviceTime" to now, "noAdsStart" to start, "noAdsEnd" to end)
        )).await()
        NoAds.set(ctx, end)
        return end
    }

    class NotEnoughPoints : Exception()

    private fun pushPublic(ctx: Context) {
        val db = FirebaseHub.db(ctx) ?: return
        val uid = uid(ctx) ?: return
        db.getReference("public/$uid").setValue(
            mapOf("n" to TownPrefs.nick(ctx), "a" to TownPrefs.animal(ctx), "c" to (TownPrefs.equipped(ctx) ?: ""), "xp" to TownPrefs.xp(ctx), "k" to uid.take(8).lowercase())
        ).addOnFailureListener { Log.w(TAG, "push public failed", it) }
    }

    private fun parsePublic(uid: String, s: com.google.firebase.database.DataSnapshot) = PublicPlayer(
        uid,
        s.child("n").getValue(String::class.java) ?: "?",
        s.child("a").getValue(String::class.java) ?: "fox",
        s.child("c").getValue(String::class.java)?.takeIf { it.isNotEmpty() },
        s.child("xp").getValue(Long::class.java)?.toInt() ?: 0
    )

    // ── Bảng xếp hạng ──
    suspend fun top(ctx: Context, n: Int = 50): List<PublicPlayer> {
        val db = FirebaseHub.db(ctx) ?: return emptyList()
        val s = db.getReference("public").orderByChild("xp").limitToLast(n).once()
        return s.children.mapNotNull { c -> c.key?.let { parsePublic(it, c) } }.sortedByDescending { it.xp }
    }

    // ── Bạn bè ──
    suspend fun friendIds(ctx: Context): Set<String> {
        val db = FirebaseHub.db(ctx) ?: return emptySet()
        val uid = uid(ctx) ?: return emptySet()
        return db.getReference("friends/$uid").once().children.mapNotNull { it.key }.toSet()
    }

    suspend fun friends(ctx: Context): List<Friend> {
        val db = FirebaseHub.db(ctx) ?: return emptyList()
        return friendIds(ctx).mapNotNull { fid ->
            val p = db.getReference("public/$fid").once()
            if (!p.exists()) return@mapNotNull null
            val st = db.getReference("status/$fid").once()
            Friend(parsePublic(fid, p), st.child("on").getValue(Boolean::class.java) == true, st.child("room").getValue(Long::class.java)?.toInt() ?: 0)
        }.sortedWith(compareByDescending<Friend> { it.online }.thenByDescending { it.p.xp })
    }

    suspend fun requests(ctx: Context): List<PublicPlayer> {
        val db = FirebaseHub.db(ctx) ?: return emptyList()
        val uid = uid(ctx) ?: return emptyList()
        return db.getReference("requests/$uid").once().children.mapNotNull { c ->
            c.key?.let { PublicPlayer(it, c.child("n").getValue(String::class.java) ?: "?", c.child("a").getValue(String::class.java) ?: "fox", null, 0) }
        }
    }

    suspend fun sendRequest(ctx: Context, to: String) {
        val db = FirebaseHub.db(ctx) ?: return
        val uid = uid(ctx) ?: return
        db.getReference("requests/$to/$uid").setValue(mapOf("n" to TownPrefs.nick(ctx), "a" to TownPrefs.animal(ctx), "t" to ServerValue.TIMESTAMP)).await()
    }

    suspend fun accept(ctx: Context, from: String) {
        val db = FirebaseHub.db(ctx) ?: return
        val uid = uid(ctx) ?: return
        db.getReference("friends/$from/$uid").setValue(true).await()   // được phép vì có lời mời requests/{me}/{from}
        db.getReference("friends/$uid/$from").setValue(true).await()
        db.getReference("requests/$uid/$from").removeValue().await()
    }

    suspend fun decline(ctx: Context, from: String) {
        val uid = uid(ctx) ?: return
        FirebaseHub.db(ctx)?.getReference("requests/$uid/$from")?.removeValue()?.await()
    }

    suspend fun unfriend(ctx: Context, fid: String) {
        val db = FirebaseHub.db(ctx) ?: return
        val uid = uid(ctx) ?: return
        db.getReference("friends/$uid/$fid").removeValue().await()
        runCatching { db.getReference("friends/$fid/$uid").removeValue().await() }
        runCatching { db.getReference("inbox/$uid/$fid").removeValue().await() }
    }

    /**
     * Nghe lời mời kết bạn MỚI gửi tới mình (bỏ qua những lời mời đã có lúc bắt đầu nghe).
     * Trả về hàm huỷ nghe.
     */
    fun listenNewRequests(ctx: Context, onRequest: (PublicPlayer) -> Unit): () -> Unit {
        val db = FirebaseHub.db(ctx) ?: return {}
        val me = uid(ctx) ?: return {}
        val ref = db.getReference("requests/$me")
        var stopped = false
        var l: com.google.firebase.database.ChildEventListener? = null
        ref.get().addOnCompleteListener { first ->
            if (stopped) return@addOnCompleteListener
            val old = first.result?.children?.mapNotNull { it.key }?.toMutableSet() ?: mutableSetOf()
            l = object : com.google.firebase.database.ChildEventListener {
                override fun onChildAdded(c: DataSnapshot, p: String?) {
                    val from = c.key ?: return
                    if (old.remove(from)) return   // có sẵn lúc bắt đầu nghe → bỏ qua lần này thôi
                    onRequest(PublicPlayer(from, c.child("n").getValue(String::class.java) ?: "?", c.child("a").getValue(String::class.java) ?: "fox", null, 0))
                }
                override fun onChildChanged(c: DataSnapshot, p: String?) = Unit
                override fun onChildRemoved(c: DataSnapshot) { c.key?.let { old.remove(it) } }
                override fun onChildMoved(c: DataSnapshot, p: String?) = Unit
                override fun onCancelled(e: DatabaseError) { Log.w(TAG, "requests cancelled: ${e.message}") }
            }.also { ref.addChildEventListener(it) }
        }
        return { stopped = true; l?.let { ref.removeEventListener(it) } }
    }

    /**
     * Theo dõi lời mời mình đã gửi cho [to]: khi bên kia đồng ý hoặc từ chối (lời mời bị xoá) thì gọi [onGone],
     * để nút "Đã gửi" trở lại và có thể gửi lại. Trả về hàm huỷ theo dõi.
     */
    fun watchOutgoing(ctx: Context, to: String, onGone: () -> Unit): () -> Unit {
        val db = FirebaseHub.db(ctx) ?: return {}
        val me = uid(ctx) ?: return {}
        val ref = db.getReference("requests/$to/$me")
        val l = object : com.google.firebase.database.ValueEventListener {
            override fun onDataChange(s: DataSnapshot) { if (!s.exists()) onGone() }
            override fun onCancelled(e: DatabaseError) { Log.w(TAG, "outgoing cancelled: ${e.message}"); onGone() }
        }
        ref.addValueEventListener(l)
        return { ref.removeEventListener(l) }
    }

    /** Nghe danh sách bạn của mình (để biết ngay khi bên kia đồng ý). Trả về hàm huỷ nghe. */
    fun listenFriendIds(ctx: Context, onChange: (Set<String>) -> Unit): () -> Unit {
        val db = FirebaseHub.db(ctx) ?: return {}
        val me = uid(ctx) ?: return {}
        val ref = db.getReference("friends/$me")
        val l = object : com.google.firebase.database.ValueEventListener {
            override fun onDataChange(s: DataSnapshot) { onChange(s.children.mapNotNull { it.key }.toSet()) }
            override fun onCancelled(e: DatabaseError) { Log.w(TAG, "friends cancelled: ${e.message}") }
        }
        ref.addValueEventListener(l)
        return { ref.removeEventListener(l) }
    }

    // ── Tìm bạn ──
    /** Mã kết bạn = 8 ký tự đầu của uid, viết HOA để dễ đọc; tìm không phân biệt hoa/thường (public/{uid}/k). */
    fun myCode(ctx: Context): String? = uid(ctx)?.take(8)?.uppercase()

    /** Tìm người chơi theo mã kết bạn (đủ 8 ký tự, không phân biệt hoa/thường). */
    suspend fun findByCode(ctx: Context, code: String): List<PublicPlayer> {
        val db = FirebaseHub.db(ctx) ?: return emptyList()
        val c = code.trim().lowercase()
        if (c.length != 8) return emptyList()
        val s = db.getReference("public").orderByChild("k").equalTo(c).limitToFirst(3).once()
        return s.children.mapNotNull { x -> x.key?.let { parsePublic(it, x) } }.filter { it.uid != uid(ctx) }
    }

    // ── Tin nhắn riêng (chỉ giữa 2 người đã là bạn) ──
    fun chatId(a: String, b: String) = if (a < b) "${a}_$b" else "${b}_$a"

    /** Gửi tin [text] (đã qua ChatFilter) cho bạn [fid]; cập nhật hộp thư của cả hai. */
    suspend fun sendDm(ctx: Context, fid: String, text: String) {
        val db = FirebaseHub.db(ctx) ?: return
        val me = uid(ctx) ?: return
        db.getReference("dms/${chatId(me, fid)}").push().setValue(mapOf("u" to me, "m" to text, "t" to ServerValue.TIMESTAMP)).await()
        db.getReference("inbox/$fid/$me").setValue(mapOf("m" to text, "t" to ServerValue.TIMESTAMP, "u" to me, "r" to false)).await()
        db.getReference("inbox/$me/$fid").setValue(mapOf("m" to text, "t" to ServerValue.TIMESTAMP, "u" to me, "r" to true)).await()
    }

    /** Nghe 50 tin gần nhất với bạn [fid]. Trả về hàm huỷ nghe. */
    fun listenDm(ctx: Context, fid: String, onMessage: (DmMessage) -> Unit): () -> Unit {
        val db = FirebaseHub.db(ctx) ?: return {}
        val me = uid(ctx) ?: return {}
        val q = db.getReference("dms/${chatId(me, fid)}").orderByChild("t").limitToLast(50)
        val l = object : com.google.firebase.database.ChildEventListener {
            override fun onChildAdded(s: DataSnapshot, p: String?) {
                val u = s.child("u").getValue(String::class.java) ?: return
                val m = s.child("m").getValue(String::class.java) ?: return
                onMessage(DmMessage(s.key ?: return, u, m, s.child("t").getValue(Long::class.java) ?: 0L))
            }
            override fun onChildChanged(s: DataSnapshot, p: String?) = Unit
            override fun onChildRemoved(s: DataSnapshot) = Unit
            override fun onChildMoved(s: DataSnapshot, p: String?) = Unit
            override fun onCancelled(e: DatabaseError) { Log.w(TAG, "dm cancelled: ${e.message}") }
        }
        q.addChildEventListener(l)
        return { q.removeEventListener(l) }
    }

    /** Nghe hộp thư của mình (tin cuối từng bạn). Trả về hàm huỷ nghe. */
    fun listenInbox(ctx: Context, onChange: (Map<String, InboxItem>) -> Unit): () -> Unit {
        val db = FirebaseHub.db(ctx) ?: return {}
        val me = uid(ctx) ?: return {}
        val ref = db.getReference("inbox/$me")
        val l = object : com.google.firebase.database.ValueEventListener {
            override fun onDataChange(s: DataSnapshot) {
                onChange(s.children.mapNotNull { c ->
                    val fid = c.key ?: return@mapNotNull null
                    fid to InboxItem(
                        fid, c.child("m").getValue(String::class.java).orEmpty(), c.child("t").getValue(Long::class.java) ?: 0L,
                        c.child("u").getValue(String::class.java).orEmpty(), c.child("r").getValue(Boolean::class.java) != false
                    )
                }.toMap())
            }
            override fun onCancelled(e: DatabaseError) { Log.w(TAG, "inbox cancelled: ${e.message}") }
        }
        ref.addValueEventListener(l)
        return { ref.removeEventListener(l) }
    }

    /** Đánh dấu đã đọc cuộc trò chuyện với [fid]. */
    fun markRead(ctx: Context, fid: String) {
        val db = FirebaseHub.db(ctx) ?: return
        val me = uid(ctx) ?: return
        // chưa có cuộc trò chuyện thì rules từ chối (thiếu m/t/u) — vô hại
        db.getReference("inbox/$me/$fid/r").setValue(true)
    }

    /** Xoá toàn bộ dữ liệu của tài khoản (trước khi xoá tài khoản). */
    suspend fun deleteAll(ctx: Context) {
        val db = FirebaseHub.db(ctx) ?: return
        val uid = uid(ctx) ?: return
        stopAutoSync(ctx)
        for (fid in runCatching { friendIds(ctx) }.getOrDefault(emptySet())) {
            runCatching { db.getReference("friends/$fid/$uid").removeValue().await() }
            runCatching { db.getReference("dms/${chatId(uid, fid)}").removeValue().await() }
            runCatching { db.getReference("inbox/$fid/$uid").removeValue().await() }
        }
        for (path in listOf("inbox/$uid", "friends/$uid", "requests/$uid", "public/$uid", "status/$uid", "scores/$uid", "premium/$uid", "users/$uid")) runCatching { db.getReference(path).removeValue().await() }
    }
}
