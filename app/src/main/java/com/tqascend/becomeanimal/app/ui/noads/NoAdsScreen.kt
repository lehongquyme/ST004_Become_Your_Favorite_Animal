package com.tqascend.becomeanimal.app.ui.noads

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.tqascend.becomeanimal.app.R
import com.tqascend.becomeanimal.app.data.Account
import com.tqascend.becomeanimal.app.data.Cloud
import com.tqascend.becomeanimal.app.ui.common.AutoSizeText
import com.tqascend.becomeanimal.app.ui.common.GameTopBar
import com.tqascend.becomeanimal.app.util.Analytics
import com.tqascend.becomeanimal.app.util.NoAds
import com.tqascend.becomeanimal.app.util.TownPrefs
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val Ink = Color(0xFF311B92)
private val HeroBrush = Brush.linearGradient(listOf(Color(0xFF7C4DFF), Color(0xFFB04DFF), Color(0xFFFF6E9C)))
private val CtaBrush = Brush.horizontalGradient(listOf(Color(0xFF7C4DFF), Color(0xFFFF4F9A)))

/** Kiểu dáng từng gói: màu, biểu tượng. */
private val tierColors = listOf(Color(0xFF00ACC1), Color(0xFF7C4DFF), Color(0xFFFF9800))
private val tierEmoji = listOf("⚡", "🔥", "👑")

/**
 * Màn "Tắt quảng cáo": đổi 💎 điểm (scores/{uid}) lấy thời gian không quảng cáo.
 * Chỉ tắt quảng cáo xen giữa / banner / native / mở app — video tự chọn xem để nhận xu vẫn còn.
 */
