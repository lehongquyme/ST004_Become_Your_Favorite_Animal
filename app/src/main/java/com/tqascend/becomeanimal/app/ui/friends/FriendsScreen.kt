package com.tqascend.becomeanimal.app.ui.friends

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tqascend.becomeanimal.app.R
import com.tqascend.becomeanimal.app.data.Account
import com.tqascend.becomeanimal.app.data.Cloud
import com.tqascend.becomeanimal.app.data.DmMessage
import com.tqascend.becomeanimal.app.data.Friend
import com.tqascend.becomeanimal.app.data.InboxItem
import com.tqascend.becomeanimal.app.data.PublicPlayer
import com.tqascend.becomeanimal.app.model.Accessories
import com.tqascend.becomeanimal.app.model.Animals
import com.tqascend.becomeanimal.app.model.QuickChat
import com.tqascend.becomeanimal.app.ui.common.AppPrimary
import com.tqascend.becomeanimal.app.ui.common.AutoSizeText
import com.tqascend.becomeanimal.app.ui.common.GameTopBar
import com.tqascend.becomeanimal.app.util.Analytics
import com.tqascend.becomeanimal.app.util.ChatFilter
import com.tqascend.becomeanimal.app.util.Net
import kotlinx.coroutines.launch

private val Ink = Color(0xFF311B92)
private val Grad = Brush.horizontalGradient(listOf(Color(0xFF7C4DFF), Color(0xFFFF4F9A)))

/**
 * Bạn bè & Tin nhắn (ở ngoài Thị trấn): danh sách bạn (online, tin chưa đọc), lời mời kết bạn,
 * tìm bạn bằng mã kết bạn / gợi ý, và nhắn tin riêng giữa 2 người đã là bạn (qua ChatFilter).
 */
