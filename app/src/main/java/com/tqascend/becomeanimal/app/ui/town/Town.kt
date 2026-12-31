package com.tqascend.becomeanimal.app.ui.town

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tqascend.becomeanimal.app.R
import com.tqascend.becomeanimal.app.model.Accessories
import com.tqascend.becomeanimal.app.model.Accessory
import com.tqascend.becomeanimal.app.model.Animals
import com.tqascend.becomeanimal.app.model.QuestType
import com.tqascend.becomeanimal.app.model.Quests
import com.tqascend.becomeanimal.app.model.QuickChat
import com.tqascend.becomeanimal.app.model.Slot
import com.tqascend.becomeanimal.app.model.SpotType
import com.tqascend.becomeanimal.app.model.Town
import com.tqascend.becomeanimal.app.ui.common.AppBarButton
import com.tqascend.becomeanimal.app.util.Analytics
import com.tqascend.becomeanimal.app.util.TownPrefs
import com.tqascend.becomeanimal.app.util.ChatFilter
import com.tqascend.becomeanimal.app.util.Levels
import com.tqascend.becomeanimal.app.data.Cloud
import com.tqascend.becomeanimal.app.util.Rewards
import com.tqascend.becomeanimal.app.data.PublicPlayer
import com.tqascend.becomeanimal.app.util.Net
import com.tqascend.becomeanimal.app.util.rememberOnline
import com.tqascend.becomeanimal.app.ui.common.NoNetworkOverlay
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.input.ImeAction
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class Panel { NONE, CHAT, FISHING, ORCHARD, SHOP, HOUSE, QUESTS, LEADERBOARD, FRIENDS }

/** Xu nhận được khi xem quảng cáo có thưởng ở cửa hàng. */
const val FREE_COINS = 30

/**
 * Thị trấn thú: đi lại bằng joystick, nói chuyện bằng bong bóng chat trên đầu,
 * câu cá, hái quả kiếm xu, mua đồ đội lên đầu, làm nhiệm vụ hằng ngày. Chơi offline.
 */