@Composable
fun NoAdsScreen(onBack: () -> Unit, onLogin: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    // đọc lại khi quay về màn (vừa đăng nhập xong / điểm vừa đồng bộ)
    var tick by remember { mutableIntStateOf(0) }
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) tick++ }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    val logged = remember(tick) { Account.isLoggedIn(ctx) }
    var points by remember(tick) { mutableIntStateOf(TownPrefs.points(ctx)) }
    var until by remember(tick) { mutableLongStateOf(NoAds.until(ctx)) }
    val packs = NoAds.packs
    // mặc định chọn gói lớn nhất đủ điểm; chưa đủ gói nào thì chọn gói "Phổ biến"
    var selected by remember { mutableIntStateOf(packs.indexOfLast { it.cost <= TownPrefs.points(ctx) }.takeIf { it >= 0 } ?: 1.coerceAtMost(packs.lastIndex)) }
    var busy by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    var success by remember { mutableStateOf(false) }

    val now = System.currentTimeMillis()
    val active = until > now
    val fmt = remember { java.text.SimpleDateFormat("HH:mm dd/MM/yyyy", java.util.Locale.getDefault()) }
    val baseRate = packs.first().cost.toFloat() / packs.first().days
    val saves = packs.map { ((1f - it.cost / (it.days * baseRate)) * 100).roundToInt().coerceAtLeast(0) }
    val bestSave = saves.indices.maxByOrNull { saves[it] } ?: -1
    val pk = packs[selected]
    val enough = points >= pk.cost

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFFEFE6FF), Color(0xFFFFF0F6)))), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 600.dp).fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)
        ) {
            GameTopBar(stringResource(R.string.noads_title), onBack)

            // ── thẻ chính ──
            Box(Modifier.fillMaxWidth().shadow(12.dp, RoundedCornerShape(28.dp)).clip(RoundedCornerShape(28.dp)).background(HeroBrush)) {
                Text("✨", fontSize = 18.sp, color = Color.White.copy(alpha = 0.7f), modifier = Modifier.align(Alignment.BottomEnd).padding(end = 70.dp, bottom = 18.dp))
                Column(Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(76.dp).background(Color.White.copy(alpha = 0.22f), CircleShape), contentAlignment = Alignment.Center) {
                            Text("🛡️", fontSize = 42.sp)
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.noads_hero_title), fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                            Spacer(Modifier.height(2.dp))
                            Text(stringResource(R.string.noads_hero_sub), fontSize = 13.sp, color = Color.White.copy(alpha = 0.92f))
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.noads_balance), fontSize = 12.sp, color = Color.White.copy(alpha = 0.85f))
                            Text("💎 $points", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                        }
                        if (active) {
                            val left = until - now
                            Column(
                                Modifier.background(Color.White, RoundedCornerShape(18.dp)).padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.End
                            ) {
                                Text(
                                    "✅ " + stringResource(R.string.noads_left, (left / 86_400_000L).toInt(), ((left % 86_400_000L) / 3_600_000L).toInt()),
                                    fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF2E7D32)
                                )
                                Text(fmt.format(java.util.Date(until)), fontSize = 11.sp, color = Color(0xFF66BB6A))
                            }
                        }
                    }
                }
            }

            // ── chọn gói ──
            Spacer(Modifier.height(22.dp))
            Text(stringResource(R.string.noads_pick), fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Ink)
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                packs.forEachIndexed { i, p ->
                    val badge = when {
                        i == 1 -> stringResource(R.string.noads_popular)
                        i == bestSave && saves[i] > 0 -> stringResource(R.string.noads_save, saves[i])
                        else -> null
                    }
                    PackTile(
                        days = p.days, cost = p.cost, color = tierColors[i % tierColors.size], emoji = tierEmoji[i % tierEmoji.size],
                        badge = badge, selected = i == selected, enough = points >= p.cost,
                        modifier = Modifier.weight(1f)
                    ) { selected = i }
                }
            }

            // ── nút đổi ──
            Spacer(Modifier.height(18.dp))
            val ctaOn = !busy && (!logged || enough)
            Box(
                Modifier.fillMaxWidth().heightIn(min = 58.dp).shadow(if (ctaOn) 8.dp else 0.dp, RoundedCornerShape(29.dp)).clip(RoundedCornerShape(29.dp))
                    .background(if (ctaOn) CtaBrush else SolidColor(Color(0xFFD7CCE8)))
                    .clickable(enabled = ctaOn) { if (!logged) onLogin() else confirm = true }
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                if (busy) CircularProgressIndicator(Modifier.size(26.dp), color = Color.White, strokeWidth = 3.dp)
                else Text(
                    when {
                        !logged -> stringResource(R.string.acc_title)
                        enough -> stringResource(R.string.noads_redeem_btn, pk.cost)
                        else -> stringResource(R.string.noads_not_enough, pk.cost - points)
                    },
                    fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, textAlign = TextAlign.Center
                )
            }

            // ── quyền lợi ──
            Spacer(Modifier.height(22.dp))
            Column(Modifier.fillMaxWidth().shadow(3.dp, RoundedCornerShape(24.dp)).background(Color.White, RoundedCornerShape(24.dp)).padding(18.dp)) {
                Text(stringResource(R.string.noads_benefits_title), fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = Ink)
                Spacer(Modifier.height(10.dp))
                Benefit("🚫", stringResource(R.string.noads_b_inter), Color(0xFF7C4DFF))
                Benefit("🧹", stringResource(R.string.noads_b_banner), Color(0xFFFF4F9A))
                Benefit("🚀", stringResource(R.string.noads_b_open), Color(0xFF00ACC1))
                Benefit("🎁", stringResource(R.string.noads_note), Color(0xFFFF9800), check = false)
            }

            // ── cách kiếm điểm ──
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth().background(Color(0xFFFFF8E1), RoundedCornerShape(20.dp)).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("💡", fontSize = 26.sp)
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.noads_earn_hint), fontSize = 13.sp, color = Color(0xFF6D4C41), modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(32.dp))
            Spacer(Modifier.navigationBarsPadding())
        }
    }

    if (confirm) FancyDialog(
        emoji = tierEmoji[selected % tierEmoji.size], title = stringResource(R.string.noads_title),
        text = stringResource(R.string.noads_confirm, daysText(pk.days), pk.cost),
        ok = stringResource(R.string.noads_redeem_btn, pk.cost), cancel = stringResource(R.string.cancel),
        onCancel = { confirm = false }
    ) {
        confirm = false
        if (!com.tqascend.becomeanimal.app.util.Net.isOnline(ctx)) {
            Toast.makeText(ctx, ctx.getString(R.string.acc_err_network), Toast.LENGTH_SHORT).show()
            return@FancyDialog
        }
        busy = true
        scope.launch {
            val r = runCatching { Cloud.redeemNoAds(ctx, pk) }
            busy = false
            points = TownPrefs.points(ctx)
            r.onSuccess {
                until = it; success = true
                Analytics.log("noads_redeem_${pk.days}d")
            }.onFailure { e ->
                val msg = if (e is Cloud.NotEnoughPoints) R.string.noads_not_enough_short else R.string.acc_err_network
                Toast.makeText(ctx, ctx.getString(msg), Toast.LENGTH_LONG).show()
            }
        }
    }
    if (success) FancyDialog(
        emoji = "🎉", title = stringResource(R.string.noads_done),
        text = stringResource(R.string.noads_active, fmt.format(java.util.Date(until))),
        ok = stringResource(R.string.ok), cancel = null, onCancel = { success = false }
    ) { success = false }
}

