package com.tqascend.becomeanimal.app.ui.town

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import com.google.firebase.database.ChildEventListener
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.Query
import com.google.firebase.database.ServerValue
import com.google.firebase.database.ValueEventListener
import com.tqascend.becomeanimal.app.data.FirebaseHub
import com.tqascend.becomeanimal.app.data.await
import com.tqascend.becomeanimal.app.data.once
import com.tqascend.becomeanimal.app.model.Animals
import com.tqascend.becomeanimal.app.model.Town
import kotlin.math.abs

enum class OnlineStatus { IDLE, CONNECTING, ONLINE, NOT_CONFIGURED, ERROR }

/** Người chơi khác trong cùng phòng. [entity] để vẽ như mọi nhân vật; [target] là vị trí mới nhất nhận từ server. */
class RemotePlayer(val uid: String, val entity: Entity) {
    var name by mutableStateOf("")
    var accessoryId by mutableStateOf<String?>(null)
    var level by mutableStateOf(1)
    var target: Offset = entity.pos
}

/**
 * Thị trấn online qua Firebase Realtime Database.
 *
 * town/rooms/{1..ROOMS}/players/{uid} = {n, a, c, x, y, l, w, t}   (onDisconnect tự xoá)
 * town/rooms/{room}/chat/{push}       = {u, m, t}                   (tự xoá sau 15 giây)
 *
 * Chỉ gửi biệt danh + con vật + cấp độ + vị trí: không có email hay thông tin cá nhân.
 * Cần đăng nhập (Account). Build -PfirebaseEmulator=true để test với Firebase Emulator (xem README).
 */
class TownOnline(private val ctx: Context) {
    var status by mutableStateOf(OnlineStatus.IDLE)
        private set
    var room by mutableStateOf(0)
        private set
    /** Lý do lỗi gần nhất (vd "Permission denied") để hiện cho người dùng thay vì chỉ ghi log. */
    var lastError by mutableStateOf<String?>(null)
        private set
    val others = mutableStateMapOf<String, RemotePlayer>()
    /** Có tin chat mới của người khác (uid, nội dung gốc chưa lọc). */
    var onChat: (String, String) -> Unit = { _, _ -> }

    private var uid: String? = null
    private var roomRef: DatabaseReference? = null
    private var myRef: DatabaseReference? = null
    private var me: Map<String, Any?> = emptyMap()
    private val subs = mutableListOf<Pair<Query, Any>>()
    private var joinedAt = 0L
    private var lastSent = 0L
    private var lastBeat = 0L
    private var lastPos = Offset(-1f, -1f)
    private var lastWalk = false
    private var lastLeft = false
    private val main = Handler(Looper.getMainLooper())

    companion object {
        private const val TAG = "TownOnline"
        const val ROOMS = 20
        const val MAX_PER_ROOM = 16
        private const val STALE_MS = 90_000L
        private const val CHAT_TTL_MS = 15_000L
    }