@Composable
fun TownScreen(
    onExit: () -> Unit,
    showInter: (() -> Unit) -> Unit = { it() },
    showReward: (onOk: () -> Unit, onFail: () -> Unit) -> Unit = { _, fail -> fail() },
    banner: @Composable () -> Unit = {}
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val state = remember { TownState(Animals.byId(TownPrefs.animal(ctx))?.emoji ?: "🦊") }
    var coins by remember { mutableIntStateOf(TownPrefs.coins(ctx)) }
    var equipped by remember { mutableStateOf(Accessories.byId(TownPrefs.equipped(ctx))) }
    var panel by remember { mutableStateOf(Panel.NONE) }
    var time by remember { mutableFloatStateOf(0f) }
    val ambient = Town.ambient.map { stringResource(it) }
    val npcNames = Town.npcs.associate { it.id to stringResource(it.nameRes) }
    val npcLines = Town.npcs.associate { n -> n.id to n.lines.map { stringResource(it) } }
    /** Câu tiếp theo của bạn thú: chào hỏi trước, rồi lần lượt các lời hướng dẫn. */
    fun nextLine(e: Entity): String {
        val l = npcLines[e.id].orEmpty()
        if (l.isEmpty()) return "👋"
        return l[e.lineIdx % l.size].also { e.lineIdx++ }
    }
    val phrases = QuickChat.phrases.map { stringResource(it) }
    val replies = QuickChat.replies.map { stringResource(it) }
    val friendlyMsg = stringResource(R.string.chat_blocked)

    // ── online ──
    val isNet by rememberOnline()
    val online = remember { TownOnline(ctx.applicationContext) }
    var muted by remember { mutableStateOf(TownPrefs.muted(ctx)) }
    var picked by remember { mutableStateOf<RemotePlayer?>(null) }
    var xp by remember { mutableIntStateOf(TownPrefs.xp(ctx)) }
    var levelUp by remember { mutableStateOf<Int?>(null) }
    var friendIds by remember { mutableStateOf(emptySet<String>()) }
    var sentRequests by remember { mutableStateOf(emptySet<String>()) }
    /** Đang theo dõi lời mời đã gửi (uid → huỷ theo dõi). */
    val outgoingWatch = remember { mutableMapOf<String, () -> Unit>() }
    DisposableEffect(Unit) { onDispose { outgoingWatch.values.forEach { it() }; outgoingWatch.clear() } }
    var requestCount by remember { mutableIntStateOf(0) }
    /** Những người đang chờ mình đồng ý kết bạn. */
    var pendingFrom by remember { mutableStateOf(emptySet<String>()) }
    fun look() = online.updateLook(TownPrefs.animal(ctx), TownPrefs.equipped(ctx), Levels.of(TownPrefs.xp(ctx)))
    /** Cộng XP; lên cấp thì hiện chúc mừng và cập nhật cấp trên đầu cho người khác thấy. */
    fun gainXp(n: Int) {
        if (n <= 0) return
        val up = TownPrefs.addXp(ctx, n)
        xp = TownPrefs.xp(ctx)
        if (up) { levelUp = Levels.of(xp); look(); Analytics.log("town_level_up", levelUp.toString()) }
    }
    LaunchedEffect(Unit) {
        runCatching { friendIds = Cloud.friendIds(ctx) }
        runCatching { Cloud.requests(ctx).let { r -> requestCount = r.size; pendingFrom = r.map { it.uid }.toSet() } }
    }
    // ── kết bạn trực tiếp trong thị trấn ──
    /** Lời mời mới nhận được khi đang chơi: hiện hộp thoại xác nhận lần lượt. */
    val incoming = remember { mutableStateListOf<PublicPlayer>() }
    DisposableEffect(Unit) {
        val stopReq = Cloud.listenNewRequests(ctx) { p ->
            if (incoming.none { it.uid == p.uid } && p.uid !in friendIds) { incoming += p; requestCount++; pendingFrom = pendingFrom + p.uid }
        }
        var first = true
        val stopFr = Cloud.listenFriendIds(ctx) { ids ->
            // bên kia vừa đồng ý lời mời mình gửi → chúc mừng
            if (!first) (ids - friendIds).filter { it in sentRequests }.forEach { id ->
                val name = online.others[id]?.name?.takeIf { it.isNotEmpty() } ?: "?"
                Toast.makeText(ctx, ctx.getString(R.string.town_fr_accepted, name), Toast.LENGTH_LONG).show()
                online.others[id]?.entity?.say("🤝", System.currentTimeMillis(), 4000)
                Analytics.log("town_friend_accepted_by_other")
            }
            first = false
            friendIds = ids
            sentRequests = sentRequests - ids
        }
        onDispose { stopReq(); stopFr() }
    }
    fun acceptFrom(uid: String, nick: String) {
        if (!Net.isOnline(ctx)) { Toast.makeText(ctx, ctx.getString(R.string.acc_err_network), Toast.LENGTH_SHORT).show(); return }
        incoming.removeAll { it.uid == uid }
        scope.launch {
            runCatching { Cloud.accept(ctx, uid) }
                .onSuccess {
                    friendIds = friendIds + uid; pendingFrom = pendingFrom - uid
                    requestCount = (requestCount - 1).coerceAtLeast(0)
                    Toast.makeText(ctx, ctx.getString(R.string.town_fr_now, nick), Toast.LENGTH_LONG).show()
                    state.player.say("🤝", System.currentTimeMillis(), 4000)
                    Analytics.log("town_friend_accept")
                }
                .onFailure { Toast.makeText(ctx, ctx.getString(R.string.acc_err_generic), Toast.LENGTH_SHORT).show() }
        }
    }
    fun addFriend(rp: RemotePlayer) {
        if (rp.uid in friendIds || rp.uid in sentRequests) return
        // người này đã mời mình rồi → bấm là đồng ý luôn, không gửi lời mời ngược lại
        if (rp.uid in pendingFrom) { acceptFrom(rp.uid, rp.name); return }
        if (!Net.isOnline(ctx)) { Toast.makeText(ctx, ctx.getString(R.string.acc_err_network), Toast.LENGTH_SHORT).show(); return }
        scope.launch {
            runCatching { Cloud.sendRequest(ctx, rp.uid) }
                .onSuccess {
                    sentRequests = sentRequests + rp.uid
                    // bên kia từ chối (lời mời bị xoá) → nút trở lại "Kết bạn" để gửi lại được
                    outgoingWatch.remove(rp.uid)?.invoke()
                    outgoingWatch[rp.uid] = Cloud.watchOutgoing(ctx, rp.uid) {
                        sentRequests = sentRequests - rp.uid
                        outgoingWatch.remove(rp.uid)?.invoke()
                    }
                    state.player.say("🤝 " + ctx.getString(R.string.town_fr_bubble), System.currentTimeMillis(), 4000)
                    Analytics.log("friend_request")
                    Toast.makeText(ctx, ctx.getString(R.string.friends_sent), Toast.LENGTH_SHORT).show()
                }
                .onFailure { Toast.makeText(ctx, ctx.getString(R.string.acc_err_generic), Toast.LENGTH_SHORT).show() }
        }
    }
    var retry by remember { mutableIntStateOf(0) }
    LaunchedEffect(isNet, retry) {
        if (isNet && online.status == OnlineStatus.CONNECTING) online.reconnectNow()
        if (isNet) online.join(TownPrefs.nick(ctx), TownPrefs.animal(ctx), TownPrefs.equipped(ctx), Levels.of(TownPrefs.xp(ctx)), state.player.pos)
    }
    DisposableEffect(Unit) { onDispose { online.leave() } }
    online.onChat = { uid, raw ->
        val text = ChatFilter.clean(raw)
        val rp = online.others[uid]
        if (text != null && rp != null && uid !in muted) rp.entity.say(text, System.currentTimeMillis(), 8000)
    }

    fun refreshCoins() { coins = TownPrefs.coins(ctx) }

    /** Cộng tiến độ nhiệm vụ, báo khi vừa đạt mục tiêu. */
    fun progress(t: QuestType, n: Int = 1) {
        val q = Quests.daily.first { it.type == t }
        val before = TownPrefs.progress(ctx, t)
        TownPrefs.addProgress(ctx, t, n)
        if (before < q.goal && before + n >= q.goal) Toast.makeText(ctx, ctx.getString(R.string.quest_done_toast), Toast.LENGTH_SHORT).show()
    }

    BackHandler { if (panel != Panel.NONE) panel = Panel.NONE else onExit() }

    // vòng lặp game: chỉ chạy khi đang ở bản đồ
    LaunchedEffect(panel, isNet) {
        if (!isNet) { state.joystick = Offset.Zero; return@LaunchedEffect }
        if (panel != Panel.NONE && panel != Panel.CHAT) return@LaunchedEffect
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(0.05f)
                last = now
                time += dt
                val ms = System.currentTimeMillis()
                state.step(dt, ms, { ambient.random() }) { e -> nextLine(e) }
                // người chơi khác: trượt mượt tới vị trí mới nhất, xa quá thì nhảy luôn
                for (rp in online.others.values) {
                    val e = rp.entity
                    val d = rp.target - e.pos
                    val dist = d.getDistance()
                    e.pos = when {
                        dist > 300f -> rp.target
                        dist > 0.5f -> e.pos + d / dist * minOf(dist, maxOf(TownState.PLAYER_SPEED * 1.2f, dist * 6f) * dt)
                        else -> rp.target
                    }
                    if (e.bubble != null && ms > e.bubbleUntil) e.bubble = null
                }
                online.sendPosition(state.player.pos, state.player.facingLeft, state.player.walking, ms)
            }
        }
    }

    fun talkTo(e: Entity) {
        val now = System.currentTimeMillis()
        e.facingLeft = state.player.pos.x < e.pos.x
        e.say(nextLine(e), now, 6000)
        if (now - e.lastTalk > 8000) { progress(QuestType.TALK); gainXp(Levels.TALK) }
        e.lastTalk = now
        Analytics.log("town_talk_${e.id}")
    }

    fun sendChat(raw: String, reply: () -> String) {
        val now = System.currentTimeMillis()
        val text = ChatFilter.clean(raw)
        if (text == null) { Toast.makeText(ctx, friendlyMsg, Toast.LENGTH_SHORT).show(); return }
        if (text != raw.trim()) Toast.makeText(ctx, friendlyMsg, Toast.LENGTH_SHORT).show()
        state.player.say(text, now, 8000)
        online.sendChat(text)
        if (TownPrefs.progress(ctx, QuestType.CHAT) < 20) gainXp(Levels.CHAT)   // giới hạn XP chat mỗi ngày, tránh spam
        progress(QuestType.CHAT)
        panel = Panel.NONE
        val listener = state.npcsInEarshot().firstOrNull() ?: return
        scope.launch {
            delay(900)
            listener.facingLeft = state.player.pos.x < listener.pos.x
            listener.say(reply(), System.currentTimeMillis(), 6000)
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF7CB342))) {
        val screenW = maxWidth.value
        val screenH = maxHeight.value
        val density = LocalDensity.current.density
        fun cam(): Offset {
            val p = state.player.pos
            val cx = if (Town.W <= screenW) (Town.W - screenW) / 2f else (p.x - screenW / 2f).coerceIn(0f, Town.W - screenW)
            val cy = if (Town.H <= screenH) (Town.H - screenH) / 2f else (p.y - screenH * 0.55f).coerceIn(0f, Town.H - screenH)
            return Offset(cx, cy)
        }

        Canvas(Modifier.fillMaxSize()) {
            val c = cam()
            scale(density, density, pivot = Offset.Zero) {
                translate(-c.x, -c.y) { drawTown(time) }
            }
        }

        // nhân vật, sắp theo chiều sâu (ai ở dưới thì vẽ sau)
        val remotes = online.others.values.toList()
        val byEntity = remotes.associateBy { it.entity }
        val all = state.npcs + remotes.map { it.entity } + state.player
        all.sortedBy { it.pos.y }.forEach { e ->
            key(e.id) {
                val rp = byEntity[e]
                EntityView(
                    e,
                    name = when {
                        e === state.player -> stringResource(R.string.town_you)
                        rp != null -> rp.name + if (rp.uid in muted) " 🔇" else ""
                        else -> npcNames[e.id].orEmpty()
                    },
                    isPlayer = e === state.player,
                    isOnline = rp != null,
                    level = when { e === state.player -> Levels.of(xp); rp != null -> rp.level; else -> null },
                    accessory = when {
                        e === state.player -> equipped
                        rp != null -> Accessories.byId(rp.accessoryId)
                        else -> null
                    },
                    onTap = if (rp != null) ({ picked = rp }) else null,
                    modifier = Modifier.layout { m, cons ->
                        val p = m.measure(cons.copy(minWidth = 0, minHeight = 0))
                        layout(p.width, p.height) {
                            val c = cam()
                            p.place(((e.pos.x - c.x) * density).roundToInt() - p.width / 2, ((e.pos.y - c.y) * density).roundToInt() - p.height)
                        }
                    }
                )
            }
        }

        // ── HUD: banner trên cùng, dưới là thanh xu và nút ──
        Column(Modifier.fillMaxWidth().statusBarsPadding()) {
        banner()
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppBarButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onExit)
            Spacer(Modifier.width(10.dp))
            Text(
                "🪙 $coins", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF5D4037),
                modifier = Modifier.shadow(3.dp, RoundedCornerShape(20.dp)).background(Color(0xFFFFF8E1), RoundedCornerShape(20.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            )
            Spacer(Modifier.width(8.dp))
            LevelChip(xp)
            Spacer(Modifier.width(8.dp))
            OnlinePill(online.status, online.others.size + 1, online.room, online.lastError) { retry++ }
        }
        // cột nút bên phải
        Column(
            Modifier.align(Alignment.End).padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HudButton("📋") { panel = Panel.QUESTS }
            HudButton("🏡") { panel = Panel.HOUSE }
            HudButton("🏆") { panel = Panel.LEADERBOARD }
            Box {
                HudButton("👫") { panel = Panel.FRIENDS }
                if (requestCount > 0) Text(
                    "$requestCount", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White,
                    modifier = Modifier.align(Alignment.TopEnd).background(Color(0xFFE53935), CircleShape).padding(horizontal = 6.dp, vertical = 1.dp)
                )
            }
        }
        }

        Joystick(Modifier.align(Alignment.BottomStart).navigationBarsPadding().padding(start = 24.dp, bottom = 28.dp)) { state.joystick = it }

        val target by remember { derivedStateOf { state.nearest() } }
        Column(
            Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 20.dp, bottom = 28.dp),
            horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // đứng gần người chơi khác (chưa là bạn) → hiện nút Kết bạn
            val nearby by remember {
                derivedStateOf {
                    online.others.values.map { it to (it.entity.pos - state.player.pos).getDistance() }
                        .filter { it.second < TownState.REACH * 1.5f }.minByOrNull { it.second }?.first
                }
            }
            nearby?.let { rp ->
                when {
                    rp.uid in friendIds -> Unit
                    rp.uid in sentRequests -> RoundAction("💌", stringResource(R.string.town_fr_sent), Color(0xFFBDBDBD), 64.dp) {
                        Toast.makeText(ctx, ctx.getString(R.string.friends_sent_short), Toast.LENGTH_SHORT).show()
                    }
                    rp.uid in pendingFrom -> RoundAction("🤝", stringResource(R.string.fr_accept) + " " + rp.name, Color(0xFF7C4DFF), 72.dp) { addFriend(rp) }
                    else -> RoundAction("🤝", stringResource(R.string.town_fr_add, rp.name), Color(0xFF26A69A), 72.dp) { addFriend(rp) }
                }
            }
            RoundAction("💬", stringResource(R.string.town_chat), Color(0xFF7C4DFF), 64.dp) { panel = if (panel == Panel.CHAT) Panel.NONE else Panel.CHAT }
            when (val t = target) {
                is Target.AtNpc -> RoundAction("👋", stringResource(R.string.act_talk, npcNames[t.entity.id].orEmpty()), Color(0xFFEC407A), 84.dp) { talkTo(t.entity) }
                is Target.AtSpot -> RoundAction(t.spot.emoji, stringResource(t.spot.actionRes), Color(0xFFFFA726), 84.dp) {
                    Analytics.log("town_spot_${t.spot.type.name.lowercase()}")
                    val next = when (t.spot.type) {
                        SpotType.FISHING -> Panel.FISHING
                        SpotType.ORCHARD -> Panel.ORCHARD
                        SpotType.SHOP -> Panel.SHOP
                        SpotType.HOUSE -> Panel.HOUSE
                        SpotType.BOARD -> Panel.QUESTS
                    }
                    // inter trước khi vào mini-game / cửa hàng (Adsmod tự giới hạn tần suất)
                    if (next == Panel.FISHING || next == Panel.ORCHARD || next == Panel.SHOP) showInter { panel = next } else panel = next
                }
                null -> Spacer(Modifier.size(84.dp))
            }
        }

        if (panel == Panel.CHAT) ChatPanel(
            phrases,
            onType = { t -> sendChat(t) { QuickChat.emojiReplies.random() } },
            onPhrase = { i -> sendChat(phrases[i]) { replies[i] } },
            onEmoji = { e -> sendChat(e) { QuickChat.emojiReplies.random() } },
            onClose = { panel = Panel.NONE },
            modifier = Modifier.align(Alignment.BottomCenter)
        )

        when (panel) {
            Panel.FISHING -> FishingGame(onCatch = { c ->
                TownPrefs.addCoins(ctx, c.coins); refreshCoins()
                if (c.emoji != "👢") {
                    progress(QuestType.FISH); gainXp(Levels.FISH)
                    Rewards.give(ctx, Rewards.Kind.FISH).let { g -> if (g > 0) state.player.say("+$g 💎", System.currentTimeMillis(), 3000) }
                } else gainXp(1)
            }, onClose = { panel = Panel.NONE })
            Panel.ORCHARD -> FruitGame(onFinish = { score ->
                TownPrefs.addCoins(ctx, score); refreshCoins()
                if (score > 0) {
                    progress(QuestType.FRUIT, score); gainXp(score)
                    Rewards.give(ctx, Rewards.Kind.FRUIT).let { g -> if (g > 0) state.player.say("+$g 💎 · +$score XP", System.currentTimeMillis(), 4000) }
                }
            }, onDouble = { score, done ->
                showReward({
                    TownPrefs.addCoins(ctx, score); refreshCoins(); done()
                    Analytics.log("town_reward_double")
                    Toast.makeText(ctx, ctx.getString(R.string.reward_got, score), Toast.LENGTH_SHORT).show()
                }, { Toast.makeText(ctx, ctx.getString(R.string.reward_fail), Toast.LENGTH_SHORT).show() })
            }, onClose = { panel = Panel.NONE })
            Panel.SHOP -> ShopPanel(coins, Levels.of(xp), onChanged = {
                refreshCoins(); equipped = Accessories.byId(TownPrefs.equipped(ctx))
                look()
            }, onBought = { gainXp(Levels.BUY) }, onFreeCoins = {
                showReward({
                    TownPrefs.addCoins(ctx, FREE_COINS); refreshCoins()
                    Analytics.log("town_reward_free")
                    Toast.makeText(ctx, ctx.getString(R.string.reward_got, FREE_COINS), Toast.LENGTH_SHORT).show()
                }, { Toast.makeText(ctx, ctx.getString(R.string.reward_fail), Toast.LENGTH_SHORT).show() })
            }, onClose = { panel = Panel.NONE })
            Panel.HOUSE -> WardrobePanel(
                onChanged = {
                    equipped = Accessories.byId(TownPrefs.equipped(ctx))
                    state.player.emoji = Animals.byId(TownPrefs.animal(ctx))?.emoji ?: "🦊"
                    look()
                },
                onClose = { panel = Panel.NONE }
            )
            Panel.QUESTS -> QuestsPanel(onClaim = {
                refreshCoins(); gainXp(Levels.QUEST)
                Rewards.give(ctx, Rewards.Kind.QUEST).let { g -> if (g > 0) Rewards.show(ctx, g, Levels.QUEST) }
            }, onClose = { panel = Panel.NONE })
            Panel.LEADERBOARD -> LeaderboardPanel(myUid = online.myUid, friendIds = friendIds, onClose = { panel = Panel.NONE })
            Panel.FRIENDS -> FriendsPanel(
                currentRoom = online.room,
                onChanged = { ids, reqs ->
                    friendIds = ids; requestCount = reqs
                    scope.launch { runCatching { pendingFrom = Cloud.requests(ctx).map { it.uid }.toSet() } }
                },
                onVisit = { room ->
                    panel = Panel.NONE
                    scope.launch {
                        online.switchRoom(room, TownPrefs.nick(ctx), TownPrefs.animal(ctx), TownPrefs.equipped(ctx), Levels.of(xp), state.player.pos)
                        Toast.makeText(ctx, ctx.getString(R.string.friends_moved, online.room), Toast.LENGTH_SHORT).show()
                    }
                },
                onClose = { panel = Panel.NONE }
            )
            else -> Unit
        }

        levelUp?.let { lv ->
            LaunchedEffect(lv) { delay(2600); levelUp = null }
            LevelUpOverlay(lv)
        }

        picked?.let { rp ->
            PlayerSheet(rp, isMuted = rp.uid in muted,
                friendState = when { rp.uid in friendIds -> 2; rp.uid in sentRequests -> 1; else -> 0 },
                onAddFriend = { addFriend(rp) },
                onMute = { on ->
                TownPrefs.setMuted(ctx, rp.uid, on); muted = TownPrefs.muted(ctx)
                if (on) rp.entity.bubble = null
                Analytics.log(if (on) "town_mute" else "town_unmute")
                picked = null
            }, onClose = { picked = null }, onRemoveFriend = {
                if (!Net.isOnline(ctx)) { Toast.makeText(ctx, ctx.getString(R.string.acc_err_network), Toast.LENGTH_SHORT).show(); return@PlayerSheet }
                scope.launch {
                    runCatching { Cloud.unfriend(ctx, rp.uid) }
                        .onSuccess { friendIds = friendIds - rp.uid; picked = null; Analytics.log("town_unfriend") }
                        .onFailure { Toast.makeText(ctx, ctx.getString(R.string.acc_err_generic), Toast.LENGTH_SHORT).show() }
                }
            })
        }

        incoming.firstOrNull()?.let { p ->
            FriendRequestDialog(p,
                onAccept = { acceptFrom(p.uid, p.nick) },
                onDecline = {
                    if (!Net.isOnline(ctx)) { Toast.makeText(ctx, ctx.getString(R.string.acc_err_network), Toast.LENGTH_SHORT).show(); return@FriendRequestDialog }
                    incoming.remove(p); pendingFrom = pendingFrom - p.uid
                    scope.launch { runCatching { Cloud.decline(ctx, p.uid) }; requestCount = (requestCount - 1).coerceAtLeast(0) }
                    Analytics.log("town_friend_decline_dialog")
                },
                onLater = { incoming.remove(p) })
        }

        // Thị trấn cần mạng: mất mạng thì phủ màn hình, tự tiếp tục khi có mạng lại
        if (!isNet) NoNetworkOverlay(stringResource(R.string.net_lost_msg), onRetry = {
            if (!Net.isOnline(ctx)) Toast.makeText(ctx, ctx.getString(R.string.net_still_off), Toast.LENGTH_SHORT).show()
        }, onExit = onExit)
    }
}

