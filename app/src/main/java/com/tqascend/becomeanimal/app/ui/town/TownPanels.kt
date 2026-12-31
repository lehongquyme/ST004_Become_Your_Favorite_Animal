package com.tqascend.becomeanimal.app.ui.town

import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tqascend.becomeanimal.app.R
import com.tqascend.becomeanimal.app.model.Accessories
import com.tqascend.becomeanimal.app.model.Animals
import com.tqascend.becomeanimal.app.model.Catch
import com.tqascend.becomeanimal.app.model.Catches
import com.tqascend.becomeanimal.app.model.Quests
import com.tqascend.becomeanimal.app.ui.common.AppPrimary
import com.tqascend.becomeanimal.app.ui.common.BigButton
import com.tqascend.becomeanimal.app.util.Analytics
import com.tqascend.becomeanimal.app.util.TownPrefs
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/** Khung chung cho các bảng: nền tối, thẻ trắng, tiêu đề + nút đóng. */
@Composable
internal fun PanelFrame(title: String, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)).pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier.padding(16.dp).widthIn(max = 520.dp).fillMaxWidth().shadow(10.dp, RoundedCornerShape(28.dp))
                .background(Color.White, RoundedCornerShape(28.dp)).padding(18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF311B92), modifier = Modifier.weight(1f))
                Box(
                    Modifier.size(40.dp).background(Color(0xFFEDE7F6), CircleShape).clip(CircleShape).clickable(onClick = onClose),
                    contentAlignment = Alignment.Center
                ) { Text("✕", fontSize = 18.sp, color = Color(0xFF4527A0)) }
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

// ── Câu cá: bấm đúng lúc kim nằm trong vùng xanh ────────────────────────────
@Composable
fun FishingGame(onCatch: (Catch) -> Unit, onClose: () -> Unit) {
    var zoneStart by remember { mutableFloatStateOf(Random.nextFloat() * 0.7f) }
    var zoneWidth by remember { mutableFloatStateOf(0.22f) }
    var t by remember { mutableFloatStateOf(0f) }
    var speed by remember { mutableFloatStateOf(1.2f) }
    var result by remember { mutableStateOf<Catch?>(null) }
    var missed by remember { mutableStateOf(false) }
    var paused by remember { mutableStateOf(false) }
    val pop = remember { Animatable(1f) }
    val marker = (sin(t * speed) + 1f) / 2f

    LaunchedEffect(paused) {
        if (paused) return@LaunchedEffect
        var last = 0L
        while (true) withFrameNanos { now -> if (last != 0L) t += (now - last) / 1e9f * 2.5f; last = now }
    }
    LaunchedEffect(result, missed) {
        if (result != null || missed) {
            pop.snapTo(0.4f); pop.animateTo(1f, spring(dampingRatio = 0.4f))
            delay(1300)
            result = null; missed = false; paused = false
            zoneStart = Random.nextFloat() * (1f - zoneWidth)
        }
    }

    PanelFrame("🎣 " + stringResource(R.string.fish_title), onClose) {
        Box(
            Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(20.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF81D4FA), Color(0xFF0288D1)))),
            contentAlignment = Alignment.Center
        ) {
            when {
                result != null -> Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.scale(pop.value)) {
                    Text(result!!.emoji, fontSize = 72.sp)
                    Text("+${result!!.coins} 🪙", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                }
                missed -> Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.scale(pop.value)) {
                    Text("💨", fontSize = 64.sp)
                    Text(stringResource(R.string.fish_miss), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
                else -> Text("🎣", fontSize = 72.sp, modifier = Modifier.offset(y = (sin(t * 2f) * 6f).dp))
            }
        }
        Spacer(Modifier.height(16.dp))
        Canvas(Modifier.fillMaxWidth().height(36.dp)) {
            val r = CornerRadius(size.height / 2f)
            drawRoundRect(Color(0xFFE0E0E0), cornerRadius = r)
            drawRoundRect(Color(0xFF66BB6A), Offset(size.width * zoneStart, 0f), Size(size.width * zoneWidth, size.height), r)
            val x = size.width * marker
            drawRoundRect(Color(0xFFD84315), Offset(x - 5.dp.toPx(), -4.dp.toPx()), Size(10.dp.toPx(), size.height + 8.dp.toPx()), CornerRadius(5.dp.toPx()))
        }
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.fish_hint), fontSize = 13.sp, color = Color(0xFF757575), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(14.dp))
        BigButton(stringResource(R.string.fish_reel), {
            if (paused) return@BigButton
            paused = true
            if (marker in zoneStart..(zoneStart + zoneWidth)) {
                val c = Catches.random()
                result = c
                onCatch(c)
                Analytics.log("town_fish_catch")
                // trò chơi khó dần một chút
                speed = (speed + 0.1f).coerceAtMost(2.6f)
                zoneWidth = (zoneWidth - 0.01f).coerceAtLeast(0.12f)
            } else missed = true
        }, Modifier.fillMaxWidth(), color = Color(0xFF0288D1))
    }
}

