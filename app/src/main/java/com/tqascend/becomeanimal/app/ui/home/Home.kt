package com.tqascend.becomeanimal.app.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.tqascend.becomeanimal.app.R
import com.tqascend.becomeanimal.app.model.Animals
import com.tqascend.becomeanimal.app.ui.common.AppBarButton
import com.tqascend.becomeanimal.app.ui.common.AppBarShell
import com.tqascend.becomeanimal.app.ui.common.AppBarTitle
import com.tqascend.becomeanimal.app.ui.common.AppPrimary
import com.tqascend.becomeanimal.app.ui.common.ParentGate
import com.tqascend.becomeanimal.app.ui.common.RateDialog
import com.tqascend.becomeanimal.app.ui.common.RateState
import com.tqascend.becomeanimal.app.ui.common.rememberActivity
import com.tqascend.becomeanimal.app.util.AppPrefs
import com.tqascend.becomeanimal.app.util.CheckIn
import com.tqascend.becomeanimal.app.util.TrustedTime
import androidx.compose.foundation.border
import com.tqascend.becomeanimal.app.util.RateHelper
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(onNavigate: (String) -> Unit) {
    val ctx = LocalContext.current
    val activity = rememberActivity()
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var rated by remember { mutableStateOf(AppPrefs.isRated(ctx)) }
    var myAnimalId by remember { mutableStateOf(AppPrefs.myAnimal(ctx)) }
    var collectedCount by remember { mutableIntStateOf(AppPrefs.collected(ctx).size) }
    // làm quiz / lưu ảnh xong quay lại Home thì cập nhật con vật của bạn và bộ sưu tập
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        myAnimalId = AppPrefs.myAnimal(ctx)
        collectedCount = AppPrefs.collected(ctx).size
    }
    var gate by remember { mutableStateOf<(() -> Unit)?>(null) }
    val myAnimal = Animals.byId(myAnimalId)
    var showRate by remember { mutableStateOf<(RateState) -> Unit>({}) }
    var rateOpen by remember { mutableStateOf(false) }
    fun openRate(after: (RateState) -> Unit) {
        showRate = { st -> rateOpen = false; rated = AppPrefs.isRated(ctx); after(st) }
        rateOpen = true
    }

    // Back: đóng menu; nếu không thì thoát app, cứ mỗi lần back thứ 2 (khi chưa đánh giá) hiện hộp thoại Rate trước
    BackHandler {
        if (drawer.isOpen) scope.launch { drawer.close() }
        else {
            val count = AppPrefs.backCount(ctx) + 1
            AppPrefs.setBackCount(ctx, count)
            if (!AppPrefs.isRated(ctx) && count % 2 == 0) openRate { activity.finishAffinity() }
            else activity.finishAffinity()
        }
    }

    ModalNavigationDrawer(
        drawerState = drawer,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = Color(0xFFF6F1FF),
                drawerShape = RoundedCornerShape(topEnd = 0.dp, bottomEnd = 32.dp),
                windowInsets = WindowInsets(0, 0, 0, 0),
                modifier = Modifier.widthIn(max = 320.dp)
            ) {
                Column(Modifier.fillMaxHeight()) {
                    Column(
                        Modifier.fillMaxWidth()
                            .background(Brush.linearGradient(listOf(Color(0xFF7C4DFF), Color(0xFF512DA8))), RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
                            .statusBarsPadding()
                            .padding(24.dp)
                    ) {
                        Box(Modifier.size(72.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
                            Text(myAnimal?.emoji ?: "🦊", fontSize = 40.sp)
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(stringResource(R.string.app_name), fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                        Text(stringResource(R.string.drawer_tagline), fontSize = 13.sp, color = Color.White.copy(alpha = 0.9f))
                    }
                    Spacer(Modifier.height(20.dp))
                    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        // Cổng phụ huynh trước mọi thao tác đưa ra ngoài app (COPPA / Google Play Families)
                        if (!rated) DrawerItem("⭐", stringResource(R.string.drawer_rate), Color(0xFFFFB300)) { scope.launch { drawer.close() }; gate = { openRate { } } }
                        DrawerItem("📤", stringResource(R.string.drawer_share), Color(0xFFEC407A)) { scope.launch { drawer.close() }; gate = { RateHelper.shareApp(activity) } }
                        DrawerItem("🌐", stringResource(R.string.drawer_language), Color(0xFF42A5F5)) { scope.launch { drawer.close() }; onNavigate("language") }
                        DrawerItem("🔒", stringResource(R.string.drawer_policy), Color(0xFF66BB6A)) { scope.launch { drawer.close() }; gate = { RateHelper.openPolicy(activity) } }
                    }
                    Spacer(Modifier.weight(1f))
                    Text(stringResource(R.string.drawer_version), fontSize = 12.sp, color = Color(0xFF9E9E9E), modifier = Modifier.align(Alignment.CenterHorizontally).navigationBarsPadding().padding(20.dp))
                }
            }
        }
    ) {
        Column(
            Modifier.fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFFE1D5FF), Color(0xFFF6F1FF))))
                .safeDrawingPadding().padding(horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
                AppBarShell(
                    Modifier.padding(horizontal = 8.dp),
                    left = { AppBarButton(Icons.Default.Menu, "Menu") { scope.launch { drawer.open() } } },
                    center = { AppBarTitle(stringResource(R.string.home_title), Color(0xFF4527A0)) },
                    right = { HomeAvatar { onNavigate("account") } }
                )
                LazyVerticalGrid(
                    GridCells.Adaptive(150.dp),
                    contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 140.dp),   // chừa chỗ cho native ở đáy
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        MyAnimalBanner(
                            emoji = myAnimal?.emoji, name = myAnimal?.let { stringResource(it.nameRes) },
                            title = myAnimal?.let { stringResource(it.titleRes) }, color = myAnimal?.color ?: AppPrimary,
                            onQuiz = { onNavigate("quiz") }, onSelfie = { onNavigate("selfie") }
                        )
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) { CheckInCard() }
                    item(span = { GridItemSpan(maxLineSpan) }) { TownCard { onNavigate("town") } }
                    item(span = { GridItemSpan(maxLineSpan) }) { RankNoAdsRow(onAccount = { onNavigate("account") }, onNoAds = { onNavigate("noads") }) }
                    item(span = { GridItemSpan(maxLineSpan) }) { FriendsChatCard { onNavigate("friends") } }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        CollectionBar(collectedCount, Animals.all.size) { onNavigate("animals") }
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        HomeCardGrid(
                            listOf(
                                HomeCardData("🔮", stringResource(R.string.t_quiz), stringResource(R.string.hint_quiz), Color(0xFF7C4DFF)) { onNavigate("quiz") },
                                HomeCardData("📸", stringResource(R.string.t_selfie), stringResource(R.string.hint_selfie), Color(0xFFEC407A)) { onNavigate("selfie") },
                                HomeCardData("🐾", stringResource(R.string.t_animals), stringResource(R.string.hint_animals), Color(0xFF26A69A)) { onNavigate("animals") },
                                HomeCardData("🖼️", stringResource(R.string.t_gallery), stringResource(R.string.hint_gallery), Color(0xFFFFA726)) { onNavigate("gallery") }
                            )
                        )
                    }
                }
            }
        }
    }
    if (rateOpen) RateDialog(activity, showRate)
    gate?.let { action -> ParentGate(onPass = { gate = null; action() }, onCancel = { gate = null }) }
}