/** Nhân vật: bong bóng chat trên đầu, tên, emoji con vật (lật khi đi sang trái, nhún khi đi), đồ đội. */
@Composable
private fun EntityView(
    e: Entity, name: String, isPlayer: Boolean, accessory: Accessory?, modifier: Modifier,
    isOnline: Boolean = false, onTap: (() -> Unit)? = null, level: Int? = null
) {
    val bob = rememberInfiniteTransition(label = "bob").animateFloat(0f, 1f, infiniteRepeatable(tween(320), RepeatMode.Reverse), label = "b")
    Column(modifier.widthIn(max = 220.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        e.bubble?.let { SpeechBubble(it) }
        Text(
            if (level != null) "Lv$level · $name" else name, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White,
            modifier = Modifier.background(
                when { isPlayer -> Color(0xFF7C4DFF); isOnline -> Color(0xFF0288D1); else -> Color.Black.copy(alpha = 0.45f) },
                RoundedCornerShape(8.dp)
            )
                .padding(horizontal = 6.dp, vertical = 1.dp)
        )
        val headRoom = if (accessory?.slot == Slot.HEAD) 16.dp else 0.dp
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(top = headRoom).size(64.dp, 70.dp)
                .then(if (onTap != null) Modifier.clip(CircleShape).clickable(onClick = onTap) else Modifier)
        ) {
            // bóng dưới chân
            Box(Modifier.align(Alignment.BottomCenter).size(38.dp, 10.dp).background(Color.Black.copy(alpha = 0.18f), CircleShape))
            Box(
                Modifier.graphicsLayer {
                    translationY = if (e.walking) -bob.value * 6.dp.toPx() else 0f
                    scaleX = if (e.facingLeft) -1f else 1f
                },
                contentAlignment = Alignment.Center
            ) {
                Text(e.emoji, fontSize = 44.sp)
                if (accessory != null) Text(
                    accessory.emoji, fontSize = if (accessory.slot == Slot.HEAD) 26.sp else 22.sp,
                    modifier = Modifier.offset(y = if (accessory.slot == Slot.HEAD) (-30).dp else (-4).dp)
                )
            }
        }
    }
}