// ── Hái quả: kéo giỏ hứng quả rơi trong 30 giây ─────────────────────────────
private class Fruit(val emoji: String, var x: Float, var y: Float, val speed: Float, val value: Int)

@Composable
fun FruitGame(onFinish: (Int) -> Unit, onDouble: (score: Int, done: () -> Unit) -> Unit, onClose: () -> Unit) {
    val duration = 30f
    var running by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    var doubled by remember { mutableStateOf(false) }
    var score by remember { mutableIntStateOf(0) }
    var left by remember { mutableFloatStateOf(duration) }
    var basketX by remember { mutableFloatStateOf(0.5f) }
    var frame by remember { mutableIntStateOf(0) }
    val fruits = remember { mutableListOf<Fruit>() }
    val kinds = listOf("🍎" to 1, "🍐" to 1, "🍊" to 1, "🍓" to 1, "🍌" to 1, "🍇" to 2, "🌟" to 5)

    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        var last = 0L
        var spawn = 0f
        while (left > 0f) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(0.05f)
                last = now
                left = (left - dt).coerceAtLeast(0f)
                spawn -= dt
                if (spawn <= 0f) {
                    val k = if (Random.nextInt(14) == 0) kinds.last() else kinds[Random.nextInt(kinds.size - 1)]
                    fruits += Fruit(k.first, 0.08f + Random.nextFloat() * 0.84f, -0.05f, 0.25f + Random.nextFloat() * 0.25f + (duration - left) * 0.008f, k.second)
                    spawn = 0.55f - (duration - left) * 0.008f
                }
                val it = fruits.iterator()
                while (it.hasNext()) {
                    val f = it.next()
                    f.y += f.speed * dt
                    if (f.y in 0.82f..0.95f && abs(f.x - basketX) < 0.11f) { score += f.value; it.remove() }
                    else if (f.y > 1.05f) it.remove()
                }
                frame++
            }
        }
        running = false
        finished = true
        fruits.clear()
        onFinish(score)
        Analytics.log("town_fruit_score", score.toString())
    }

    PanelFrame("🧺 " + stringResource(R.string.fruit_title), onClose) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("🍎 $score", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFFD84315))
            Text("⏱️ ${left.toInt()}s", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF4527A0))
        }
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier.fillMaxWidth().aspectRatio(0.8f).clip(RoundedCornerShape(20.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFFB3E5FC), Color(0xFFC5E1A5))))
                .pointerInput(Unit) {
                    detectDragGestures { change, _ -> change.consume(); basketX = (change.position.x / size.width).coerceIn(0.08f, 0.92f) }
                }
                .pointerInput(Unit) { detectTapGestures { p -> basketX = (p.x / size.width).coerceIn(0.08f, 0.92f) } }
        ) {
            Canvas(Modifier.fillMaxSize()) {
                @Suppress("UNUSED_EXPRESSION") frame   // đọc để vẽ lại mỗi khung hình
                val s = size.width * 0.11f
                for (f in fruits) emoji(f.emoji, f.x * size.width, f.y * size.height, s)
                emoji("🧺", basketX * size.width, size.height * 0.9f, size.width * 0.17f)
            }
            if (!running) Column(
                Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
            ) {
                if (finished) {
                    Text(stringResource(R.string.fruit_result, score), fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, textAlign = TextAlign.Center)
                    Text("+${if (doubled) score * 2 else score} 🪙", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFFE082))
                    if (score > 0 && !doubled) {
                        Spacer(Modifier.height(10.dp))
                        BigButton(stringResource(R.string.reward_double), { onDouble(score) { doubled = true } }, color = Color(0xFFFFA000))
                    }
                } else Text(stringResource(R.string.fruit_hint), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White, textAlign = TextAlign.Center, modifier = Modifier.padding(20.dp))
                Spacer(Modifier.height(16.dp))
                BigButton(stringResource(if (finished) R.string.fruit_again else R.string.fruit_start), {
                    score = 0; left = duration; finished = false; doubled = false; running = true
                }, color = Color(0xFF43A047))
            }
        }
    }
}