@Composable
private fun TownCard(onClick: () -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    Box(
        Modifier.fillMaxWidth().heightIn(min = 150.dp).shadow(8.dp, shape).clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFF81D4FA), Color(0xFF9CCC65))))
            .clickable(onClick = onClick)
    ) {
        Text("🌳", fontSize = 44.sp, modifier = Modifier.align(Alignment.TopEnd).padding(10.dp))
        Text("🏡", fontSize = 52.sp, modifier = Modifier.align(Alignment.BottomEnd).padding(end = 70.dp, bottom = 8.dp))
        Text("🐰🐼🦊", fontSize = 30.sp, modifier = Modifier.align(Alignment.BottomEnd).padding(end = 14.dp, bottom = 10.dp))
        Column(Modifier.align(Alignment.CenterStart).padding(18.dp).fillMaxWidth(0.62f)) {
            Text(stringResource(R.string.t_town), fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
            Text(stringResource(R.string.hint_town), fontSize = 13.sp, color = Color.White)
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.town_play), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2E7D32),
                modifier = Modifier.background(Color.White, RoundedCornerShape(16.dp)).padding(horizontal = 14.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun CollectionBar(have: Int, total: Int, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier.fillMaxWidth().shadow(3.dp, shape).background(Color.White, shape).clip(shape).clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("🏆", fontSize = 28.sp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.collect_progress, have, total), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFF4527A0))
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { have.toFloat() / total },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                color = Color(0xFFFFB300), trackColor = Color(0xFFEDE7F6)
            )
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.collect_hint), fontSize = 12.sp, color = Color(0xFF757575))
        }
    }
}

