package com.tqascend.becomeanimal.app.ui.town

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tqascend.becomeanimal.app.R
import com.tqascend.becomeanimal.app.data.Cloud
import com.tqascend.becomeanimal.app.data.Friend
import com.tqascend.becomeanimal.app.data.PublicPlayer
import com.tqascend.becomeanimal.app.model.Accessories
import com.tqascend.becomeanimal.app.model.Animals
import com.tqascend.becomeanimal.app.ui.common.AppPrimary
import com.tqascend.becomeanimal.app.util.Analytics
import kotlinx.coroutines.launch

@Composable
private fun Avatar(p: PublicPlayer, size: Int = 44) {
    Box(Modifier.size(size.dp).background(Color(0xFFF3E5F5), CircleShape), contentAlignment = Alignment.Center) {
        Text(Animals.byId(p.animal)?.emoji ?: "🐾", fontSize = (size * 0.55f).sp)
        Accessories.byId(p.acc)?.let { Text(it.emoji, fontSize = (size * 0.3f).sp, modifier = Modifier.align(Alignment.TopEnd)) }
    }
}

@Composable
private fun Loading() = Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = AppPrimary) }

@Composable
private fun Empty(text: String) = Text(text, fontSize = 14.sp, color = Color(0xFF757575), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(24.dp))

/** Bảng xếp hạng theo XP: tất cả người chơi / chỉ bạn bè. */
@Composable
fun LeaderboardPanel(myUid: String?, friendIds: Set<String>, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var list by remember { mutableStateOf<List<PublicPlayer>?>(null) }
    var failed by remember { mutableStateOf(false) }
    var onlyFriends by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        Analytics.log("town_leaderboard")
        runCatching { Cloud.top(ctx, 100) }.onSuccess { list = it }.onFailure { failed = true; list = emptyList() }
    }
    PanelFrame("🏆 " + stringResource(R.string.lb_title), onClose) {
        Row(Modifier.fillMaxWidth().background(Color(0xFFEDE7F6), RoundedCornerShape(18.dp)).padding(4.dp)) {
            listOf(false to R.string.lb_all, true to R.string.lb_friends).forEach { (f, label) ->
                Text(
                    stringResource(label), fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                    color = if (onlyFriends == f) Color.White else AppPrimary,
                    modifier = Modifier.weight(1f).background(if (onlyFriends == f) AppPrimary else Color.Transparent, RoundedCornerShape(14.dp))
                        .clip(RoundedCornerShape(14.dp)).clickable { onlyFriends = f }.padding(vertical = 8.dp)
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        val all = list
        when {
            all == null -> Loading()
            failed -> Empty(stringResource(R.string.acc_err_network))
            else -> {
                val shown = if (onlyFriends) all.filter { it.uid in friendIds || it.uid == myUid } else all
                if (shown.isEmpty()) Empty(stringResource(R.string.lb_empty))
                else LazyColumn(Modifier.heightIn(max = 440.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    itemsIndexed(shown, key = { _, p -> p.uid }) { i, p ->
                        val me = p.uid == myUid
                        Row(
                            Modifier.fillMaxWidth().background(if (me) Color(0xFFFFF8E1) else Color(0xFFFAFAFA), RoundedCornerShape(16.dp)).padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                when (i) { 0 -> "🥇"; 1 -> "🥈"; 2 -> "🥉"; else -> "${i + 1}" },
                                fontSize = if (i < 3) 24.sp else 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFF757575),
                                textAlign = TextAlign.Center, modifier = Modifier.width(36.dp)
                            )
                            Avatar(p)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(p.nick + if (me) " (" + stringResource(R.string.town_you) + ")" else "", fontSize = 15.sp, fontWeight = FontWeight.Bold,
                                    color = Color(0xFF311B92), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(stringResource(R.string.level_n, p.level), fontSize = 12.sp, color = Color(0xFFFF8F00))
                            }
                            Text("⭐ ${p.xp}", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF5D4037))
                        }
                    }
                }
            }
        }
    }
}

