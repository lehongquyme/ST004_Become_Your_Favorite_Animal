package com.tqascend.becomeanimal.app.ui.selfie

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.draw.alpha
import com.tqascend.becomeanimal.app.util.AppPrefs
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Done
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.tqascend.becomeanimal.app.R
import com.tqascend.becomeanimal.app.model.Animals
import com.tqascend.becomeanimal.app.model.Stickers
import com.tqascend.becomeanimal.app.ui.common.AppBarButton
import com.tqascend.becomeanimal.app.ui.common.AppPrimary
import com.tqascend.becomeanimal.app.ui.common.BigButton
import com.tqascend.becomeanimal.app.ui.common.GameTopBar
import com.tqascend.becomeanimal.app.ui.mask.drawLayer
import com.tqascend.becomeanimal.app.ui.mask.drawSelection
import com.tqascend.becomeanimal.app.util.Analytics
import java.io.File
import kotlin.math.min

@Composable
fun SelfieScreen(vm: SelfieViewModel, onBack: () -> Unit, onOpenGallery: () -> Unit) {
    val ctx = LocalContext.current
    fun toast(id: Int) = Toast.makeText(ctx, ctx.getString(id), Toast.LENGTH_SHORT).show()
    val onLoaded: (Boolean, Int) -> Unit = { ok, faces ->
        when {
            !ok -> toast(R.string.selfie_load_fail)
            faces == 0 -> toast(R.string.selfie_no_face)
            else -> Analytics.log("selfie_faces_$faces")
        }
    }
    var pendingCamera by rememberSaveable { mutableStateOf<String?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val u = pendingCamera
        if (ok && u != null) vm.load(Uri.parse(u), onLoaded)
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.load(uri, onLoaded)
    }
    fun takePhoto() {
        val u = vm.newCameraUri()
        pendingCamera = u.toString()
        runCatching { camera.launch(u) }.onFailure { toast(R.string.selfie_no_camera) }
    }
    fun pickPhoto() = picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))

    var collectedCount by remember { mutableIntStateOf(AppPrefs.collected(ctx).size) }
    var confirmExit by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf<File?>(null) }
    fun back() { if (vm.photo != null && vm.dirty) confirmExit = true else onBack() }
    BackHandler { back() }

    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFFE1D5FF), Color(0xFFF6F1FF)))).safeDrawingPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(Modifier.widthIn(max = 720.dp).fillMaxSize().padding(horizontal = 16.dp)) {
            GameTopBar(stringResource(vm.animal.nameRes) + " " + vm.animal.emoji, ::back) {
                if (vm.photo != null) AppBarButton(Icons.Default.Done, "Save") {
                    vm.save { file, inGallery ->
                        if (file == null) toast(R.string.selfie_save_fail)
                        else {
                            Analytics.log("selfie_save_${vm.animal.id}", vm.animal.id)
                            com.tqascend.becomeanimal.app.util.Rewards.give(ctx, com.tqascend.becomeanimal.app.util.Rewards.Kind.SELFIE, toast = true)
                            if (!inGallery) toast(R.string.selfie_saved_app_only)
                            val added = AppPrefs.collect(ctx, vm.animalsInPhoto())
                            collectedCount = AppPrefs.collected(ctx).size
                            if (added.isNotEmpty()) {
                                Analytics.log("collect_${added.first()}", added.first())
                                toast(R.string.collect_new)
                            }
                            saved = file
                        }
                    }
                }
            }
            if (vm.photo == null) EmptyState(vm, ::takePhoto, ::pickPhoto)
            else Editor(vm, collectedCount, onChangePhoto = ::pickPhoto, onCamera = ::takePhoto, onRefit = { vm.refit { n -> if (n == 0) toast(R.string.selfie_no_face) } })
        }
        if (vm.loading || vm.saving) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)).pointerInput(Unit) { awaitEachGesture { awaitFirstDown() } }, contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = Color.White)
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(if (vm.saving) R.string.selfie_saving else R.string.selfie_finding), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (confirmExit) AlertDialog(
        onDismissRequest = { confirmExit = false },
        title = { Text(stringResource(R.string.selfie_exit_title)) },
        text = { Text(stringResource(R.string.selfie_exit_desc)) },
        confirmButton = { TextButton(onClick = { confirmExit = false; onBack() }) { Text(stringResource(R.string.selfie_exit_ok)) } },
        dismissButton = { TextButton(onClick = { confirmExit = false }) { Text(stringResource(R.string.cancel)) } }
    )

    saved?.let { file ->
        SavedDialog(
            file,
            onShare = {
                val uri = vm.shareUri(file)
                val i = Intent(Intent.ACTION_SEND).setType("image/jpeg").putExtra(Intent.EXTRA_STREAM, uri)
                    .putExtra(Intent.EXTRA_TEXT, ctx.getString(R.string.share_photo_text))
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                ctx.startActivity(Intent.createChooser(i, null))
            },
            onGallery = { saved = null; onOpenGallery() },
            onClose = { saved = null }
        )
    }
}