@Composable
fun FriendsScreen(onBack: () -> Unit, onLogin: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var tick by remember { mutableIntStateOf(0) }
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) tick++ }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    val logged = remember(tick) { Account.isLoggedIn(ctx) }
    val isNet by com.tqascend.becomeanimal.app.util.rememberOnline()
    /** true nếu có mạng; mất mạng thì báo và trả về false. */
    fun netOk(): Boolean = Net.isOnline(ctx).also { if (!it) Toast.makeText(ctx, ctx.getString(R.string.acc_err_network), Toast.LENGTH_SHORT).show() }

    var tab by remember { mutableIntStateOf(0) }
    var friends by remember { mutableStateOf<List<Friend>?>(null) }
    var requests by remember { mutableStateOf<List<PublicPlayer>>(emptyList()) }
    var inbox by remember { mutableStateOf<Map<String, InboxItem>>(emptyMap()) }
    var failed by remember { mutableStateOf(false) }
    var chatWith by remember { mutableStateOf<PublicPlayer?>(null) }
    var confirmRemove by remember { mutableStateOf<Friend?>(null) }

    suspend fun reload() {
        failed = false
        runCatching {
            requests = Cloud.requests(ctx)
            friends = Cloud.friends(ctx)
        }.onFailure { failed = true; friends = friends ?: emptyList() }
    }
    // có mạng lại thì tự tải lại danh sách
    LaunchedEffect(logged, tick, isNet) { if (logged && isNet) reload() }
    if (logged) DisposableEffect(Unit) {
        val stop = Cloud.listenInbox(ctx) { inbox = it }
        onDispose { stop() }
    }

    val open = chatWith
    if (open != null) {
        BackHandler { chatWith = null }
        ChatView(open, onBack = { chatWith = null })
        return
    }

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFFEFE6FF), Color(0xFFFFF0F6)))), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp)) {
            GameTopBar(stringResource(R.string.fr_title), onBack)
            if (!logged) {
                LoginPrompt(onLogin)
                return@Column
            }
            if (!isNet) OfflineBanner()
            // ── mã kết bạn của mình ──
            MyCodeCard()
            Spacer(Modifier.height(12.dp))
            // ── tab ──
            val unreadTotal = inbox.values.count { !it.read }
            Row(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(20.dp)).padding(4.dp)) {
                listOf(
                    stringResource(R.string.fr_tab_friends) to unreadTotal,
                    stringResource(R.string.fr_tab_requests) to requests.size,
                    stringResource(R.string.fr_tab_find) to 0
                ).forEachIndexed { i, (label, badge) ->
                    val on = tab == i
                    Box(
                        Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(if (on) Grad else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent)))
                            .clickable { tab = i }.padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AutoSizeText(label, maxSize = 14.sp, minSize = 10.sp, color = if (on) Color.White else AppPrimary, fontWeight = FontWeight.ExtraBold)
                            if (badge > 0) {
                                Spacer(Modifier.width(4.dp))
                                Text("$badge", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color.White,
                                    modifier = Modifier.background(Color(0xFFFF1744), CircleShape).padding(horizontal = 6.dp, vertical = 1.dp))
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            when (tab) {
                0 -> FriendsList(friends, inbox, failed, onOpen = { if (netOk()) { chatWith = it.p; Cloud.markRead(ctx, it.p.uid) } }, onRemove = { if (netOk()) confirmRemove = it }, onFind = { tab = 2 })
                1 -> RequestsList(requests) { p, accept ->
                    if (!netOk()) return@RequestsList
                    scope.launch {
                        runCatching { if (accept) Cloud.accept(ctx, p.uid) else Cloud.decline(ctx, p.uid) }
                            .onFailure { Toast.makeText(ctx, ctx.getString(R.string.acc_err_network), Toast.LENGTH_SHORT).show() }
                        if (accept) Analytics.log("friends_accept_home")
                        reload()
                    }
                }
                else -> FindFriends(friends.orEmpty().map { it.p.uid }.toSet())
            }
        }
    }

    confirmRemove?.let { f ->
        AlertDialog(
            onDismissRequest = { confirmRemove = null },
            title = { Text(stringResource(R.string.friends_remove)) },
            text = { Text(f.p.nick + "\n" + stringResource(R.string.friends_remove_msg)) },
            confirmButton = {
                TextButton({
                    confirmRemove = null
                    if (!netOk()) return@TextButton
                    scope.launch { runCatching { Cloud.unfriend(ctx, f.p.uid) }; reload() }
                }) { Text(stringResource(R.string.ok), color = Color(0xFFE53935)) }
            },
            dismissButton = { TextButton({ confirmRemove = null }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

@Composable
private fun LoginPrompt(onLogin: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("👫", fontSize = 72.sp)
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.fr_login), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Ink, textAlign = TextAlign.Center)
        Spacer(Modifier.height(20.dp))
        GradButton(stringResource(R.string.acc_title), Modifier.fillMaxWidth(), onLogin)
    }
}

@Composable
private fun MyCodeCard() {
    val ctx = LocalContext.current
    val code = remember { Cloud.myCode(ctx).orEmpty() }
    Row(
        Modifier.fillMaxWidth().shadow(6.dp, RoundedCornerShape(22.dp)).clip(RoundedCornerShape(22.dp)).background(Grad).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(46.dp).background(Color.White.copy(alpha = 0.25f), CircleShape), contentAlignment = Alignment.Center) { Text("🎫", fontSize = 24.sp) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.fr_my_code), fontSize = 12.sp, color = Color.White.copy(alpha = 0.9f))
            Text(code, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, letterSpacing = 2.sp)
        }
        Text(
            "📋", fontSize = 22.sp,
            modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.25f)).clickable {
                (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("code", code))
                Toast.makeText(ctx, ctx.getString(R.string.fr_copied), Toast.LENGTH_SHORT).show()
            }.padding(10.dp)
        )
    }
}