private val bubbleTail = GenericShape { size, _ ->
    moveTo(size.width / 2f - 10f, 0f); lineTo(size.width / 2f + 10f, 0f); lineTo(size.width / 2f, size.height); close()
}

@Composable
private fun SpeechBubble(text: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(bottom = 2.dp)) {
        Text(
            text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF311B92), textAlign = TextAlign.Center,
            modifier = Modifier.shadow(3.dp, RoundedCornerShape(14.dp)).background(Color.White, RoundedCornerShape(14.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp)
        )
        Box(Modifier.size(14.dp, 8.dp).background(Color.White, bubbleTail))
    }
}

@Composable
private fun HudButton(emoji: String, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).shadow(3.dp, CircleShape).background(Color.White, CircleShape).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(emoji, fontSize = 24.sp) }
}

@Composable
private fun RoundAction(emoji: String, label: String, color: Color, size: Dp, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(size).shadow(6.dp, CircleShape).background(color, CircleShape).border(3.dp, Color.White, CircleShape)
                .clip(CircleShape).clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) { Text(emoji, fontSize = (size.value * 0.42f).sp) }
        Text(
            label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1,
            modifier = Modifier.padding(top = 4.dp).background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(8.dp)).padding(horizontal = 6.dp, vertical = 1.dp)
        )
    }
}

