package com.tqascend.becomeanimal.app.ui.selfie

import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import com.tqascend.becomeanimal.app.ui.base.BaseActivity
import com.tqascend.becomeanimal.app.ui.base.open
import com.tqascend.becomeanimal.app.ui.gallery.GalleryActivity
import dagger.hilt.android.AndroidEntryPoint

/** Màn hoá thú: chụp/chọn ảnh, tự đặt mặt nạ con vật lên mặt, thêm sticker rồi lưu/chia sẻ. Không đặt native để có chỗ chỉnh ảnh. */
@AndroidEntryPoint
class SelfieActivity : BaseActivity() {
    private val vm: SelfieViewModel by viewModels()

    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        vm.init(intent.getStringExtra(EXTRA_ANIMAL), com.tqascend.becomeanimal.app.util.TownPrefs.equipped(this))
    }

    @Composable
    override fun ScreenContent() {
        SelfieScreen(
            vm,
            onBack = { finish() },
            onOpenGallery = { showInter { open(GalleryActivity::class.java, finishSelf = true) } }
        )
    }

    companion object {
        const val EXTRA_ANIMAL = "animal"
    }
}