    /** Vào thị trấn bằng tài khoản đã đăng nhập. [preferRoom]: phòng của bạn bè muốn tới (nếu còn chỗ). */
    suspend fun join(name: String, animal: String, accessory: String?, level: Int, pos: Offset, preferRoom: Int? = null) {
        if (status == OnlineStatus.CONNECTING || status == OnlineStatus.ONLINE) return
        status = OnlineStatus.CONNECTING
        val db = FirebaseHub.db(ctx)
        val user = FirebaseHub.auth(ctx)?.currentUser
        if (db == null) { status = OnlineStatus.NOT_CONFIGURED; return }
        if (user == null) { status = OnlineStatus.ERROR; return }
        try {
            uid = user.uid
            serverOffset = runCatching {
                db.getReference(".info/serverTimeOffset").once().getValue(Double::class.java)?.toLong()
            }.getOrNull() ?: 0L
            Log.d(TAG, "server time offset ${serverOffset}ms")

            // phòng của bạn bè (nếu còn chỗ), không thì phòng đầu tiên còn chỗ (bỏ qua người chơi "ma" đã mất kết nối lâu)
            var chosen = 1
            val order = listOfNotNull(preferRoom?.takeIf { it in 1..ROOMS }) + (1..ROOMS).filter { it != preferRoom }
            for (r in order) {
                val snap = db.getReference("town/rooms/$r/players").once()
                val alive = snap.children.count { it.key != uid && fresh(it) }
                if (alive < MAX_PER_ROOM) { chosen = r; break }
            }
            room = chosen
            val rr = db.getReference("town/rooms/$chosen")
            roomRef = rr
            myRef = rr.child("players").child(user.uid)
            me = mapOf("n" to name.take(24), "a" to animal, "c" to (accessory ?: ""), "v" to level, "x" to pos.x.toInt(), "y" to pos.y.toInt(), "l" to false, "w" to false)
            joinedAt = System.currentTimeMillis()
            writeMe()
            listen(rr)
            lastError = null
            status = OnlineStatus.ONLINE
            Log.d(TAG, "joined room $chosen as ${user.uid}")
        } catch (e: kotlinx.coroutines.CancellationException) {
            status = OnlineStatus.IDLE   // màn hình đóng giữa chừng: lần sau vào lại từ đầu
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "join failed", e)
            lastError = e.message
            status = OnlineStatus.ERROR
        }
    }

    private suspend fun writeMe() {
        val ref = myRef ?: return
        ref.onDisconnect().removeValue().await()
        ref.setValue(me + ("t" to ServerValue.TIMESTAMP)).await()
        writeStatus(true)
    }

    /** status/{uid}: cho bạn bè biết mình đang online ở phòng nào; mất kết nối thì tự chuyển offline. */
    private fun writeStatus(on: Boolean) {
        val u = uid ?: return
        val ref = roomRef?.database?.getReference("status/$u") ?: return
        if (on) {
            ref.onDisconnect().setValue(mapOf("on" to false, "room" to 0, "t" to ServerValue.TIMESTAMP))
            ref.setValue(mapOf("on" to true, "room" to room, "t" to ServerValue.TIMESTAMP))
        } else ref.setValue(mapOf("on" to false, "room" to 0, "t" to ServerValue.TIMESTAMP))
    }

    /** Lệch giữa đồng hồ máy và server Firebase (máy chỉnh sai giờ vẫn thấy đúng người đang online). */
    private var serverOffset = 0L
    private fun serverNow() = System.currentTimeMillis() + serverOffset

    private fun fresh(s: DataSnapshot): Boolean {
        val t = s.child("t").getValue(Long::class.java) ?: return false
        return abs(serverNow() - t) < STALE_MS
    }

    private fun listen(rr: DatabaseReference) {
        val players = rr.child("players")
        val pl = object : ChildEventListener {
            override fun onChildAdded(s: DataSnapshot, p: String?) = upsert(s)
            override fun onChildChanged(s: DataSnapshot, p: String?) = upsert(s)
            override fun onChildRemoved(s: DataSnapshot) { s.key?.let { others.remove(it) } }
            override fun onChildMoved(s: DataSnapshot, p: String?) = Unit
            // bị từ chối đọc danh sách người chơi (rules) → báo lỗi thay vì âm thầm chỉ thấy mỗi mình
            override fun onCancelled(e: DatabaseError) { Log.w(TAG, "players cancelled: ${e.message}"); lastError = e.message; status = OnlineStatus.ERROR }
        }
        players.addChildEventListener(pl)
        subs += players to pl

        val chat = rr.child("chat").orderByChild("t").limitToLast(20)
        val cl = object : ChildEventListener {
            override fun onChildAdded(s: DataSnapshot, p: String?) {
                val u = s.child("u").getValue(String::class.java) ?: return
                val m = s.child("m").getValue(String::class.java) ?: return
                val t = s.child("t").getValue(Long::class.java) ?: return
                if (u == uid || t < joinedAt - 3000) return   // tin của mình / tin cũ trước khi vào
                onChat(u, m)
            }
            override fun onChildChanged(s: DataSnapshot, p: String?) = Unit
            override fun onChildRemoved(s: DataSnapshot) = Unit
            override fun onChildMoved(s: DataSnapshot, p: String?) = Unit
            override fun onCancelled(e: DatabaseError) { Log.w(TAG, "chat cancelled: ${e.message}") }
        }
        chat.addChildEventListener(cl)
        subs += chat to cl

        // mất kết nối rồi có lại: server đã xoá node của mình (onDisconnect) nên ghi lại
        val connected = rr.database.getReference(".info/connected")
        var wasConnected = true
        val cv = object : ValueEventListener {
            override fun onDataChange(s: DataSnapshot) {
                val on = s.getValue(Boolean::class.java) == true
                if (on && !wasConnected && myRef != null) {
                    myRef?.onDisconnect()?.removeValue()
                    myRef?.setValue(me + ("t" to ServerValue.TIMESTAMP))
                    writeStatus(true)
                }
                if (myRef != null && status != OnlineStatus.ERROR) status = if (on) OnlineStatus.ONLINE else OnlineStatus.CONNECTING
                wasConnected = on
            }
            override fun onCancelled(e: DatabaseError) = Unit
        }
        connected.addValueEventListener(cv)
        subs += connected to cv
    }

    private fun upsert(s: DataSnapshot) {
        val id = s.key ?: return
        if (id == uid || !fresh(s)) return
        val x = (s.child("x").getValue(Double::class.java) ?: return).toFloat().coerceIn(0f, Town.W)
        val y = (s.child("y").getValue(Double::class.java) ?: return).toFloat().coerceIn(0f, Town.H)
        val emoji = Animals.byId(s.child("a").getValue(String::class.java))?.emoji ?: "🐾"
        val rp = others[id] ?: RemotePlayer(id, Entity("p_$id", emoji, Offset(x, y))).also { others[id] = it }
        rp.entity.emoji = emoji
        rp.name = s.child("n").getValue(String::class.java).orEmpty().take(24)
        rp.level = s.child("v").getValue(Long::class.java)?.toInt() ?: 1
        rp.accessoryId = s.child("c").getValue(String::class.java)?.takeIf { it.isNotEmpty() }
        rp.target = Offset(x, y)
        rp.entity.facingLeft = s.child("l").getValue(Boolean::class.java) == true
        rp.entity.walking = s.child("w").getValue(Boolean::class.java) == true
    }

    /** Gửi vị trí: tối đa ~6 lần/giây, chỉ khi có thay đổi; 15 giây gửi nhịp một lần để không bị coi là "ma". */
    fun sendPosition(p: Offset, left: Boolean, walking: Boolean, now: Long) {
        val ref = myRef ?: return
        if (status != OnlineStatus.ONLINE) return
        val moved = (p - lastPos).getDistance() > 2f || left != lastLeft || walking != lastWalk
        if (!(moved && now - lastSent > 160) && now - lastBeat < 15_000) return
        lastSent = now; lastBeat = now; lastPos = p; lastLeft = left; lastWalk = walking
        val upd = mapOf("x" to p.x.toInt(), "y" to p.y.toInt(), "l" to left, "w" to walking, "t" to ServerValue.TIMESTAMP)
        me = me + upd.filterKeys { it != "t" }
        ref.updateChildren(upd)
    }

    fun updateLook(animal: String, accessory: String?, level: Int) {
        me = me + mapOf("a" to animal, "c" to (accessory ?: ""), "v" to level)
        myRef?.updateChildren(mapOf("a" to animal, "c" to (accessory ?: ""), "v" to level, "t" to ServerValue.TIMESTAMP))
    }

    /** Sang phòng khác (ví dụ tới phòng của bạn bè). */
    suspend fun switchRoom(r: Int, name: String, animal: String, accessory: String?, level: Int, pos: Offset) {
        if (r == room) return
        leave()
        join(name, animal, accessory, level, pos, preferRoom = r)
    }

    val myUid: String? get() = uid

    /** [text] đã qua ChatFilter. Tin tự xoá sau 15 giây (hoặc khi mất kết nối). */
    fun sendChat(text: String) {
        val rr = roomRef ?: return
        val u = uid ?: return
        if (status != OnlineStatus.ONLINE) return
        val ref = rr.child("chat").push()
        ref.onDisconnect().removeValue()
        ref.setValue(mapOf("u" to u, "m" to text, "t" to ServerValue.TIMESTAMP))
        main.postDelayed({ ref.removeValue() }, CHAT_TTL_MS)
    }

    /** Có mạng lại: ép Firebase nối lại ngay thay vì chờ hết thời gian giãn cách. */
    fun reconnectNow() {
        val db = roomRef?.database ?: return
        db.goOffline()
        db.goOnline()
    }

    fun leave() {
        subs.forEach { (q, l) ->
            when (l) {
                is ChildEventListener -> q.removeEventListener(l)
                is ValueEventListener -> q.removeEventListener(l)
            }
        }
        subs.clear()
        writeStatus(false)
        myRef?.onDisconnect()?.cancel()
        myRef?.removeValue()
        myRef = null
        roomRef = null
        others.clear()
        status = OnlineStatus.IDLE
    }
}

