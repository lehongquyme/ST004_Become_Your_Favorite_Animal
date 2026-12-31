package com.tqascend.becomeanimal.app.ui.language

import androidx.compose.runtime.Composable
import com.tqascend.becomeanimal.app.R
import com.tqascend.becomeanimal.app.ui.base.BaseActivity
import com.tqascend.becomeanimal.app.ui.base.NativeInline
import com.tqascend.becomeanimal.app.ui.base.open
import com.tqascend.becomeanimal.app.ui.onboarding.intro.IntroActivity
import dagger.hilt.android.AndroidEntryPoint

/** Giống ST001: native (ads_native_collap_avg) dưới danh sách, bấm Xong thì hiện inter rồi mới chuyển màn. */
@AndroidEntryPoint
class LanguageActivity : BaseActivity() {
    override val nativeInline = NativeInline(R.string.native_language)

    private val firstRun by lazy { intent.getBooleanExtra(EXTRA_FIRST_RUN, false) }

    @Composable
    override fun ScreenContent() {
        LanguageScreen(
            firstRun = firstRun,
            onDone = {
                showInter { if (firstRun) open(IntroActivity::class.java, finishSelf = true) else finish() }
            },
            onBack = { finish() }
        )
    }

    companion object {
        const val EXTRA_FIRST_RUN = "first_run"
    }
}