@Composable
private fun FriendsList(
    friends: List<Friend>?, inbox: Map<String, InboxItem>, failed: Boolean,
    onOpen: (Friend) -> Unit, onRemove: (Friend) -> Unit, onFind: () -> Unit
) {
    when {
        friends == null -> Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = AppPrimary) }
        friends.isEmpty() -> Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (failed) "📡" else "🐾", fontSize = 48.sp)
            Text(stringResource(if (failed) R.string.acc_err_network else R.string.fr_empty), fontSize = 15.sp, color = Color(0xFF757575), textAlign = TextAlign.Center)
            if (!failed) { Spacer(Modifier.height(14.dp)); GradButton(stringResource(R.string.fr_tab_find), Modifier, onFind) }
        }
        else -> {
            // tin chưa đọc lên đầu, rồi theo tin mới nhất, rồi người đang online
            val sorted = friends.sortedWith(
                compareByDescending<Friend> { inbox[it.p.uid]?.read == false }
                    .thenByDescending { inbox[it.p.uid]?.t ?: 0L }
                    .thenByDescending { it.online }
            )
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                items(sorted, key = { it.p.uid }) { f ->
                    val last = inbox[f.p.uid]
                    val unread = last?.read == false
                    Row(
                        Modifier.fillMaxWidth().shadow(2.dp, RoundedCornerShape(20.dp)).background(if (unread) Color(0xFFFFF8E1) else Color.White, RoundedCornerShape(20.dp))
                            .clip(RoundedCornerShape(20.dp)).clickable { onOpen(f) }.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box {
                            Avatar(f.p, 50)
                            Box(Modifier.align(Alignment.BottomEnd).size(14.dp).background(Color.White, CircleShape).padding(2.dp)
                                .background(if (f.online) Color(0xFF43A047) else Color(0xFFBDBDBD), CircleShape))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(f.p.nick, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                when {
                                    last != null && last.text.isNotEmpty() ->
                                        if (last.from == f.p.uid) last.text else stringResource(R.string.fr_you, last.text)
                                    f.online -> stringResource(R.string.fr_online)
                                    else -> stringResource(R.string.level_n, f.p.level)
                                },
                                fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                fontWeight = if (unread) FontWeight.Bold else FontWeight.Normal,
                                color = if (unread) Ink else if (f.online && last == null) Color(0xFF43A047) else Color(0xFF757575)
                            )
                        }
                        if (unread) Box(Modifier.size(12.dp).background(Color(0xFFFF1744), CircleShape))
                        Text(
                            "⋮", fontSize = 22.sp, color = Color(0xFFBDBDBD),
                            modifier = Modifier.clip(CircleShape).clickable { onRemove(f) }.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RequestsList(requests: List<PublicPlayer>, onAnswer: (PublicPlayer, Boolean) -> Unit) {
    if (requests.isEmpty()) {
        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("💌", fontSize = 48.sp)
            Text(stringResource(R.string.fr_no_req), fontSize = 15.sp, color = Color(0xFF757575), textAlign = TextAlign.Center)
        }
        return
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(requests, key = { it.uid }) { p ->
            Row(
                Modifier.fillMaxWidth().shadow(2.dp, RoundedCornerShape(20.dp)).background(Color.White, RoundedCornerShape(20.dp)).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Avatar(p, 48)
                Spacer(Modifier.width(12.dp))
                Text(p.nick, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = Ink, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                SmallPill(stringResource(R.string.fr_decline), Color(0xFFEEEEEE), Color(0xFF757575)) { onAnswer(p, false) }
                Spacer(Modifier.width(6.dp))
                SmallPill(stringResource(R.string.fr_accept), Color(0xFF7C4DFF), Color.White) { onAnswer(p, true) }
            }
        }
    }
}

@Composable
private fun FindFriends(friendIds: Set<String>) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var code by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<PublicPlayer>?>(null) }
    var suggestions by remember { mutableStateOf<List<PublicPlayer>>(emptyList()) }
    val sent = remember { mutableStateListOf<String>() }
    val watches = remember { mutableMapOf<String, () -> Unit>() }
    DisposableEffect(Unit) { onDispose { watches.values.forEach { it() } } }
    val me = remember { Cloud.myCode(ctx) }
    LaunchedEffect(Unit) {
        runCatching { Cloud.top(ctx, 30) }.onSuccess { l -> suggestions = l.filter { !it.uid.take(8).equals(me ?: "-", ignoreCase = true) && it.uid !in friendIds }.take(12) }
    }
    fun search() {
        if (code.trim().length != 8) return
        if (!Net.isOnline(ctx)) { Toast.makeText(ctx, ctx.getString(R.string.acc_err_network), Toast.LENGTH_SHORT).show(); return }
        scope.launch { results = runCatching { Cloud.findByCode(ctx, code) }.getOrDefault(emptyList()) }
    }
    fun add(p: PublicPlayer) {
        if (!Net.isOnline(ctx)) { Toast.makeText(ctx, ctx.getString(R.string.acc_err_network), Toast.LENGTH_SHORT).show(); return }
        scope.launch {
            runCatching { Cloud.sendRequest(ctx, p.uid) }
                .onSuccess {
                    sent += p.uid
                    watches.remove(p.uid)?.invoke()
                    watches[p.uid] = Cloud.watchOutgoing(ctx, p.uid) { sent.remove(p.uid); watches.remove(p.uid)?.invoke() }
                    Analytics.log("friends_request_home"); Toast.makeText(ctx, ctx.getString(R.string.friends_sent), Toast.LENGTH_SHORT).show() }
                .onFailure { Toast.makeText(ctx, ctx.getString(R.string.acc_err_network), Toast.LENGTH_SHORT).show() }
        }
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    code, { code = it.filter { c -> c.isLetterOrDigit() }.take(8) },
                    placeholder = { Text(stringResource(R.string.fr_code_hint), fontSize = 14.sp) },
                    singleLine = true, shape = RoundedCornerShape(18.dp), modifier = Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Characters, autoCorrectEnabled = false, keyboardType = androidx.compose.ui.text.input.KeyboardType.Ascii, imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { search() }),
                    colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.White, unfocusedContainerColor = Color.White)
                )
                Spacer(Modifier.width(8.dp))
                GradButton("🔍", Modifier.height(56.dp)) { search() }
            }
        }
        results?.let { r ->
            if (r.isEmpty()) item { Text(stringResource(R.string.fr_not_found), fontSize = 14.sp, color = Color(0xFF757575), modifier = Modifier.padding(8.dp)) }
            items(r, key = { "r" + it.uid }) { p -> PlayerAddRow(p, p.uid in friendIds, p.uid in sent) { add(p) } }
        }
        if (suggestions.isNotEmpty()) {
            item { Text(stringResource(R.string.fr_suggest), fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = Ink, modifier = Modifier.padding(top = 10.dp, bottom = 2.dp)) }
            items(suggestions, key = { "s" + it.uid }) { p -> PlayerAddRow(p, p.uid in friendIds, p.uid in sent) { add(p) } }
        }
    }
}