@Composable
private fun MyAnimalBanner(emoji: String?, name: String?, title: String?, color: Color, onQuiz: () -> Unit, onSelfie: () -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    Row(
        Modifier.fillMaxWidth().shadow(6.dp, shape).clip(shape)
            .background(Brush.horizontalGradient(listOf(color, lerp(color, Color.White, 0.35f))))
            .clickable(onClick = if (emoji == null) onQuiz else onSelfie)
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(84.dp).background(Color.White.copy(alpha = 0.35f), CircleShape), contentAlignment = Alignment.Center) {
            Text(emoji ?: "❔", fontSize = 50.sp)
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            if (name == null) {
                Text(stringResource(R.string.banner_new_title), fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                Text(stringResource(R.string.banner_new_desc), fontSize = 13.sp, color = Color.White.copy(alpha = 0.95f))
            } else {
                Text(stringResource(R.string.banner_you_are), fontSize = 13.sp, color = Color.White.copy(alpha = 0.95f))
                Text(name, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                if (title != null) Text(title, fontSize = 13.sp, color = Color.White.copy(alpha = 0.95f))
            }
            Spacer(Modifier.height(8.dp))
            Text(
                if (name == null) stringResource(R.string.banner_start) else stringResource(R.string.banner_become),
                fontSize = 14.sp, fontWeight = FontWeight.Bold, color = color,
                modifier = Modifier.background(Color.White, RoundedCornerShape(16.dp)).padding(horizontal = 14.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun DrawerItem(emoji: String, label: String, color: Color, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().shadow(3.dp, RoundedCornerShape(18.dp)).background(Color.White, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp)).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(42.dp).background(color.copy(alpha = 0.18f), CircleShape), contentAlignment = Alignment.Center) { Text(emoji, fontSize = 22.sp) }
        Spacer(Modifier.width(14.dp))
        Text(label, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF311B92), modifier = Modifier.weight(1f))
        Text("›", fontSize = 26.sp, color = Color(0xFFBDBDBD))
    }
}

private class HomeCardData(val emoji: String, val title: String, val hint: String, val color: Color, val onClick: () -> Unit)

/**
 * Lưới thẻ chức năng: 2 cột ở điện thoại, 3–4 cột ở tablet. Thẻ cao theo nội dung (không cố định tỉ lệ
 * nên chữ dài/bản dịch dài không bị cắt), và các thẻ cùng hàng luôn cao bằng nhau.
 */
@Composable
private fun HomeCardGrid(cards: List<HomeCardData>) {
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cols = ((maxWidth.value + 16) / (160 + 16)).toInt().coerceIn(2, 4)
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            cards.chunked(cols).forEach { row ->
                Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    row.forEach { c -> Box(Modifier.weight(1f).fillMaxHeight()) { HomeCard(c.emoji, c.title, c.hint, c.color, c.onClick) } }
                    repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun HomeCard(emoji: String, title: String, hint: String, color: Color, onClick: () -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    Column(
        Modifier.fillMaxWidth().fillMaxHeight().defaultMinSize(minHeight = 200.dp).shadow(8.dp, shape).clip(shape)
            .background(Brush.verticalGradient(listOf(lerp(color, Color.White, 0.18f), color)))
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Box(Modifier.size(80.dp).background(Color.White.copy(alpha = 0.28f), CircleShape), contentAlignment = Alignment.Center) {
            Text(emoji, fontSize = 46.sp)
        }
        Spacer(Modifier.height(10.dp))
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, textAlign = TextAlign.Center)
        Spacer(Modifier.height(2.dp))
        Text(hint, fontSize = 12.sp, color = Color.White.copy(alpha = 0.92f), textAlign = TextAlign.Center)
    }
}

/**
 * Hai ô ngay trên Home: Bảng xếp hạng và Tắt quảng cáo — không phải mở menu trượt mới thấy.
 * Xếp hạng: đã đăng nhập + có mạng thì mở bảng ngay tại Home; chưa đăng nhập thì sang màn tài khoản.
 */
@Composable
private fun RankNoAdsRow(onAccount: () -> Unit, onNoAds: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(owner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) tick++ }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    @Suppress("UNUSED_EXPRESSION") com.tqascend.becomeanimal.app.util.NoAds.changes.intValue
    val logged = remember(tick) { com.tqascend.becomeanimal.app.data.Account.isLoggedIn(ctx) }
    val xp = remember(tick) { com.tqascend.becomeanimal.app.util.TownPrefs.xp(ctx) }
    val points = remember(tick) { com.tqascend.becomeanimal.app.util.TownPrefs.points(ctx) }
    val noAdsUntil = com.tqascend.becomeanimal.app.util.NoAds.until(ctx)
    val noAdsOn = noAdsUntil > System.currentTimeMillis()
    var board by remember { mutableStateOf(false) }

    Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        MiniCard(
            "🏆", stringResource(R.string.lb_title),
            if (logged) stringResource(R.string.level_n, com.tqascend.becomeanimal.app.util.Levels.of(xp)) + " · ⭐ $xp" else stringResource(R.string.acc_title),
            listOf(Color(0xFFFFB300), Color(0xFFFF7043)), Modifier.weight(1f)
        ) {
            when {
                !logged -> onAccount()
                !com.tqascend.becomeanimal.app.util.Net.isOnline(ctx) ->
                    android.widget.Toast.makeText(ctx, ctx.getString(R.string.acc_err_network), android.widget.Toast.LENGTH_SHORT).show()
                else -> board = true
            }
        }
        MiniCard(
            "🛡️", stringResource(R.string.noads_title),
            if (noAdsOn) "✅ " + java.text.SimpleDateFormat("dd/MM", java.util.Locale.getDefault()).format(java.util.Date(noAdsUntil))
            else stringResource(R.string.points_n, points),
            listOf(Color(0xFF7C4DFF), Color(0xFFFF6E9C)), Modifier.weight(1f), onClick = onNoAds
        )
    }
    if (board) {
        var friendIds by remember { mutableStateOf<Set<String>>(emptySet()) }
        LaunchedEffect(Unit) {
            runCatching { com.tqascend.becomeanimal.app.data.Cloud.friends(ctx) }.onSuccess { l -> friendIds = l.map { it.p.uid }.toSet() }
        }
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { board = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            com.tqascend.becomeanimal.app.ui.town.LeaderboardPanel(
                myUid = com.tqascend.becomeanimal.app.data.FirebaseHub.auth(ctx)?.currentUser?.uid,
                friendIds = friendIds, onClose = { board = false }
            )
        }
    }
}

/** Thẻ "Bạn bè & Tin nhắn" ngoài Home: số bạn đang online + số tin chưa đọc. */
@Composable
private fun FriendsChatCard(onClick: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(owner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) tick++ }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    val logged = remember(tick) { com.tqascend.becomeanimal.app.data.Account.isLoggedIn(ctx) }
    var unread by remember { mutableIntStateOf(0) }
    var requests by remember { mutableIntStateOf(0) }
    var online by remember { mutableIntStateOf(0) }
    if (logged) {
        androidx.compose.runtime.DisposableEffect(Unit) {
            val stop = com.tqascend.becomeanimal.app.data.Cloud.listenInbox(ctx) { m -> unread = m.values.count { !it.read } }
            onDispose { stop() }
        }
        LaunchedEffect(tick) {
            runCatching { requests = com.tqascend.becomeanimal.app.data.Cloud.requests(ctx).size }
            runCatching { online = com.tqascend.becomeanimal.app.data.Cloud.friends(ctx).count { it.online } }
        }
    }
    val sub = when {
        !logged -> stringResource(R.string.acc_title)
        unread > 0 -> stringResource(R.string.fr_unread_n, unread)
        requests > 0 -> stringResource(R.string.fr_req_n, requests)
        online > 0 -> stringResource(R.string.fr_online_n, online)
        else -> stringResource(R.string.fr_card_sub)
    }
    Box {
        MiniCard("💬", stringResource(R.string.fr_title), sub, listOf(Color(0xFF26C6DA), Color(0xFF5C6BC0)), Modifier.fillMaxWidth(), onClick)
        val badge = unread + requests
        if (badge > 0) Text(
            if (badge > 99) "99+" else "$badge", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = Color.White,
            modifier = Modifier.align(Alignment.TopEnd).padding(10.dp)
                .background(Color(0xFFFF1744), androidx.compose.foundation.shape.CircleShape).padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun MiniCard(emoji: String, title: String, sub: String, colors: List<Color>, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Box(modifier.fillMaxHeight().shadow(6.dp, shape).clip(shape).background(Brush.linearGradient(colors)).clickable(onClick = onClick)) {
        Row(Modifier.fillMaxSize().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(46.dp).background(Color.White.copy(alpha = 0.25f), CircleShape), contentAlignment = Alignment.Center) { Text(emoji, fontSize = 24.sp) }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                Text(sub, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.95f))
            }
        }
    }
}

