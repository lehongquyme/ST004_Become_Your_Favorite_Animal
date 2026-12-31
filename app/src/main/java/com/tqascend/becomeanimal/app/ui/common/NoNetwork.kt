package com.tqascend.becomeanimal.app.ui.common

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.tqascend.becomeanimal.app.R

/** Nội dung báo "cần mạng": dùng trong dialog ở Home và lớp phủ trong Thị trấn. */
@Composable
fun NoNetworkCard(message: String, onRetry: () -> Unit, onClose: (() -> Unit)? = null, closeLabel: Int = R.string.net_later) {
    val ctx = LocalContext.current
    Column(
        Modifier.widthIn(max = 420.dp).fillMaxWidth().background(Color.White, RoundedCornerShape(28.dp)).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("📡", fontSize = 64.sp)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.net_title), fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = AppBarTitleColor, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(message, fontSize = 15.sp, color = Color(0xFF616161), textAlign = TextAlign.Center)
        Spacer(Modifier.height(18.dp))
        BigButton(stringResource(R.string.net_retry), onRetry, Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        Text(
            stringResource(R.string.net_settings), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = AppPrimary,
            modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable {
                runCatching { ctx.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }.padding(10.dp)
        )
        if (onClose != null) Text(
            stringResource(closeLabel), fontSize = 14.sp, color = Color(0xFF9E9E9E),
            modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClose).padding(8.dp)
        )
    }
}

@Composable
fun NoNetworkDialog(onRetry: () -> Unit, onDismiss: () -> Unit, message: Int = R.string.net_town_msg) {
    Dialog(onDismissRequest = onDismiss) {
        NoNetworkCard(stringResource(message), onRetry, onDismiss)
    }
}

/** Lớp phủ toàn màn hình, chặn thao tác bên dưới (khi mất mạng giữa chừng). */
@Composable
fun NoNetworkOverlay(message: String, onRetry: () -> Unit, onExit: () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)).pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.padding(20.dp)) { NoNetworkCard(message, onRetry, onExit, R.string.net_leave) }
    }
}
