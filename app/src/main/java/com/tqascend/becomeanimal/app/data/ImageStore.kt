package com.tqascend.becomeanimal.app.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max

/** Đọc ảnh chụp/chọn, lưu ảnh đã hoá thú vào bộ nhớ app ("Ảnh của tôi") và vào thư viện ảnh của máy. */
@Singleton
class ImageStore @Inject constructor(@ApplicationContext private val ctx: Context) {

    private val creationsDir get() = File(ctx.filesDir, "creations").apply { mkdirs() }

    /** File tạm cho camera ghi ảnh vào (qua FileProvider). */
    fun newCameraUri(): Uri {
        val dir = File(ctx.cacheDir, "camera").apply { mkdirs() }
        val f = File(dir, "photo_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(ctx, "${ctx.packageName}.provider", f)
    }

    /** Đọc ảnh, xoay đúng chiều theo EXIF, cạnh dài tối đa [maxSide] px. */
    suspend fun loadPhoto(uri: Uri, maxSide: Int = 1600): Bitmap? = withContext(Dispatchers.IO) {
        decode({ ctx.contentResolver.openInputStream(uri) }, maxSide)
    }

    private fun decode(open: () -> InputStream?, maxSide: Int): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open()?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0) return@runCatching null
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        var bmp = open()?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
            ?: return@runCatching null
        val orientation = open()?.use {
            ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL
        val m = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { m.postRotate(90f); m.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_TRANSVERSE -> { m.postRotate(270f); m.postScale(-1f, 1f) }
        }
        val longSide = max(bmp.width, bmp.height)
        if (longSide > maxSide) m.postScale(maxSide.toFloat() / longSide, maxSide.toFloat() / longSide)
        if (!m.isIdentity) bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
        // ảnh phần cứng không vẽ lại được bằng Canvas, chuyển về ARGB_8888 cho chắc
        if (bmp.config != Bitmap.Config.ARGB_8888) bmp = bmp.copy(Bitmap.Config.ARGB_8888, false)
        bmp
    }.getOrNull()

    /** Lưu ảnh đã hoá thú vào "Ảnh của tôi" trong app. Trả về file đã lưu. */
    suspend fun saveCreation(bmp: Bitmap): File? = withContext(Dispatchers.IO) {
        runCatching {
            val f = File(creationsDir, "animal_${System.currentTimeMillis()}.jpg")
            f.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }
            f
        }.getOrNull()
    }

    /** Lưu thêm 1 bản vào thư viện ảnh của máy (Pictures/BecomeAnimal). */
    suspend fun exportToGallery(file: File): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            if (Build.VERSION.SDK_INT >= 29) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, file.name)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/BecomeAnimal")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = ctx.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@runCatching false
                resolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } }
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                true
            } else {
                @Suppress("DEPRECATION")
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "BecomeAnimal").apply { mkdirs() }
                val out = File(dir, file.name)
                file.copyTo(out, overwrite = true)
                android.media.MediaScannerConnection.scanFile(ctx, arrayOf(out.absolutePath), arrayOf("image/jpeg"), null)
                true
            }
        }.getOrDefault(false)
    }

    fun creations(): List<File> =
        creationsDir.listFiles { f -> f.extension == "jpg" }?.sortedByDescending { it.lastModified() }.orEmpty()

    fun delete(file: File) = runCatching { file.delete() }

    fun shareUri(file: File): Uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.provider", file)

    suspend fun loadThumb(file: File, maxSide: Int): Bitmap? = withContext(Dispatchers.IO) {
        decode({ file.inputStream() }, maxSide)
    }
}