@Composable
private fun daysText(days: Int): String =
    if (days == 1) stringResource(R.string.noads_1day) else stringResource(R.string.noads_days, days)

@Composable
private fun PackTile(
    days: Int, cost: Int, color: Color, emoji: String, badge: String?, selected: Boolean, enough: Boolean,
    modifier: Modifier, onClick: () -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    Box(modifier.fillMaxHeight()) {
        Column(
            Modifier.fillMaxSize().padding(top = 12.dp)
                .shadow(if (selected) 10.dp else 2.dp, shape).clip(shape)
                .background(if (selected) Brush.verticalGradient(listOf(lerp(color, Color.White, 0.2f), color)) else SolidColor(Color.White))
                .border(2.dp, if (selected) Color.Transparent else color.copy(alpha = 0.25f), shape)
                .clickable(onClick = onClick)
                .padding(start = 8.dp, end = 8.dp, top = 20.dp, bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(48.dp).background(if (selected) Color.White.copy(alpha = 0.25f) else color.copy(alpha = 0.12f), CircleShape),
                    contentAlignment = Alignment.Center
                ) { Text(emoji, fontSize = 26.sp) }
                Spacer(Modifier.height(8.dp))
                Text("$days", fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, color = if (selected) Color.White else color)
                Text(
                    daysText(days).replace("$days", "").trim(), fontSize = 14.sp, fontWeight = FontWeight.Bold,
                    color = if (selected) Color.White.copy(alpha = 0.95f) else Ink, textAlign = TextAlign.Center
                )
            }
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier.fillMaxWidth().background(if (selected) Color.White else color.copy(alpha = 0.12f), RoundedCornerShape(14.dp)).padding(vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                AutoSizeText(
                    (if (enough) "💎 " else "🔒 ") + cost, maxSize = 15.sp, minSize = 10.sp,
                    color = if (enough) color else Color(0xFF9E9E9E), fontWeight = FontWeight.ExtraBold
                )
            }
        }
        if (badge != null) Box(
            Modifier.align(Alignment.TopCenter).padding(horizontal = 6.dp)
                .background(Brush.horizontalGradient(listOf(Color(0xFFFF4F9A), Color(0xFFFF7043))), RoundedCornerShape(12.dp))
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) { AutoSizeText(badge, maxSize = 11.sp, minSize = 8.sp, color = Color.White, fontWeight = FontWeight.ExtraBold) }
    }
}

@Composable
private fun Benefit(emoji: String, text: String, color: Color, check: Boolean = true) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(38.dp).background(color.copy(alpha = 0.13f), CircleShape), contentAlignment = Alignment.Center) { Text(emoji, fontSize = 19.sp) }
        Spacer(Modifier.width(12.dp))
        Text(text, fontSize = 14.sp, fontWeight = if (check) FontWeight.SemiBold else FontWeight.Normal,
            color = if (check) Ink else Color(0xFF757575), modifier = Modifier.weight(1f))
        if (check) Text("✓", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF43A047))
    }
}

/** Hộp thoại bo tròn cùng phong cách màn (thay AlertDialog mặc định). */
@Composable
private fun FancyDialog(emoji: String, title: String, text: String, ok: String, cancel: String?, onCancel: () -> Unit, onOk: () -> Unit) {
    Dialog(onDismissRequest = onCancel) {
        Column(
            Modifier.widthIn(max = 420.dp).fillMaxWidth().background(Color.White, RoundedCornerShape(28.dp)).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(Modifier.size(84.dp).background(Brush.linearGradient(listOf(Color(0xFFEDE7FF), Color(0xFFFFE3EF))), CircleShape), contentAlignment = Alignment.Center) {
                Text(emoji, fontSize = 44.sp)
            }
            Spacer(Modifier.height(12.dp))
            Text(title, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Ink, textAlign = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            Text(text, fontSize = 15.sp, color = Color(0xFF616161), textAlign = TextAlign.Center)
            Spacer(Modifier.height(20.dp))
            Box(
                Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(26.dp)).background(CtaBrush).clickable(onClick = onOk).padding(10.dp),
                contentAlignment = Alignment.Center
            ) { Text(ok, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, textAlign = TextAlign.Center) }
            if (cancel != null) Text(
                cancel, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFF9E9E9E),
                modifier = Modifier.padding(top = 8.dp).clip(RoundedCornerShape(16.dp)).clickable(onClick = onCancel).padding(horizontal = 20.dp, vertical = 10.dp)
            )
        }
    }
}
