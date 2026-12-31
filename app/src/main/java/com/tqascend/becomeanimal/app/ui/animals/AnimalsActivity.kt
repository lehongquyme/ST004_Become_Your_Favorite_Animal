package com.tqascend.becomeanimal.app.ui.animals

import androidx.compose.runtime.Composable
import com.tqascend.becomeanimal.app.R
import com.tqascend.becomeanimal.app.ui.base.BaseActivity
import com.tqascend.becomeanimal.app.ui.base.open
import com.tqascend.becomeanimal.app.ui.selfie.SelfieActivity
import com.tqascend.becomeanimal.app.util.Analytics
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class AnimalsActivity : BaseActivity() {
    override val nativeCollapId: Int = R.string.native_cl_animals

    @Composable
    override fun ScreenContent() {
        AnimalsScreen(
            onBack = { finish() },
            onBecome = { a ->
                Analytics.log("animals_become_${a.id}", a.id)
                showInter { open(SelfieActivity::class.java) { putExtra(SelfieActivity.EXTRA_ANIMAL, a.id) } }
            }
        )
    }
}