/** Bạn bè: lời mời kết bạn, danh sách bạn (đang online ở phòng nào), tới phòng của bạn, huỷ kết bạn. */
@Composable
fun FriendsPanel(currentRoom: Int, onChanged: (Set<String>, Int) -> Unit, onVisit: (Int) -> Unit, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var friends by remember { mutableStateOf<List<Friend>?>(null) }
    var requests by remember { mutableStateOf<List<PublicPlayer>>(emptyList()) }
    var failed by remember { mutableStateOf(false) }
    var confirmRemove by remember { mutableStateOf<Friend?>(null) }

    suspend fun reload() {
        runCatching {
            requests = Cloud.requests(ctx)
            friends = Cloud.friends(ctx)
        }.onFailure { failed = true; friends = emptyList() }
        onChanged(friends.orEmpty().map { it.p.uid }.toSet(), requests.size)
    }
    LaunchedEffect(Unit) { reload() }

    PanelFrame("👫 " + stringResource(R.string.friends_title), onClose) {
        LazyColumn(Modifier.heightIn(max = 480.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (requests.isNotEmpty()) {
                item { Text(stringResource(R.string.friends_requests), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFF4527A0)) }
                itemsIndexed(requests, key = { _, p -> "r" + p.uid }) { _, p ->
                    Row(Modifier.fillMaxWidth().background(Color(0xFFE8F5E9), RoundedCornerShape(16.dp)).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Avatar(p)
                        Spacer(Modifier.width(10.dp))
                        Text(p.nick, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFF311B92), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        SmallBtn("✓", Color(0xFF43A047)) { scope.launch { runCatching { Cloud.accept(ctx, p.uid) }; Analytics.log("friend_accept"); reload() } }
                        Spacer(Modifier.width(6.dp))
                        SmallBtn("✕", Color(0xFFE53935)) { scope.launch { runCatching { Cloud.decline(ctx, p.uid) }; reload() } }
                    }
                }
                item { Spacer(Modifier.height(6.dp)) }
            }
            item { Text(stringResource(R.string.friends_list), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFF4527A0)) }
            val fs = friends
            when {
                fs == null -> item { Loading() }
                failed -> item { Empty(stringResource(R.string.acc_err_network)) }
                fs.isEmpty() -> item { Empty(stringResource(R.string.friends_empty)) }
                else -> itemsIndexed(fs, key = { _, f -> f.p.uid }) { _, f ->
                    Row(Modifier.fillMaxWidth().background(Color(0xFFFAFAFA), RoundedCornerShape(16.dp)).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Avatar(f.p)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(f.p.nick, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFF311B92), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                (if (f.online && f.room > 0) "🟢 " + stringResource(R.string.friends_in_room, f.room) else "⚪ " + stringResource(R.string.friends_offline)) +
                                    " · " + stringResource(R.string.level_n, f.p.level),
                                fontSize = 12.sp, color = Color(0xFF757575)
                            )
                        }
                        if (f.online && f.room > 0 && f.room != currentRoom) SmallBtn("➜", AppPrimary) { Analytics.log("friend_visit"); onVisit(f.room) }
                        Spacer(Modifier.width(6.dp))
                        SmallBtn("⋯", Color(0xFF90A4AE)) { confirmRemove = f }
                    }
                }
            }
            item { Text(stringResource(R.string.friends_hint), fontSize = 12.sp, color = Color(0xFF9E9E9E), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) }
        }
    }

    confirmRemove?.let { f ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmRemove = null },
            title = { Text(f.p.nick) },
            text = { Text(stringResource(R.string.friends_remove_msg)) },
            confirmButton = { androidx.compose.material3.TextButton({ confirmRemove = null
                if (!com.tqascend.becomeanimal.app.util.Net.isOnline(ctx)) { android.widget.Toast.makeText(ctx, ctx.getString(R.string.acc_err_network), android.widget.Toast.LENGTH_SHORT).show(); return@TextButton }
                scope.launch { runCatching { Cloud.unfriend(ctx, f.p.uid) }; reload() } }) { Text(stringResource(R.string.friends_remove), color = Color(0xFFE53935)) } },
            dismissButton = { androidx.compose.material3.TextButton({ confirmRemove = null }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

@Composable
private fun SmallBtn(text: String, color: Color, onClick: () -> Unit) {
    Box(Modifier.size(40.dp).background(color, CircleShape).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(text, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
    }
}
