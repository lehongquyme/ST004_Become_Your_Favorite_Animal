package com.tqascend.becomeanimal.app.ui.account

import androidx.compose.ui.graphics.Brush
import androidx.compose.runtime.saveable.rememberSaveable
import android.app.Activity
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tqascend.becomeanimal.app.R
import com.tqascend.becomeanimal.app.data.Account
import com.tqascend.becomeanimal.app.data.AccountError
import com.tqascend.becomeanimal.app.model.Animals
import com.tqascend.becomeanimal.app.ui.common.AppBarTitleColor
import com.tqascend.becomeanimal.app.ui.common.AppBg
import com.tqascend.becomeanimal.app.ui.common.AppPrimary
import com.tqascend.becomeanimal.app.ui.common.BigButton
import com.tqascend.becomeanimal.app.ui.common.GameTopBar
import com.tqascend.becomeanimal.app.ui.common.ParentGate
import com.tqascend.becomeanimal.app.util.Analytics
import com.tqascend.becomeanimal.app.util.AppPrefs
import com.tqascend.becomeanimal.app.util.ChatFilter
import com.tqascend.becomeanimal.app.util.Levels
import com.tqascend.becomeanimal.app.util.NoAds
import com.tqascend.becomeanimal.app.util.TownPrefs
import kotlinx.coroutines.launch

/** LocalContext có thể là LocaleContext (bọc ngôn ngữ): lần theo baseContext để lấy Activity thật. */
fun android.content.Context.findActivity(): Activity {
    var c: android.content.Context = this
    while (c is android.content.ContextWrapper) { if (c is Activity) return c; c = c.baseContext }
    error("no activity")
}

/** Ảnh đại diện: con vật + phụ kiện đang đội, viền tím; có huy hiệu cấp nếu [level] khác null. */
@Composable
fun ProfileAvatar(animal: String, accessory: String?, size: Int, level: Int? = null, modifier: Modifier = Modifier) {
    Box(modifier.size(size.dp)) {
        Box(Modifier.fillMaxSize().shadow(3.dp, CircleShape).background(Color.White, CircleShape).border((size / 30f).coerceAtLeast(2f).dp, AppPrimary, CircleShape), contentAlignment = Alignment.Center) {
            Text(Animals.byId(animal)?.emoji ?: "🦊", fontSize = (size * 0.52f).sp)
        }
        com.tqascend.becomeanimal.app.model.Accessories.byId(accessory)?.let {
            Text(it.emoji, fontSize = (size * 0.3f).sp, modifier = Modifier.align(Alignment.TopEnd))
        }
        if (level != null) Text(
            "$level", fontSize = (size * 0.22f).coerceAtLeast(10f).sp, fontWeight = FontWeight.ExtraBold, color = Color.White,
            modifier = Modifier.align(Alignment.BottomEnd).background(Color(0xFFFF8F00), CircleShape).padding(horizontal = 5.dp, vertical = 0.dp)
        )
    }
}

/** Biệt danh hợp lệ: 2–20 ký tự, chữ cái/khoảng trắng/số, không chứa từ xấu. */
fun validNick(s: String): Boolean {
    val t = s.trim()
    return t.length in 2..20 && t.all { it.isLetterOrDigit() || it == ' ' } && ChatFilter.clean(t.filter { !it.isDigit() }.ifBlank { "ok" })?.contains('★') != true
}