@Composable
private fun EmptyState(vm: SelfieViewModel, onCamera: () -> Unit, onPick: () -> Unit) {
    val a = vm.animal
    Column(
        Modifier.fillMaxSize().padding(bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Box(
            Modifier.size(180.dp).shadow(8.dp, CircleShape).background(Brush.radialGradient(listOf(lerp(a.color, Color.White, 0.55f), a.color)), CircleShape),
            contentAlignment = Alignment.Center
        ) { Text(a.emoji, fontSize = 100.sp) }
        Spacer(Modifier.height(20.dp))
        Text(stringResource(R.string.selfie_empty_title, stringResource(a.nameRes)), fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF311B92), textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.selfie_empty_desc), fontSize = 15.sp, color = Color(0xFF5E35B1), textAlign = TextAlign.Center)
        Spacer(Modifier.height(28.dp))
        BigButton("📸  " + stringResource(R.string.selfie_take), onCamera, Modifier.fillMaxWidth(), color = a.color)
        Spacer(Modifier.height(12.dp))
        BigButton("🖼️  " + stringResource(R.string.selfie_pick), onPick, Modifier.fillMaxWidth(), color = AppPrimary)
        Spacer(Modifier.height(24.dp))
        AnimalPicker(selected = a.id) { vm.chooseAnimal(it) }
    }
}

@Composable
private fun AnimalPicker(selected: String, onPick: (com.tqascend.becomeanimal.app.model.Animal) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)) {
        items(Animals.all, key = { it.id }) { a ->
            val on = a.id == selected
            Box(
                Modifier.size(58.dp).shadow(if (on) 6.dp else 2.dp, CircleShape)
                    .background(if (on) a.color else Color.White, CircleShape)
                    .border(if (on) 3.dp else 0.dp, Color.White, CircleShape)
                    .clip(CircleShape).clickable { onPick(a) },
                contentAlignment = Alignment.Center
            ) { Text(a.emoji, fontSize = 30.sp) }
        }
    }
}