/** Ảnh đại diện góc phải Home: đã đăng nhập thì hiện con vật + cấp, bấm vào để sửa hồ sơ; chưa thì mời đăng nhập. */
@Composable
private fun HomeAvatar(onClick: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    // đọc lại mỗi khi quay về Home (vừa sửa hồ sơ / đăng nhập / lên cấp trong Thị trấn)
    var tick by remember { mutableIntStateOf(0) }
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(owner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) tick++ }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    val logged = remember(tick) { com.tqascend.becomeanimal.app.data.Account.isLoggedIn(ctx) }
    val animal = remember(tick) { com.tqascend.becomeanimal.app.util.TownPrefs.animal(ctx) }
    val acc = remember(tick) { com.tqascend.becomeanimal.app.util.TownPrefs.equipped(ctx) }
    val level = remember(tick) { com.tqascend.becomeanimal.app.util.Levels.of(com.tqascend.becomeanimal.app.util.TownPrefs.xp(ctx)) }
    // to bằng nút action bar (+4dp vì có viền), tablet tự to theo
    val sz = com.tqascend.becomeanimal.app.ui.common.appBarMetrics().button.value.toInt() + 4
    // không clip ô ngoài, để huy hiệu cấp và phụ kiện (lòi ra ngoài vòng tròn) không bị cắt
    Box(Modifier.clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null, onClick = onClick)) {
        if (logged) com.tqascend.becomeanimal.app.ui.account.ProfileAvatar(animal, acc, sz, level)
        else Box(Modifier.size(sz.dp).shadow(3.dp, CircleShape).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
            Text("👤", fontSize = (sz / 2).sp)
        }
    }
}

