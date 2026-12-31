package com.tqascend.becomeanimal.app.ui.selfie

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tqascend.becomeanimal.app.data.FaceFinder
import com.tqascend.becomeanimal.app.data.ImageStore
import com.tqascend.becomeanimal.app.model.Animal
import com.tqascend.becomeanimal.app.model.Animals
import com.tqascend.becomeanimal.app.ui.mask.Layer
import com.tqascend.becomeanimal.app.ui.mask.drawLayer
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import kotlin.math.min

/** Trạng thái màn hoá thú: ảnh gốc + các lớp (mặt nạ, sticker) tính theo pixel ảnh. */
@HiltViewModel
class SelfieViewModel @Inject constructor(private val store: ImageStore) : ViewModel() {

    var photo by mutableStateOf<Bitmap?>(null); private set
    var image by mutableStateOf<ImageBitmap?>(null); private set
    var layers by mutableStateOf(listOf<Layer>()); private set
    var selectedId by mutableStateOf<Long?>(null)
    var animal by mutableStateOf(Animals.all.first()); private set
    var loading by mutableStateOf(false); private set
    var saving by mutableStateOf(false); private set
    var dirty by mutableStateOf(false); private set
    private var nextId = 1L

    /** Đồ đang đội trong Thị trấn thú: tự thêm lên ảnh khi tìm thấy mặt. */
    private var accessory: com.tqascend.becomeanimal.app.model.Accessory? = null

    fun init(animalId: String?, accessoryId: String? = null) {
        if (photo == null) Animals.byId(animalId)?.let { animal = it }
        accessory = com.tqascend.becomeanimal.app.model.Accessories.byId(accessoryId)
    }

    fun newCameraUri(): Uri = store.newCameraUri()

    /** Đọc ảnh, tìm khuôn mặt và đặt mặt nạ lên từng mặt. [onFaces] trả về số mặt tìm được. */
    fun load(uri: Uri, onDone: (ok: Boolean, faces: Int) -> Unit) {
        viewModelScope.launch {
            loading = true
            val bmp = store.loadPhoto(uri)
            if (bmp == null) { loading = false; onDone(false, 0); return@launch }
            photo = bmp
            image = bmp.asImageBitmap()
            layers = emptyList()
            val faces = autoFit()
            loading = false
            dirty = true
            onDone(true, faces)
        }
    }

    /** Đặt lại mặt nạ theo khuôn mặt tìm được (giữ sticker). Không thấy mặt thì đặt giữa ảnh. */
    suspend fun autoFit(): Int {
        val bmp = photo ?: return 0
        val faces = FaceFinder.find(bmp).take(4)
        val stickers = layers.filterIsInstance<Layer.StickerLayer>()
        val masks = if (faces.isEmpty()) {
            listOf(Layer.MaskLayer(nextId++, animal.id, animal.mask, Offset(bmp.width / 2f, bmp.height * 0.45f), min(bmp.width, bmp.height) * 0.45f, 0f))
        } else faces.map { f ->
            Layer.MaskLayer(nextId++, animal.id, animal.mask, Offset(f.cx, f.cy), f.width, f.rotation)
        }
        // đồ đội từ Thị trấn thú: đặt lên đầu (hoặc mắt) của mặt đầu tiên, chỉ khi ảnh chưa có sticker
        val acc = accessory
        val extra = if (acc != null && stickers.isEmpty()) {
            val m = masks.first()
            val headUp = acc.slot == com.tqascend.becomeanimal.app.model.Slot.HEAD
            val dy = if (headUp) -m.size * 0.95f else -m.size * 0.08f
            val rad = Math.toRadians(m.rotation.toDouble())
            listOf(Layer.StickerLayer(nextId++, acc.emoji,
                Offset(m.center.x - (dy * kotlin.math.sin(rad)).toFloat(), m.center.y + (dy * kotlin.math.cos(rad)).toFloat()),
                m.size * (if (headUp) 0.55f else 0.6f), m.rotation))
        } else emptyList()
        layers = masks + stickers + extra
        selectedId = masks.first().id
        return faces.size
    }