/** Hộp thoại khi có người gửi lời mời kết bạn lúc đang chơi trong thị trấn. */
@Composable
private fun FriendRequestDialog(p: PublicPlayer, onAccept: () -> Unit, onDecline: () -> Unit, onLater: () -> Unit) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onLater) {
        Column(
            Modifier.widthIn(max = 420.dp).fillMaxWidth().background(Color.White, RoundedCornerShape(28.dp)).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                Modifier.size(92.dp).background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFFE0F7FA), Color(0xFFFFE3EF))), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(com.tqascend.becomeanimal.app.model.Animals.byId(p.animal)?.emoji ?: "🐾", fontSize = 50.sp)
                Text("💌", fontSize = 26.sp, modifier = Modifier.align(Alignment.TopEnd))
            }
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.town_fr_req_title), fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF311B92), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.town_fr_req_msg, p.nick), fontSize = 16.sp, color = Color(0xFF616161), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier.weight(1f).heightIn(min = 50.dp).clip(RoundedCornerShape(25.dp)).background(Color(0xFFEEEEEE)).clickable(onClick = onDecline).padding(8.dp),
                    contentAlignment = Alignment.Center
                ) { Text(stringResource(R.string.fr_decline), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFF757575), textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
                Box(
                    Modifier.weight(1.4f).heightIn(min = 50.dp).clip(RoundedCornerShape(25.dp))
                        .background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color(0xFF26A69A), Color(0xFF7C4DFF)))).clickable(onClick = onAccept).padding(8.dp),
                    contentAlignment = Alignment.Center
                ) { Text("🤝 " + stringResource(R.string.fr_accept), fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
            }
            Text(
                stringResource(R.string.town_fr_later), fontSize = 14.sp, color = Color(0xFF9E9E9E), fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 12.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onLater).padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
    }
}

