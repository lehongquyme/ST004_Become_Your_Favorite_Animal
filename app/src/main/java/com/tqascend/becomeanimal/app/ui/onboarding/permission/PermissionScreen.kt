package com.tqascend.becomeanimal.app.ui.onboarding.permission

import com.tqascend.becomeanimal.app.R
import androidx.compose.ui.res.stringResource
import android.Manifest
import android.content.Context
import androidx.compose.runtime.saveable.rememberSaveable
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Switch
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.tqascend.becomeanimal.app.ui.common.AppPrimary
import com.tqascend.becomeanimal.app.ui.common.BigButton
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// ── PERMISSION ──────────────────────────────────────────────────────────────
fun needsNotificationPermission(ctx: Context): Boolean =
    Build.VERSION.SDK_INT >= 33 &&
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

/** Giống ST001: Android 13+ dùng READ_MEDIA_IMAGES, thấp hơn dùng quyền bộ nhớ. */
val storagePermissions: Array<String> =
    if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.READ_MEDIA_IMAGES)
    else arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE)   // quyền ghi đã bao gồm quyền đọc

/** Chỉ xin những quyền có khai báo trong manifest: quyền không khai báo sẽ bị hệ thống tự từ chối. */
fun storagePermissions(ctx: Context): Array<String> {
    val declared = runCatching {
        ctx.packageManager.getPackageInfo(ctx.packageName, PackageManager.GET_PERMISSIONS).requestedPermissions
    }.getOrNull()?.toSet().orEmpty()
    return storagePermissions.filter { it in declared }.toTypedArray()
}

fun hasStoragePermission(ctx: Context): Boolean =
    storagePermissions(ctx).all { ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED }

@Composable
fun PermissionScreen(onDone: () -> Unit) {
    val ctx = LocalContext.current
    // Giống ST001: Android 13+ chỉ hiện quyền Thông báo (ảnh chọn qua Photo Picker, không cần quyền);
    // Android 12 trở xuống chỉ hiện quyền Ảnh/bộ nhớ (thông báo tự được cấp).
    val showStorage = Build.VERSION.SDK_INT < 33
    var granted by remember { mutableStateOf(!needsNotificationPermission(ctx)) }
    var photoGranted by remember { mutableStateOf(hasStoragePermission(ctx)) }
    var denyCount by rememberSaveable { mutableIntStateOf(0) }
    var photoDenyCount by rememberSaveable { mutableIntStateOf(0) }
    // quay lại từ Cài đặt thì cập nhật lại công tắc
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        granted = !needsNotificationPermission(ctx)
        photoGranted = hasStoragePermission(ctx)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok
        if (!ok) denyCount++
    }
    val photoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        val ok = res.isNotEmpty() && res.values.all { it }
        photoGranted = ok
        if (!ok) photoDenyCount++
    }
    fun openSettings() = ctx.startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null))
    )
    fun onToggle() {
        when {
            granted -> Toast.makeText(ctx, ctx.getString(R.string.perm_granted), Toast.LENGTH_SHORT).show()
            denyCount >= 2 -> openSettings()
            else -> launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    fun onPhotoToggle() {
        when {
            photoGranted -> Toast.makeText(ctx, ctx.getString(R.string.perm_photos_granted), Toast.LENGTH_SHORT).show()
            photoDenyCount >= 2 -> openSettings()
            else -> photoLauncher.launch(storagePermissions(ctx))
        }
    }
    Box(Modifier.fillMaxSize().background(Color(0xFFF6F1FF)).safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
        // màn thấp (máy nhỏ / xoay ngang): thu nhỏ biểu tượng, chữ, khoảng cách
        val short = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp < 640
        Column(
            Modifier.fillMaxHeight().widthIn(max = 520.dp).fillMaxWidth().padding(horizontal = 24.dp, vertical = if (short) 12.dp else 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
          // phần nội dung cuộn được; nút Continue bên dưới luôn nằm trong màn hình
          Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
          ) {
            Spacer(Modifier.height(if (short) 4.dp else 24.dp))
            Text("🔐", fontSize = if (short) 48.sp else 72.sp)
            Text(stringResource(R.string.perm_title), fontSize = if (short) 24.sp else 30.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF4527A0), textAlign = TextAlign.Center)
            Text(
                stringResource(R.string.perm_intro),
                fontSize = if (short) 14.sp else 15.sp, textAlign = TextAlign.Center, color = Color(0xFF455A64),
                modifier = Modifier.padding(vertical = 8.dp)
            )
            Spacer(Modifier.height(if (short) 4.dp else 12.dp))
            if (showStorage) {
                PermissionRow("🖼️", stringResource(R.string.perm_photos), stringResource(R.string.perm_photos_desc), photoGranted, ::onPhotoToggle)
            } else {
                PermissionRow("🔔", stringResource(R.string.perm_notif), stringResource(R.string.perm_notif_desc), granted, ::onToggle)
            }
            Spacer(Modifier.height(12.dp))
          }
            // Giống ST001: nút Continue hiện sau 3 giây (vẫn giữ chỗ để bố cục không nhảy)
            var showContinue by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { delay(3000); showContinue = true }
            BigButton(
                stringResource(R.string.btn_continue), onDone,
                Modifier.fillMaxWidth().alpha(if (showContinue) 1f else 0f),
                color = AppPrimary, enabled = showContinue
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun PermissionRow(emoji: String, title: String, desc: String, on: Boolean, onToggle: () -> Unit) {
    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(emoji, fontSize = 36.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(desc, fontSize = 13.sp, color = Color(0xFF607D8B))
            }
            Switch(checked = on, onCheckedChange = { onToggle() })
        }
    }
}