    fun refit(onDone: (Int) -> Unit) {
        viewModelScope.launch { loading = true; val n = autoFit(); loading = false; dirty = true; onDone(n) }
    }

    /** Đổi con vật: đổi mặt nạ đang chọn, nếu đang chọn sticker/không chọn gì thì đổi tất cả mặt nạ. */
    fun chooseAnimal(a: Animal) {
        animal = a
        val sel = layers.firstOrNull { it.id == selectedId } as? Layer.MaskLayer
        val masks = layers.filterIsInstance<Layer.MaskLayer>()
        layers = when {
            sel != null -> layers.map { if (it.id == sel.id) sel.copy(animalId = a.id, style = a.mask) else it }
            masks.isNotEmpty() -> layers.map { if (it is Layer.MaskLayer) it.copy(animalId = a.id, style = a.mask) else it }
            else -> {
                val bmp = photo ?: return
                val m = Layer.MaskLayer(nextId++, a.id, a.mask, Offset(bmp.width / 2f, bmp.height * 0.45f), min(bmp.width, bmp.height) * 0.45f, 0f)
                selectedId = m.id
                listOf(m) + layers
            }
        }
        dirty = true
    }

    fun addSticker(emoji: String) {
        val bmp = photo ?: return
        val s = Layer.StickerLayer(nextId++, emoji, Offset(bmp.width / 2f, bmp.height * 0.3f), min(bmp.width, bmp.height) * 0.2f, 0f)
        layers = layers + s
        selectedId = s.id
        dirty = true
    }

    fun select(p: Offset): Layer? {
        val hit = layers.lastOrNull { it.contains(p) }
        if (hit != null) selectedId = hit.id
        return hit
    }

    fun transformSelected(pan: Offset, zoom: Float, rotation: Float) {
        val bmp = photo ?: return
        val id = selectedId ?: return
        val maxSize = maxOf(bmp.width, bmp.height) * 2f
        val minSize = min(bmp.width, bmp.height) * 0.04f
        layers = layers.map { l ->
            if (l.id != id) l
            else l.moved(
                center = Offset(
                    (l.center.x + pan.x).coerceIn(0f, bmp.width.toFloat()),
                    (l.center.y + pan.y).coerceIn(0f, bmp.height.toFloat())
                ),
                size = (l.size * zoom).coerceIn(minSize, maxSize),
                rotation = l.rotation + rotation
            )
        }
        dirty = true
    }

    fun deleteSelected() {
        val id = selectedId ?: return
        layers = layers.filterNot { it.id == id }
        selectedId = layers.lastOrNull()?.id
        dirty = true
    }

    /** Ghép ảnh + các lớp thành ảnh cuối, lưu vào app và thư viện ảnh. */
    /** Các con vật có trong ảnh (để thêm vào bộ sưu tập khi lưu). */
    fun animalsInPhoto(): List<String> = layers.filterIsInstance<Layer.MaskLayer>().map { it.animalId }.distinct()

    fun save(onDone: (File?, Boolean) -> Unit) {
        val bmp = photo ?: return
        val snapshot = layers
        viewModelScope.launch {
            saving = true
            val out = withContext(Dispatchers.Default) { render(bmp, snapshot) }
            val file = store.saveCreation(out)
            val inGallery = file != null && store.exportToGallery(file)
            saving = false
            if (file != null) dirty = false
            onDone(file, inGallery)
        }
    }

    fun shareUri(file: File) = store.shareUri(file)

    companion object {
        fun render(photo: Bitmap, layers: List<Layer>): Bitmap {
            val out = photo.copy(Bitmap.Config.ARGB_8888, true)
            val canvas = Canvas(out.asImageBitmap())
            CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, canvas, Size(out.width.toFloat(), out.height.toFloat())) {
                layers.forEach { drawLayer(it) }
            }
            return out
        }
    }
}
