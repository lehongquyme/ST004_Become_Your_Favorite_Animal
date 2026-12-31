package com.tqascend.becomeanimal.app.ui.gallery

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tqascend.becomeanimal.app.R
import com.tqascend.becomeanimal.app.data.ImageStore
import com.tqascend.becomeanimal.app.ui.common.BigButton
import com.tqascend.becomeanimal.app.ui.common.GameTopBar
import java.io.File

/** "Ảnh của tôi": các ảnh đã hoá thú lưu trong app. */
@Composable
fun GalleryScreen(store: ImageStore, onBack: () -> Unit, onCreate: () -> Unit) {
    val ctx = LocalContext.current
    var files by remember { mutableStateOf(store.creations()) }
    var open by remember { mutableStateOf<File?>(null) }
    Box(Modifier.fillMaxSize().background(Color(0xFFF6F1FF)).safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 720.dp).fillMaxSize().padding(horizontal = 16.dp)) {
            GameTopBar(stringResource(R.string.t_gallery), onBack)
            if (files.isEmpty()) {
                Column(Modifier.fillMaxSize().padding(bottom = 140.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text("🖼️", fontSize = 80.sp)
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.gallery_empty), fontSize = 17.sp, color = Color(0xFF5E35B1), textAlign = TextAlign.Center)
                    Spacer(Modifier.height(20.dp))
                    BigButton("📸  " + stringResource(R.string.gallery_create), onCreate)
                }
            } else LazyVerticalGrid(
                GridCells.Adaptive(110.dp),
                contentPadding = PaddingValues(top = 6.dp, bottom = 140.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(files, key = { it.absolutePath }) { f ->
                    val thumb by produceState<ImageBitmap?>(null, f) { value = store.loadThumb(f, 360)?.asImageBitmap() }
                    Box(
                        Modifier.aspectRatio(1f).shadow(3.dp, RoundedCornerShape(14.dp)).clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFFE1D5FF)).clickable { open = f }
                    ) {
                        thumb?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                    }
                }
            }
        }
    }
    open?.let { f ->
        Viewer(
            f, store,
            onShare = {
                val i = Intent(Intent.ACTION_SEND).setType("image/jpeg").putExtra(Intent.EXTRA_STREAM, store.shareUri(f))
                    .putExtra(Intent.EXTRA_TEXT, ctx.getString(R.string.share_photo_text))
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                ctx.startActivity(Intent.createChooser(i, null))
            },
            onDelete = { store.delete(f); files = store.creations(); open = null },
            onClose = { open = null }
        )
    }
}

@Composable
private fun Viewer(file: File, store: ImageStore, onShare: () -> Unit, onDelete: () -> Unit, onClose: () -> Unit) {
    val img by produceState<ImageBitmap?>(null, file) { value = store.loadThumb(file, 1600)?.asImageBitmap() }
    var confirm by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.92f)).safeDrawingPadding().padding(16.dp)) {
            Box(Modifier.weight(1f).fillMaxWidth().clickable(onClick = onClose), contentAlignment = Alignment.Center) {
                img?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) } ?: CircularProgressIndicator(color = Color.White)
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BigButton("📤  " + stringResource(R.string.saved_share), onShare, Modifier.weight(1f))
                BigButton("🗑️  " + stringResource(R.string.tool_delete), { confirm = true }, Modifier.weight(1f), color = Color(0xFFE53935))
            }
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text(stringResource(R.string.gallery_delete_title), fontWeight = FontWeight.Bold) },
        text = { Text(stringResource(R.string.gallery_delete_desc)) },
        confirmButton = { TextButton(onClick = { confirm = false; onDelete() }) { Text(stringResource(R.string.tool_delete), color = Color(0xFFE53935)) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.cancel)) } }
    )
}