@Composable
fun AccountScreen(onBack: () -> Unit, onSignedIn: () -> Unit, onSignedOut: () -> Unit) {
    val ctx = LocalContext.current
    var loggedIn by remember { mutableStateOf(Account.isLoggedIn(ctx)) }
    // phụ huynh xác nhận trước khi bé tạo tài khoản / đăng nhập (COPPA)
    var gatePassed by remember { mutableStateOf(loggedIn) }
    // màn "Quên mật khẩu": null = đang ở đăng nhập; khác null = email điền sẵn
    var forgot by rememberSaveable { mutableStateOf<String?>(null) }
    androidx.activity.compose.BackHandler(enabled = forgot != null) { forgot = null }

    Column(Modifier.fillMaxSize().background(AppBg).statusBarsPadding()) {
        GameTopBar(
            stringResource(when { loggedIn -> R.string.acc_profile; forgot != null -> R.string.acc_forgot_title; else -> R.string.acc_title }),
            { if (forgot != null) forgot = null else onBack() }, Modifier.padding(horizontal = 16.dp)
        )
        when {
            !gatePassed -> ParentGate(onPass = { gatePassed = true }, onCancel = onBack)
            loggedIn -> ProfileView(onSignedOut = { loggedIn = false; onSignedOut() })
            forgot != null -> ForgotPasswordView(forgot.orEmpty(), onBack = { forgot = null })
            else -> SignInView(onDone = { loggedIn = true; onSignedIn() }, onForgot = { forgot = it })
        }
    }
}