// ── Cửa hàng: mua đồ bằng xu kiếm trong game ────────────────────────────────
@Composable
fun ShopPanel(coins: Int, level: Int, onChanged: () -> Unit, onBought: () -> Unit, onFreeCoins: () -> Unit, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var owned by remember { mutableStateOf(TownPrefs.owned(ctx)) }
    var equipped by remember { mutableStateOf(TownPrefs.equipped(ctx)) }
    PanelFrame("🏪 " + stringResource(R.string.shop_title), onClose) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🪙 $coins", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF5D4037), modifier = Modifier.weight(1f))
            Text(
                stringResource(R.string.reward_free, FREE_COINS), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White,
                modifier = Modifier.background(Color(0xFFFFA000), RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onFreeCoins).padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
        Spacer(Modifier.height(10.dp))
        LazyVerticalGrid(GridCells.Adaptive(100.dp), Modifier.heightIn(max = 440.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(Accessories.all, key = { it.id }) { a ->
                val has = a.id in owned
                val on = a.id == equipped
                val locked = !has && level < a.minLevel
                Column(
                    Modifier.background(if (on) Color(0xFFEDE7F6) else Color(0xFFFAFAFA), RoundedCornerShape(18.dp))
                        .border(2.dp, if (on) AppPrimary else Color(0xFFEEEEEE), RoundedCornerShape(18.dp))
                        .clip(RoundedCornerShape(18.dp))
                        .clickable {
                            when {
                                locked -> Toast.makeText(ctx, ctx.getString(R.string.shop_locked, a.minLevel), Toast.LENGTH_SHORT).show()
                                has -> { val next = if (on) null else a.id; TownPrefs.equip(ctx, next); equipped = next; onChanged() }
                                TownPrefs.spend(ctx, a.price) -> {
                                    TownPrefs.addOwned(ctx, a.id); TownPrefs.equip(ctx, a.id)
                                    owned = TownPrefs.owned(ctx); equipped = a.id; onChanged(); onBought()
                                    Analytics.log("town_buy_${a.id}")
                                    Toast.makeText(ctx, ctx.getString(R.string.shop_bought), Toast.LENGTH_SHORT).show()
                                }
                                else -> Toast.makeText(ctx, ctx.getString(R.string.shop_no_coins), Toast.LENGTH_SHORT).show()
                            }
                        }
                        .padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(a.emoji, fontSize = 40.sp)
                    Text(stringResource(a.nameRes), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF4527A0), maxLines = 1)
                    Text(
                        when { on -> stringResource(R.string.shop_wearing); has -> stringResource(R.string.shop_wear); locked -> "🔒 Lv ${a.minLevel}"; else -> "🪙 ${a.price}" },
                        fontSize = 12.sp, fontWeight = FontWeight.Bold,
                        color = when { on -> AppPrimary; has -> Color(0xFF43A047); locked -> Color(0xFF9E9E9E); coins >= a.price -> Color(0xFF5D4037); else -> Color(0xFFBDBDBD) }
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.shop_note), fontSize = 12.sp, color = Color(0xFF9E9E9E), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

// ── Nhà của tôi: đổi con vật, đội/tháo đồ đã mua ────────────────────────────
@Composable
fun WardrobePanel(onChanged: () -> Unit, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var animal by remember { mutableStateOf(TownPrefs.animal(ctx)) }
    var equipped by remember { mutableStateOf(TownPrefs.equipped(ctx)) }
    val owned = remember { TownPrefs.owned(ctx) }
    PanelFrame("🏡 " + stringResource(R.string.house_title), onClose) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Box(Modifier.fillMaxWidth().height(120.dp).background(Color(0xFFFFF3E0), RoundedCornerShape(20.dp)), contentAlignment = Alignment.Center) {
                Text(Animals.byId(animal)?.emoji ?: "🦊", fontSize = 70.sp)
                Accessories.byId(equipped)?.let {
                    Text(it.emoji, fontSize = if (it.slot == com.tqascend.becomeanimal.app.model.Slot.HEAD) 40.sp else 34.sp,
                        modifier = Modifier.offset(y = if (it.slot == com.tqascend.becomeanimal.app.model.Slot.HEAD) (-44).dp else (-6).dp))
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(stringResource(R.string.house_animal), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFF4527A0))
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(Animals.all, key = { it.id }) { a ->
                    val on = a.id == animal
                    Box(
                        Modifier.size(54.dp).background(if (on) a.color else Color(0xFFF5F5F5), CircleShape).clip(CircleShape)
                            .clickable { TownPrefs.setAnimal(ctx, a.id); animal = a.id; onChanged() },
                        contentAlignment = Alignment.Center
                    ) { Text(a.emoji, fontSize = 28.sp) }
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(stringResource(R.string.house_items), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFF4527A0))
            Spacer(Modifier.height(6.dp))
            val mine = Accessories.all.filter { it.id in owned }
            if (mine.isEmpty()) Text(stringResource(R.string.house_empty), fontSize = 14.sp, color = Color(0xFF757575))
            else LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Box(
                        Modifier.size(54.dp).background(if (equipped == null) AppPrimary else Color(0xFFF5F5F5), CircleShape).clip(CircleShape)
                            .clickable { TownPrefs.equip(ctx, null); equipped = null; onChanged() },
                        contentAlignment = Alignment.Center
                    ) { Text("🚫", fontSize = 24.sp) }
                }
                items(mine, key = { it.id }) { a ->
                    Box(
                        Modifier.size(54.dp).background(if (a.id == equipped) AppPrimary else Color(0xFFF5F5F5), CircleShape).clip(CircleShape)
                            .clickable { TownPrefs.equip(ctx, a.id); equipped = a.id; onChanged() },
                        contentAlignment = Alignment.Center
                    ) { Text(a.emoji, fontSize = 28.sp) }
                }
            }
        }
    }
}

// ── Bảng nhiệm vụ hằng ngày ─────────────────────────────────────────────────
@Composable
fun QuestsPanel(onClaim: () -> Unit, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    PanelFrame("📋 " + stringResource(R.string.quests_title), onClose) {
        Text(stringResource(R.string.quests_desc), fontSize = 13.sp, color = Color(0xFF757575))
        Spacer(Modifier.height(10.dp))
        key(tick) {
            Quests.daily.forEach { q ->
                val p = TownPrefs.progress(ctx, q.type).coerceAtMost(q.goal)
                val done = p >= q.goal
                val claimed = TownPrefs.claimed(ctx, q.type)
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 5.dp).background(Color(0xFFFAFAFA), RoundedCornerShape(16.dp)).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(q.titleRes, q.goal), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFF4527A0))
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { p.toFloat() / q.goal },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                            color = Color(0xFFFFB300), trackColor = Color(0xFFEDE7F6)
                        )
                        Text("$p / ${q.goal}", fontSize = 12.sp, color = Color(0xFF757575))
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        if (claimed) "✅" else "🪙 ${q.reward}", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold,
                        color = if (done && !claimed) Color.White else Color(0xFF5D4037),
                        modifier = Modifier.background(if (done && !claimed) Color(0xFF43A047) else Color(0xFFFFF8E1), RoundedCornerShape(14.dp))
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(enabled = done && !claimed) {
                                TownPrefs.claim(ctx, q.type); TownPrefs.addCoins(ctx, q.reward); onClaim(); tick++
                                Analytics.log("town_quest_${q.type.name.lowercase()}")
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}
