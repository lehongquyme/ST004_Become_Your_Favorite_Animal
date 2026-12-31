package com.tqascend.becomeanimal.app.ui.common

import android.net.Uri
import android.widget.Toast
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tqascend.becomeanimal.app.R
import kotlinx.coroutines.delay

/** Thời gian phải xem video dự phòng để nhận thưởng. */
private const val WATCH_MS = 15_000L

/**
 * Video dự phòng khi không tải được quảng cáo có thưởng thật: phát video có sẵn trong app (res/raw),
 * đếm ngược [WATCH_MS]; xem đủ thì hiện nút nhận thưởng, thoát sớm thì không có thưởng.
 */
@Composable
fun RewardVideoDialog(onDone: () -> Unit, onCancel: () -> Unit) {
    val ctx = LocalContext.current
    var watched by remember { mutableLongStateOf(0L) }
    var view by remember { mutableStateOf<VideoView?>(null) }
    val done = watched >= WATCH_MS
    val skipMsg = stringResource(R.string.reward_video_skip)
    fun close() {
        if (done) onDone() else { Toast.makeText(ctx, skipMsg, Toast.LENGTH_SHORT).show(); onCancel() }
    }
    // chỉ tính thời gian khi video thực sự đang chạy
    LaunchedEffect(Unit) {
        while (watched < WATCH_MS) {
            delay(250)
            if (view?.isPlaying == true) watched += 250
        }
    }
    Dialog(onDismissRequest = ::close, properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { c ->
                    VideoView(c).apply {
                        setVideoURI(Uri.parse("android.resource://${c.packageName}/${R.raw.reward_video}"))
                        setOnPreparedListener { mp -> mp.isLooping = true; start() }
                        setOnErrorListener { _, _, _ -> watched = WATCH_MS; true }   // video lỗi thì không bắt người dùng chờ
                        view = this
                    }
                },
                onRelease = { it.stopPlayback() }
            )
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.reward_video_label), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.background(Color(0x99000000), RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 3.dp)
                )
                Spacer(Modifier.weight(1f))
                if (done) Box(
                    Modifier.size(40.dp).clip(CircleShape).background(Color(0xCCFFFFFF)).clickable(onClick = onDone),
                    contentAlignment = Alignment.Center
                ) { Text("✕", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.Black) }
                else Text(
                    stringResource(R.string.reward_video_wait, ((WATCH_MS - watched + 999) / 1000).toInt()),
                    color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.background(Color(0x99000000), RoundedCornerShape(16.dp)).padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
            if (done) Box(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(24.dp)) {
                BigButton(stringResource(R.string.reward_video_claim), onDone, Modifier.fillMaxWidth())
            }
        }
    }
}