@Composable
private fun SignInView(onDone: () -> Unit, onForgot: (String) -> Unit) {
    val ctx = LocalContext.current
    val activity = remember(ctx) { ctx.findActivity() }
    val scope = rememberCoroutineScope()
    var register by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var showPass by remember { mutableStateOf(false) }
    var nick by remember { mutableStateOf(TownPrefs.nick(ctx)) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Int?>(null) }

    fun run(tag: String, block: suspend () -> Unit) {
        if (busy) return
        if (!com.tqascend.becomeanimal.app.util.Net.isOnline(ctx)) { error = R.string.acc_err_network; return }
        busy = true; error = null
        scope.launch {
            try { block(); Analytics.log("account_$tag"); onDone() }
            catch (e: AccountError) { error = e.msg }
            finally { busy = false }
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("🦊🐼🐰", fontSize = 48.sp)
        Text(stringResource(R.string.acc_why), fontSize = 14.sp, color = Color(0xFF616161), textAlign = TextAlign.Center)
        Spacer(Modifier.height(16.dp))

        // Google
        Row(
            Modifier.fillMaxWidth().shadow(3.dp, RoundedCornerShape(22.dp)).background(Color.White, RoundedCornerShape(22.dp))
                .clip(RoundedCornerShape(22.dp)).clickable(enabled = !busy) { run("google") { Account.google(activity) } }
                .padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
        ) {
            Text("G", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF4285F4))
            Spacer(Modifier.width(10.dp))
            Text(stringResource(R.string.acc_google), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFF3C4043))
        }
        Spacer(Modifier.height(14.dp))
        Text(stringResource(R.string.acc_or), fontSize = 13.sp, color = Color(0xFF9E9E9E))
        Spacer(Modifier.height(10.dp))

        // tab đăng nhập / đăng ký
        Row(Modifier.fillMaxWidth().background(Color(0xFFEDE7F6), RoundedCornerShape(20.dp)).padding(4.dp)) {
            listOf(false to R.string.acc_tab_login, true to R.string.acc_tab_register).forEach { (r, label) ->
                Text(
                    stringResource(label), fontSize = 15.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                    color = if (register == r) Color.White else AppPrimary,
                    modifier = Modifier.weight(1f).background(if (register == r) AppPrimary else Color.Transparent, RoundedCornerShape(16.dp))
                        .clip(RoundedCornerShape(16.dp)).clickable { register = r; error = null }.padding(vertical = 10.dp)
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        if (register) {
            OutlinedTextField(
                nick, { nick = it.take(20) }, label = { Text(stringResource(R.string.acc_nick)) }, singleLine = true,
                supportingText = { Text(stringResource(R.string.acc_nick_hint)) },
                trailingIcon = { Text("🎲", fontSize = 22.sp, modifier = Modifier.clip(CircleShape).clickable { TownPrefs.prefs(ctx).edit().remove("nick").apply(); nick = TownPrefs.nick(ctx) }.padding(8.dp)) },
                shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()
            )
        }
        OutlinedTextField(
            email, { email = it.trim() }, label = { Text(stringResource(R.string.acc_email)) }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            pass, { pass = it }, label = { Text(stringResource(R.string.acc_password)) }, singleLine = true,
            visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            trailingIcon = { Text(if (showPass) "🙈" else "👁️", fontSize = 20.sp, modifier = Modifier.clip(CircleShape).clickable { showPass = !showPass }.padding(8.dp)) },
            supportingText = { if (register) Text(stringResource(R.string.acc_password_hint)) },
            shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()
        )
        error?.let { Text(stringResource(it), color = Color(0xFFD32F2F), fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp)) }
        Spacer(Modifier.height(14.dp))
        if (busy) CircularProgressIndicator(color = AppPrimary)
        else BigButton(stringResource(if (register) R.string.acc_register else R.string.acc_login), {
            when {
                register && !validNick(nick) -> error = R.string.acc_err_nick
                !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches() -> error = R.string.acc_err_email
                pass.length < 6 -> error = R.string.acc_err_weak
                register -> run("register") { Account.register(ctx, email, pass, nick.trim()) }
                else -> run("login") { Account.login(ctx, email, pass) }
            }
        }, Modifier.fillMaxWidth())
        if (!register) Text(
            stringResource(R.string.acc_forgot), color = AppPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp,
            modifier = Modifier.padding(top = 10.dp).clip(RoundedCornerShape(10.dp)).clickable { error = null; onForgot(email) }.padding(8.dp)
        )
        Spacer(Modifier.height(10.dp))
        Text(stringResource(R.string.acc_privacy), fontSize = 12.sp, color = Color(0xFF9E9E9E), textAlign = TextAlign.Center)
    }
}

@Composable
private fun ProfileView(onSignedOut: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var nick by remember { mutableStateOf(TownPrefs.nick(ctx)) }
    var editing by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val xp = TownPrefs.xp(ctx)
    val level = Levels.of(xp)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        var animal by remember { mutableStateOf(TownPrefs.animal(ctx)) }
        var acc by remember { mutableStateOf(TownPrefs.equipped(ctx)) }
        ProfileAvatar(animal, acc, 120)
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(nick, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = AppBarTitleColor)
            Text(" ✏️", fontSize = 20.sp, modifier = Modifier.clip(CircleShape).clickable { editing = true }.padding(6.dp))
        }
        Text(Account.email(ctx).orEmpty(), fontSize = 13.sp, color = Color(0xFF9E9E9E))
        Spacer(Modifier.height(16.dp))
        Column(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(20.dp)).padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.level_n, level), fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = AppPrimary, modifier = Modifier.weight(1f))
                Text("⭐ $xp XP", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFF8F00))
            }
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(progress = { Levels.progress(xp) }, modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)), color = Color(0xFFFFB300), trackColor = Color(0xFFEDE7F6))
            Text(stringResource(R.string.level_next, Levels.xpFor(level + 1) - xp), fontSize = 12.sp, color = Color(0xFF757575), modifier = Modifier.padding(top = 4.dp))
            Spacer(Modifier.height(10.dp))
            Text("🪙 ${TownPrefs.coins(ctx)}   🎒 ${TownPrefs.owned(ctx).size}", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFF5D4037))
        }
        Spacer(Modifier.height(16.dp))
        NoAdsEntry()
        Spacer(Modifier.height(16.dp))
        // ── chọn con vật đại diện: con đã sưu tầm + con của bài trắc nghiệm ──
        val unlocked = remember { AppPrefs.collected(ctx) + listOfNotNull(AppPrefs.myAnimal(ctx), TownPrefs.animal(ctx)) }
        Column(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(20.dp)).padding(16.dp)) {
            Text(stringResource(R.string.acc_avatar_title), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = AppBarTitleColor)
            Spacer(Modifier.height(8.dp))
            androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(Animals.all.size) { i ->
                    val a = Animals.all[i]
                    val open = a.id in unlocked
                    val on = a.id == animal
                    Box(
                        Modifier.size(56.dp).background(if (on) Color(0xFFEDE7F6) else Color(0xFFFAFAFA), CircleShape)
                            .border(if (on) 3.dp else 1.dp, if (on) AppPrimary else Color(0xFFE0E0E0), CircleShape).clip(CircleShape)
                            .clickable {
                                if (open) { TownPrefs.setAnimal(ctx, a.id); animal = a.id }
                                else Toast.makeText(ctx, ctx.getString(R.string.acc_avatar_locked), Toast.LENGTH_SHORT).show()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(a.emoji, fontSize = 30.sp, modifier = Modifier.graphicsLayer { alpha = if (open) 1f else 0.25f })
                        if (!open) Text("🔒", fontSize = 16.sp)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            // ── phụ kiện đã mua ──
            Text(stringResource(R.string.acc_accessory_title), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = AppBarTitleColor)
            Spacer(Modifier.height(8.dp))
            val owned = remember { com.tqascend.becomeanimal.app.model.Accessories.all.filter { it.id in TownPrefs.owned(ctx) } }
            androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(owned.size + 1) { i ->
                    val item = if (i == 0) null else owned[i - 1]
                    val on = item?.id == acc
                    Box(
                        Modifier.size(56.dp).background(if (on) Color(0xFFEDE7F6) else Color(0xFFFAFAFA), CircleShape)
                            .border(if (on) 3.dp else 1.dp, if (on) AppPrimary else Color(0xFFE0E0E0), CircleShape).clip(CircleShape)
                            .clickable { TownPrefs.equip(ctx, item?.id); acc = item?.id },
                        contentAlignment = Alignment.Center
                    ) { Text(item?.emoji ?: "🚫", fontSize = 26.sp) }
                }
            }
            if (owned.isEmpty()) Text(stringResource(R.string.acc_accessory_none), fontSize = 12.sp, color = Color(0xFF9E9E9E), modifier = Modifier.padding(top = 6.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(stringResource(R.string.acc_synced), fontSize = 12.sp, color = Color(0xFF43A047))
        Spacer(Modifier.height(24.dp))
        if (busy) CircularProgressIndicator(color = AppPrimary) else {
            BigButton(stringResource(R.string.acc_logout), {
                busy = true
                scope.launch { Account.logout(ctx); busy = false; Analytics.log("account_logout"); onSignedOut() }
            }, Modifier.fillMaxWidth(), color = Color(0xFF78909C))
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.acc_delete), color = Color(0xFFD32F2F), fontWeight = FontWeight.Bold, fontSize = 14.sp,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { confirmDelete = true }.padding(10.dp))
        }
    }

    if (editing) {
        var t by remember { mutableStateOf(nick) }
        var bad by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { editing = false },
            title = { Text(stringResource(R.string.acc_nick)) },
            text = {
                OutlinedTextField(t, { t = it.take(20); bad = false }, singleLine = true, isError = bad,
                    supportingText = { Text(stringResource(if (bad) R.string.acc_err_nick else R.string.acc_nick_hint)) })
            },
            confirmButton = { TextButton({ if (validNick(t)) { TownPrefs.setNick(ctx, t.trim()); nick = t.trim(); editing = false } else bad = true }) { Text(stringResource(R.string.ok)) } },
            dismissButton = { TextButton({ editing = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
    if (confirmDelete) {
        var gate by remember { mutableStateOf(false) }
        if (gate) ParentGate(onPass = {
            confirmDelete = false
            if (!com.tqascend.becomeanimal.app.util.Net.isOnline(ctx)) {
                Toast.makeText(ctx, ctx.getString(R.string.acc_err_network), Toast.LENGTH_LONG).show(); return@ParentGate
            }
            busy = true
            scope.launch {
                try { Account.delete(ctx); Analytics.log("account_delete"); Toast.makeText(ctx, ctx.getString(R.string.acc_deleted), Toast.LENGTH_LONG).show(); onSignedOut() }
                catch (e: AccountError) { Toast.makeText(ctx, ctx.getString(e.msg), Toast.LENGTH_LONG).show() }
                finally { busy = false }
            }
        }, onCancel = { confirmDelete = false })
        else AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.acc_delete)) },
            text = { Text(stringResource(R.string.acc_delete_msg)) },
            confirmButton = { TextButton({ gate = true }) { Text(stringResource(R.string.acc_delete_yes), color = Color(0xFFD32F2F)) } },
            dismissButton = { TextButton({ confirmDelete = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

/** Đổi điểm chung lấy thời gian tắt quảng cáo (inter/banner/native/mở app); quảng cáo nhận xu vẫn còn. */
/** Lối vào màn Tắt quảng cáo (màn riêng), hiện trạng thái còn hạn hoặc số điểm. */
@Composable
private fun NoAdsEntry() {
    val ctx = LocalContext.current
    val until = NoAds.until(ctx)
    val left = until - System.currentTimeMillis()
    val shape = RoundedCornerShape(22.dp)
    Row(
        Modifier.fillMaxWidth().shadow(6.dp, shape).clip(shape)
            .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFF7C4DFF), Color(0xFFB04DFF), Color(0xFFFF6E9C))))
            .clickable { ctx.startActivity(android.content.Intent(ctx, com.tqascend.becomeanimal.app.ui.noads.NoAdsActivity::class.java)) }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(50.dp).background(Color.White.copy(alpha = 0.22f), CircleShape), contentAlignment = Alignment.Center) { Text("🛡️", fontSize = 26.sp) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.noads_title), fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
            Text(
                if (left > 0) "✅ " + stringResource(R.string.noads_left, (left / 86_400_000L).toInt(), ((left % 86_400_000L) / 3_600_000L).toInt())
                else stringResource(R.string.points_n, TownPrefs.points(ctx)),
                fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.92f)
            )
        }
        Text("›", fontSize = 30.sp, color = Color.White)
    }
}