/** Joystick ảo: kéo trong vòng tròn, trả về hướng có độ dài 0..1. */
@Composable
private fun Joystick(modifier: Modifier, onMove: (Offset) -> Unit) {
    val radius = 60.dp
    val rPx = with(LocalDensity.current) { radius.toPx() }
    var knob by remember { mutableStateOf(Offset.Zero) }
    fun update(v: Offset) {
        val d = v.getDistance()
        knob = if (d > rPx) v / d * rPx else v
        onMove(knob / rPx)
    }
    Box(
        modifier.size(radius * 2).background(Color.White.copy(alpha = 0.35f), CircleShape).border(3.dp, Color.White.copy(alpha = 0.8f), CircleShape)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { p -> update(p - Offset(size.width / 2f, size.height / 2f)) },
                    onDragEnd = { knob = Offset.Zero; onMove(Offset.Zero) },
                    onDragCancel = { knob = Offset.Zero; onMove(Offset.Zero) },
                    onDrag = { change, _ -> change.consume(); update(change.position - Offset(size.width / 2f, size.height / 2f)) }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.offset { androidx.compose.ui.unit.IntOffset(knob.x.roundToInt(), knob.y.roundToInt()) }
                .size(52.dp).shadow(4.dp, CircleShape).background(Color(0xFF7C4DFF), CircleShape).border(3.dp, Color.White, CircleShape)
        )
    }
}