@Composable
private fun PlayerAddRow(p: PublicPlayer, isFriend: Boolean, sent: Boolean, onAdd: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().shadow(2.dp, RoundedCornerShape(20.dp)).background(Color.White, RoundedCornerShape(20.dp)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Avatar(p, 46)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(p.nick, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(stringResource(R.string.level_n, p.level) + " · ⭐ ${p.xp}", fontSize = 12.sp, color = Color(0xFFFF8F00))
        }
        when {
            isFriend -> Text(stringResource(R.string.friends_already), fontSize = 13.sp, color = Color(0xFF43A047), fontWeight = FontWeight.Bold)
            sent -> Text(stringResource(R.string.friends_sent_short), fontSize = 13.sp, color = Color(0xFF9E9E9E), fontWeight = FontWeight.Bold)
            else -> SmallPill(stringResource(R.string.friends_add), Color(0xFF7C4DFF), Color.White, onAdd)
        }
    }
}

/** Khung nhắn tin riêng với một người bạn. */
@Composable
private fun ChatView(friend: PublicPlayer, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val messages = remember { mutableStateListOf<DmMessage>() }
    val me = remember { com.tqascend.becomeanimal.app.data.FirebaseHub.auth(ctx)?.currentUser?.uid }
    var text by remember { mutableStateOf("") }
    val list = rememberLazyListState()
    DisposableEffect(friend.uid) {
        val stop = Cloud.listenDm(ctx, friend.uid) { m ->
            if (messages.none { it.id == m.id }) { messages += m; messages.sortBy { it.t } }
            if (m.from != me) Cloud.markRead(ctx, friend.uid)
        }
        onDispose { stop() }
    }
    LaunchedEffect(messages.size) { if (messages.isNotEmpty()) list.animateScrollToItem(messages.lastIndex) }

    fun send(raw: String) {
        val clean = ChatFilter.clean(raw)
        if (clean == null || ChatFilter.wasChanged(raw)) Toast.makeText(ctx, ctx.getString(R.string.chat_blocked), Toast.LENGTH_SHORT).show()
        if (clean == null) return
        if (!Net.isOnline(ctx)) { Toast.makeText(ctx, ctx.getString(R.string.acc_err_network), Toast.LENGTH_SHORT).show(); return }
        text = ""
        scope.launch {
            runCatching { Cloud.sendDm(ctx, friend.uid, clean) }
                .onSuccess { Analytics.log("dm_send") }
                .onFailure { Toast.makeText(ctx, ctx.getString(R.string.acc_err_network), Toast.LENGTH_SHORT).show() }
        }
    }

    Box(Modifier.fillMaxSize().background(Color(0xFFF6F1FF)), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxSize().statusBarsPadding().imePadding().navigationBarsPadding()) {
            // thanh trên: quay lại + ảnh + tên
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                com.tqascend.becomeanimal.app.ui.common.AppBarButton(androidx.compose.material.icons.Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack)
                Spacer(Modifier.width(12.dp))
                Avatar(friend, 44)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(friend.nick, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(stringResource(R.string.level_n, friend.level), fontSize = 12.sp, color = Color(0xFFFF8F00))
                }
            }
            if (!com.tqascend.becomeanimal.app.util.rememberOnline().value) Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) { OfflineBanner() }
            Text(
                "🛡️ " + stringResource(R.string.chat_safety), fontSize = 11.sp, color = Color(0xFF8D6E63), textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).background(Color(0xFFFFF8E1), RoundedCornerShape(12.dp)).padding(8.dp)
            )
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(), state = list,
                contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (messages.isEmpty()) item {
                    Text(stringResource(R.string.msg_empty), fontSize = 15.sp, color = Color(0xFF9E9E9E), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 40.dp))
                }
                items(messages, key = { it.id }) { m ->
                    val mine = m.from == me
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
                        Text(
                            m.text, fontSize = 16.sp, color = if (mine) Color.White else Ink,
                            modifier = Modifier.widthIn(max = 280.dp)
                                .shadow(1.dp, RoundedCornerShape(18.dp))
                                .background(if (mine) Grad else Brush.horizontalGradient(listOf(Color.White, Color.White)), RoundedCornerShape(18.dp))
                                .padding(horizontal = 14.dp, vertical = 9.dp)
                        )
                    }
                }
            }
            // câu nói nhanh + emoji (bé nhỏ chưa gõ chữ được vẫn nhắn được)
            val phrases = QuickChat.phrases.map { stringResource(it) } + QuickChat.emojis
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                phrases.forEach { p ->
                    Text(p, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = AppPrimary,
                        modifier = Modifier.background(Color.White, RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp)).clickable { send(p) }.padding(horizontal = 12.dp, vertical = 8.dp))
                }
            }
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    text, { text = it.take(ChatFilter.MAX) },
                    placeholder = { Text(stringResource(R.string.chat_hint)) }, singleLine = true,
                    shape = RoundedCornerShape(24.dp), modifier = Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send), keyboardActions = KeyboardActions(onSend = { send(text) }),
                    colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.White, unfocusedContainerColor = Color.White)
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier.size(52.dp).clip(CircleShape).background(Grad).clickable(enabled = text.isNotBlank()) { send(text) },
                    contentAlignment = Alignment.Center
                ) { Text("➤", fontSize = 22.sp, color = Color.White) }
            }
        }
    }
}

@Composable
internal fun Avatar(p: PublicPlayer, size: Int) {
    Box(Modifier.size(size.dp).background(Color(0xFFF3E5F5), CircleShape), contentAlignment = Alignment.Center) {
        Text(Animals.byId(p.animal)?.emoji ?: "🐾", fontSize = (size * 0.55f).sp)
        Accessories.byId(p.acc)?.let { Text(it.emoji, fontSize = (size * 0.3f).sp, modifier = Modifier.align(Alignment.TopEnd)) }
    }
}

/** Dải báo mất mạng (tự ẩn khi có mạng lại). */
@Composable
private fun OfflineBanner() {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 10.dp).background(Color(0xFFFFEBEE), RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("📡", fontSize = 20.sp)
        Spacer(Modifier.width(10.dp))
        Text(stringResource(R.string.net_still_off), fontSize = 14.sp, color = Color(0xFFC62828), fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SmallPill(text: String, bg: Color, fg: Color, onClick: () -> Unit) {
    Text(text, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = fg,
        modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(bg).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp))
}

@Composable
private fun GradButton(text: String, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp)).background(Grad).clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) { Text(text, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, textAlign = TextAlign.Center) }
}