@Composable
private fun ColumnScope.Editor(vm: SelfieViewModel, collectedCount: Int, onChangePhoto: () -> Unit, onCamera: () -> Unit, onRefit: () -> Unit) {
    val img = vm.image ?: return
    var box by remember { mutableStateOf(IntSize.Zero) }
    val s = if (box.width == 0) 1f else min(box.width.toFloat() / img.width, box.height.toFloat() / img.height)
    val left = (box.width - img.width * s) / 2f
    val top = (box.height - img.height * s) / 2f
    val fit by rememberUpdatedState(Triple(s, left, top))
    fun toImage(p: Offset) = Offset((p.x - fit.second) / fit.first, (p.y - fit.third) / fit.first)

    Box(
        Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color(0xFF1A1033))
            .onSizeChanged { box = it }
            .clipToBounds()
            .pointerInput(img) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val hit = vm.select(toImage(down.position))
                    var moved = false
                    do {
                        val event = awaitPointerEvent()
                        val zoom = event.calculateZoom()
                        val pan = event.calculatePan()
                        val rot = event.calculateRotation()
                        if (zoom != 1f || pan != Offset.Zero || rot != 0f) {
                            moved = true
                            vm.transformSelected(pan / fit.first, zoom, rot)
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                    // chạm vào chỗ trống (không kéo) thì bỏ chọn
                    if (hit == null && !moved) vm.selectedId = null
                }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            translate(left, top) {
                scale(s, s, pivot = Offset.Zero) {
                    drawImage(img)
                    vm.layers.forEach { drawLayer(it) }
                    vm.layers.firstOrNull { it.id == vm.selectedId }?.let { drawSelection(it, s, Color.White) }
                }
            }
        }
        Text(
            stringResource(R.string.selfie_hint), fontSize = 12.sp, color = Color.White,
            modifier = Modifier.align(Alignment.TopCenter).padding(8.dp).background(Color.Black.copy(alpha = 0.4f), RoundedCornerShape(12.dp)).padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }

    // thanh công cụ
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
        ToolButton("🖼️", stringResource(R.string.tool_photo), onChangePhoto)
        ToolButton("📸", stringResource(R.string.tool_camera), onCamera)
        ToolButton("🎯", stringResource(R.string.tool_fit), onRefit)
        ToolButton("🗑️", stringResource(R.string.tool_delete), enabled = vm.selectedId != null) { vm.deleteSelected() }
    }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.Center) {
        listOf(R.string.tab_animals, R.string.tab_stickers).forEachIndexed { i, label ->
            val on = tab == i
            Text(
                stringResource(label), fontSize = 15.sp, fontWeight = FontWeight.Bold,
                color = if (on) Color.White else Color(0xFF5E35B1),
                modifier = Modifier.padding(horizontal = 6.dp).clip(RoundedCornerShape(16.dp))
                    .background(if (on) AppPrimary else Color.White).clickable { tab = i }.padding(horizontal = 18.dp, vertical = 6.dp)
            )
        }
    }
    Box(Modifier.fillMaxWidth().height(76.dp).padding(bottom = 6.dp), contentAlignment = Alignment.Center) {
        if (tab == 0) AnimalPicker(selected = vm.animal.id) { vm.chooseAnimal(it) }
        else LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)) {
            val unlocked = Stickers.unlocked(collectedCount)
            itemsIndexed(Stickers.all) { i, e ->
                val open = i < unlocked
                val ctx = LocalContext.current
                Box(
                    Modifier.size(58.dp).shadow(2.dp, CircleShape).background(if (open) Color.White else Color(0xFFE0E0E0), CircleShape).clip(CircleShape)
                        .clickable {
                            if (open) vm.addSticker(e)
                            else Toast.makeText(ctx, ctx.getString(R.string.sticker_locked), Toast.LENGTH_SHORT).show()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(e, fontSize = 30.sp, modifier = Modifier.alpha(if (open) 1f else 0.3f))
                    if (!open) Text("🔒", fontSize = 18.sp)
                }
            }
        }
    }
}

@Composable
private fun ToolButton(emoji: String, label: String, onClick: () -> Unit) = ToolButton(emoji, label, true, onClick)

@Composable
private fun ToolButton(emoji: String, label: String, enabled: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(14.dp)).clickable(enabled = enabled, onClick = onClick).padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(44.dp).shadow(2.dp, CircleShape).background(if (enabled) Color.White else Color(0xFFEEEEEE), CircleShape),
            contentAlignment = Alignment.Center
        ) { Text(emoji, fontSize = 22.sp, color = if (enabled) Color.Unspecified else Color.Gray) }
        Text(label, fontSize = 11.sp, color = if (enabled) Color(0xFF4527A0) else Color.Gray)
    }
}

@Composable
private fun SavedDialog(file: File, onShare: () -> Unit, onGallery: () -> Unit, onClose: () -> Unit) {
    val thumb = remember(file) {
        runCatching {
            android.graphics.BitmapFactory.decodeFile(file.absolutePath, android.graphics.BitmapFactory.Options().apply { inSampleSize = 2 })?.asImageBitmap()
        }.getOrNull()
    }
    Dialog(onDismissRequest = onClose) {
        Card(shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("🎉", fontSize = 48.sp)
                Text(stringResource(R.string.saved_title), fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF311B92))
                Spacer(Modifier.height(12.dp))
                if (thumb != null) Image(
                    thumb, null, contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp).clip(RoundedCornerShape(16.dp))
                )
                Spacer(Modifier.height(16.dp))
                BigButton("📤  " + stringResource(R.string.saved_share), onShare, Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                BigButton("🖼️  " + stringResource(R.string.saved_gallery), onGallery, Modifier.fillMaxWidth(), color = Color(0xFFFFA726))
                TextButton(onClick = onClose) { Text(stringResource(R.string.saved_continue), color = Color(0xFF757575)) }
            }
        }
    }
}