/** Bảng chat nhanh: câu có sẵn + emoji. Không có ô gõ chữ tự do. */
@Composable
private fun ChatPanel(
    phrases: List<String>, onType: (String) -> Unit, onPhrase: (Int) -> Unit, onEmoji: (String) -> Unit,
    onClose: () -> Unit, modifier: Modifier
) {
    var typed by remember { mutableStateOf("") }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f)).clickable(onClick = onClose))
    Column(
        modifier.fillMaxWidth().widthIn(max = 600.dp)
            .background(Color.White, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .navigationBarsPadding().imePadding().padding(16.dp)
    ) {
        Text(stringResource(R.string.town_chat_title), fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF311B92))
        Text(stringResource(R.string.chat_safety), fontSize = 12.sp, color = Color(0xFF8D6E63))
        Spacer(Modifier.height(10.dp))
        // ô gõ tay: tối đa 40 ký tự, lọc số/link/từ xấu trước khi gửi
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = typed,
                onValueChange = { typed = it.replace("\n", " ").take(ChatFilter.MAX) },
                placeholder = { Text(stringResource(R.string.chat_hint)) },
                singleLine = true,
                shape = RoundedCornerShape(20.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { if (typed.isNotBlank()) { onType(typed); typed = "" } }),
                supportingText = { Text("${typed.length}/${ChatFilter.MAX}", fontSize = 11.sp) },
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.size(52.dp).background(if (typed.isBlank()) Color(0xFFD1C4E9) else Color(0xFF7C4DFF), CircleShape).clip(CircleShape)
                    .clickable(enabled = typed.isNotBlank()) { onType(typed); typed = "" },
                contentAlignment = Alignment.Center
            ) { Text("➤", fontSize = 22.sp, color = Color.White) }
        }
        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(QuickChat.emojis) { e ->
                Box(
                    Modifier.size(50.dp).background(Color(0xFFEDE7F6), CircleShape).clip(CircleShape).clickable { onEmoji(e) },
                    contentAlignment = Alignment.Center
                ) { Text(e, fontSize = 26.sp) }
            }
        }
        Spacer(Modifier.height(12.dp))
        LazyVerticalGrid(GridCells.Fixed(2), Modifier.heightIn(max = 260.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(phrases) { i, p ->
                Text(
                    p, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF4527A0), textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().background(Color(0xFFEDE7F6), RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp))
                        .clickable { onPhrase(i) }.padding(horizontal = 10.dp, vertical = 12.dp)
                )
            }
        }
    }
}

