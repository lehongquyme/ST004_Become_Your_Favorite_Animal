package com.tqascend.becomeanimal.app.data

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** Khuôn mặt tìm được: tâm, bề rộng (px của ảnh) và góc nghiêng (độ, chiều kim đồng hồ). */
data class FoundFace(val cx: Float, val cy: Float, val width: Float, val rotation: Float)

/** Nhận diện khuôn mặt bằng ML Kit ngay trên máy (không gửi ảnh đi đâu). */
object FaceFinder {
    private val detector by lazy {
        FaceDetection.getClient(
            FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
                .setMinFaceSize(0.08f)
                .build()
        )
    }

    /** Các khuôn mặt, mặt to nhất đứng đầu. Lỗi hoặc không có mặt thì trả danh sách rỗng. */
    suspend fun find(bmp: Bitmap): List<FoundFace> = suspendCancellableCoroutine { cont ->
        runCatching {
            detector.process(InputImage.fromBitmap(bmp, 0))
                .addOnSuccessListener { faces ->
                    val list = faces.map { f ->
                        val b = f.boundingBox
                        // ML Kit: headEulerAngleZ dương = nghiêng ngược chiều kim đồng hồ
                        FoundFace(b.exactCenterX(), b.exactCenterY(), b.width().toFloat(), -f.headEulerAngleZ)
                    }.sortedByDescending { it.width }
                    if (cont.isActive) cont.resume(list)
                }
                .addOnFailureListener { if (cont.isActive) cont.resume(emptyList()) }
        }.onFailure { if (cont.isActive) cont.resume(emptyList()) }
    }
}
