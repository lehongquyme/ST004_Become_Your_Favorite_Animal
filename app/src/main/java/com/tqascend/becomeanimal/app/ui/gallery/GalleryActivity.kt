package com.tqascend.becomeanimal.app.ui.gallery

import androidx.compose.runtime.Composable
import com.tqascend.becomeanimal.app.R
import com.tqascend.becomeanimal.app.data.ImageStore
import com.tqascend.becomeanimal.app.ui.base.BaseActivity
import com.tqascend.becomeanimal.app.ui.base.open
import com.tqascend.becomeanimal.app.ui.selfie.SelfieActivity
import com.tqascend.becomeanimal.app.util.AppPrefs
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class GalleryActivity : BaseActivity() {
    override val nativeCollapId: Int = R.string.native_cl_gallery

    @Inject lateinit var store: ImageStore

    @Composable
    override fun ScreenContent() {
        GalleryScreen(store, onBack = { finish() }, onCreate = {
            showInter {
                open(SelfieActivity::class.java, finishSelf = true) { AppPrefs.myAnimal(this@GalleryActivity)?.let { putExtra(SelfieActivity.EXTRA_ANIMAL, it) } }
            }
        })
    }
}