@Composable
private fun OnlinePill(status: OnlineStatus, count: Int, room: Int, error: String?, onRetry: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    // lỗi mới (vd rules từ chối) → hiện lý do để biết đường sửa
    LaunchedEffect(status, error) {
        if (status == OnlineStatus.ERROR && !error.isNullOrBlank())
            android.widget.Toast.makeText(ctx, ctx.getString(R.string.online_error) + "\n" + error, android.widget.Toast.LENGTH_LONG).show()
    }
    val (dot, label) = when (status) {
        // kèm số phòng: các máy so với nhau để biết có vào cùng phòng không
        OnlineStatus.ONLINE -> "🟢" to "#$room · " + stringResource(R.string.online_count, count)
        OnlineStatus.CONNECTING, OnlineStatus.IDLE -> "🟡" to stringResource(R.string.online_connecting)
        OnlineStatus.NOT_CONFIGURED -> "⚪" to stringResource(R.string.online_off)
        OnlineStatus.ERROR -> "🔴" to stringResource(R.string.online_error)
    }
    Text(
        "$dot $label", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF311B92), maxLines = 1,
        modifier = Modifier.shadow(3.dp, RoundedCornerShape(20.dp)).background(Color.White, RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp)).clickable(enabled = status == OnlineStatus.ERROR, onClick = onRetry)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    )
}

/** Bấm vào người chơi khác: xem biệt danh, tắt/bật tiếng (ẩn bong bóng chat của họ). */
@Composable
private fun PlayerSheet(rp: RemotePlayer, isMuted: Boolean, friendState: Int, onAddFriend: () -> Unit, onMute: (Boolean) -> Unit, onClose: () -> Unit, onRemoveFriend: () -> Unit = {}) {
    var askRemove by remember { mutableStateOf(false) }
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f)).clickable(onClick = onClose),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier.padding(24.dp).widthIn(max = 360.dp).fillMaxWidth().background(Color.White, RoundedCornerShape(28.dp))
                .clickable(enabled = false) {}.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(rp.entity.emoji, fontSize = 64.sp)
            Text(rp.name, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF311B92))
            Text(stringResource(R.string.level_n, rp.level) + " · " + stringResource(R.string.player_online), fontSize = 13.sp, color = Color(0xFF0288D1))
            Spacer(Modifier.height(16.dp))
            Text(
                stringResource(when (friendState) { 2 -> R.string.friends_already; 1 -> R.string.friends_sent_short; else -> R.string.friends_add }),
                fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().background(if (friendState == 0) Color(0xFF7C4DFF) else Color(0xFFB0BEC5), RoundedCornerShape(18.dp))
                    .clip(RoundedCornerShape(18.dp)).clickable(enabled = friendState == 0, onClick = onAddFriend).padding(14.dp)
            )
            if (friendState == 2) Text(
                stringResource(R.string.friends_remove), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFFE53935),
                modifier = Modifier.padding(top = 6.dp).clip(RoundedCornerShape(12.dp)).clickable { askRemove = true }.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            Spacer(Modifier.height(10.dp))
            Text(
                stringResource(if (isMuted) R.string.player_unmute else R.string.player_mute),
                fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().background(if (isMuted) Color(0xFF43A047) else Color(0xFFE53935), RoundedCornerShape(18.dp))
                    .clip(RoundedCornerShape(18.dp)).clickable { onMute(!isMuted) }.padding(14.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.player_mute_note), fontSize = 12.sp, color = Color(0xFF9E9E9E), textAlign = TextAlign.Center)
        }
    }
    if (askRemove) androidx.compose.material3.AlertDialog(
        onDismissRequest = { askRemove = false },
        title = { Text(stringResource(R.string.friends_remove)) },
        text = { Text(rp.name + "\n" + stringResource(R.string.friends_remove_msg)) },
        confirmButton = { androidx.compose.material3.TextButton({ askRemove = false; onRemoveFriend() }) { Text(stringResource(R.string.ok), color = Color(0xFFE53935)) } },
        dismissButton = { androidx.compose.material3.TextButton({ askRemove = false }) { Text(stringResource(R.string.cancel)) } }
    )
}

@Composable
private fun LevelChip(xp: Int) {
    val lv = Levels.of(xp)
    Column(
        Modifier.shadow(3.dp, RoundedCornerShape(20.dp)).background(Color.White, RoundedCornerShape(20.dp)).padding(horizontal = 10.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("⭐ Lv $lv", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFFFF8F00))
        Box(Modifier.width(56.dp).height(5.dp).clip(RoundedCornerShape(3.dp)).background(Color(0xFFEDE7F6))) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(Levels.progress(xp)).background(Color(0xFFFFB300)))
        }
    }
}

@Composable
private fun LevelUpOverlay(level: Int) {
    val scale = remember { androidx.compose.animation.core.Animatable(0.3f) }
    LaunchedEffect(Unit) { scale.animateTo(1f, spring(dampingRatio = 0.45f)) }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)), contentAlignment = Alignment.Center) {
        com.tqascend.becomeanimal.app.ui.common.Confetti(Modifier.fillMaxSize())
        Column(
            Modifier.graphicsLayer { scaleX = scale.value; scaleY = scale.value }
                .background(Color.White, RoundedCornerShape(28.dp)).padding(horizontal = 32.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("🎉", fontSize = 56.sp)
            Text(stringResource(R.string.level_up), fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF7C4DFF))
            Text(stringResource(R.string.level_n, level), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFF8F00))
        }
    }
}