/** Điểm danh hằng ngày: nút "Điểm danh ngày n/7 · +💎" và hàng 7 ô chuỗi, ô 7 là hộp quà. */
@Composable
private fun CheckInCard() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val day by CheckIn.day.collectAsState()
    val streak by CheckIn.streak.collectAsState()
    // cập nhật "hôm nay" mỗi phút (qua nửa đêm theo giờ server thì nút sáng lại)
    var today by remember { mutableLongStateOf(TrustedTime.dayIndex()) }
    LaunchedEffect(Unit) {
        CheckIn.load(ctx)
        while (true) { kotlinx.coroutines.delay(60_000); today = TrustedTime.dayIndex() }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { today = TrustedTime.dayIndex(); scope.launch { CheckIn.load(ctx) } }
    var busy by remember { mutableStateOf(false) }
    val done = day >= today
    // ngày đang hiển thị: hôm nay đã điểm danh → streak; hôm qua có → lần tới là streak+1; bỏ lỡ → về 0
    val shown = when { done -> streak; day == today - 1 -> streak % CheckIn.STREAK_DAYS; else -> 0 }
    val nextDay = shown + 1
    val shape = RoundedCornerShape(24.dp)
    Column(
        Modifier.fillMaxWidth().shadow(5.dp, shape).background(Color.White, shape).padding(horizontal = 12.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            Modifier.shadow(if (done) 0.dp else 5.dp, CircleShape)
                .background(if (done) Brush.horizontalGradient(listOf(Color(0xFFE8F5E9), Color(0xFFE8F5E9)))
                    else Brush.horizontalGradient(listOf(Color(0xFF66BB6A), Color(0xFF26A69A))), CircleShape)
                .clip(CircleShape)
                .clickable(enabled = !done && !busy) {
                    busy = true
                    com.tqascend.becomeanimal.app.util.Analytics.log("home_click_checkin")
                    scope.launch {
                        val r = CheckIn.checkIn(ctx)
                        busy = false
                        val msg = when (r) {
                            is CheckIn.Result.Ok ->
                                if (r.streak == CheckIn.STREAK_DAYS) ctx.getString(R.string.checkin_ok_bonus, r.points)
                                else ctx.getString(R.string.checkin_ok, r.points)
                            CheckIn.Result.Already -> ctx.getString(R.string.checkin_done)
                            CheckIn.Result.NeedNetwork -> ctx.getString(R.string.checkin_net)
                            CheckIn.Result.Failed -> ctx.getString(R.string.checkin_time)
                        }
                        android.widget.Toast.makeText(ctx, msg, android.widget.Toast.LENGTH_LONG).show()
                    }
                }
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (busy) CircularProgressIndicator(Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
            else Text(if (done) "✅" else "📅", fontSize = 16.sp)
            Spacer(Modifier.width(8.dp))
            Text(
                if (done) stringResource(R.string.checkin_done) else stringResource(R.string.checkin_btn_day, nextDay, CheckIn.pointsFor(nextDay)),
                fontSize = 14.sp, fontWeight = FontWeight.ExtraBold,
                color = if (done) Color(0xFF2E7D32) else Color.White, maxLines = 1
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            for (d in 1..CheckIn.STREAK_DAYS) {
                val got = d <= shown
                val gift = d == CheckIn.STREAK_DAYS
                Box(
                    Modifier.size(if (gift) 36.dp else 30.dp)
                        .background(when { got -> Color(0xFF43A047); gift -> Color(0xFFFFE082); else -> Color.White }, CircleShape)
                        .border(1.5.dp, if (got) Color(0xFF2E7D32) else if (gift) Color(0xFFFFA000) else Color(0xFFD1C4E9), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        when { got -> "✓"; gift -> "🎁"; else -> "$d" },
                        fontSize = if (gift && !got) 17.sp else 13.sp, fontWeight = FontWeight.ExtraBold,
                        color = if (got) Color.White else Color(0xFF7E57C2)
                    )
                }
            }
        }
        Text(stringResource(R.string.checkin_streak_hint, CheckIn.STREAK_DAYS, CheckIn.STREAK_BONUS),
            fontSize = 11.sp, color = Color(0xFF7E57C2), modifier = Modifier.padding(top = 6.dp), textAlign = TextAlign.Center)
    }
}