/** Màn "Quên mật khẩu": nhập email → gửi link đặt lại mật khẩu (Firebase) → báo đã gửi. */
@Composable
private fun ForgotPasswordView(initialEmail: String, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var email by rememberSaveable { mutableStateOf(initialEmail) }
    var error by remember { mutableStateOf<Int?>(null) }
    var sentTo by rememberSaveable { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun submit() {
        if (busy) return
        val e = email.trim()
        error = when {
            !android.util.Patterns.EMAIL_ADDRESS.matcher(e).matches() -> R.string.acc_err_email
            !com.tqascend.becomeanimal.app.util.Net.isOnline(ctx) -> R.string.acc_err_network
            else -> null
        }
        if (error != null) return
        busy = true
        scope.launch {
            try { Account.resetPassword(ctx, e); Analytics.log("account_forgot_password"); sentTo = e }
            catch (x: AccountError) { error = x.msg }
            finally { busy = false }
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier.size(110.dp).shadow(4.dp, CircleShape)
                .background(Brush.linearGradient(listOf(Color(0xFFEDE7F6), Color(0xFFFCE4EC))), CircleShape),
            contentAlignment = Alignment.Center
        ) { Text(if (sentTo != null) "📬" else "🔑", fontSize = 56.sp) }
        Spacer(Modifier.height(16.dp))
        val sent = sentTo
        if (sent != null) {
            Text(stringResource(R.string.acc_forgot_sent, sent), fontSize = 16.sp, color = Color(0xFF2E7D32),
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
            Spacer(Modifier.height(16.dp))
            BigButton(stringResource(R.string.acc_back_login), onBack, Modifier.fillMaxWidth())
            Text(
                stringResource(R.string.acc_forgot_resend), color = AppPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                modifier = Modifier.padding(top = 10.dp).clip(RoundedCornerShape(10.dp)).clickable { sentTo = null }.padding(8.dp)
            )
        } else {
            Text(stringResource(R.string.acc_forgot_desc), fontSize = 15.sp, color = Color(0xFF616161), textAlign = TextAlign.Center)
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                email, { email = it.trim(); error = null }, label = { Text(stringResource(R.string.acc_email)) }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { submit() }),
                isError = error != null,
                shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()
            )
            error?.let { Text(stringResource(it), color = Color(0xFFD32F2F), fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp)) }
            Spacer(Modifier.height(16.dp))
            if (busy) CircularProgressIndicator(color = AppPrimary)
            else BigButton(stringResource(R.string.acc_forgot_btn), { submit() }, Modifier.fillMaxWidth())
            Text(
                stringResource(R.string.acc_back_login), color = AppPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                modifier = Modifier.padding(top = 10.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = onBack).padding(8.dp)
            )
        }
    }
}
