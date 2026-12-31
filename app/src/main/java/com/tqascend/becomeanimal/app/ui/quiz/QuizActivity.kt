package com.tqascend.becomeanimal.app.ui.quiz

import android.content.Intent
import androidx.compose.runtime.Composable
import com.tqascend.becomeanimal.app.R
import com.tqascend.becomeanimal.app.ui.base.BaseActivity
import com.tqascend.becomeanimal.app.ui.base.open
import com.tqascend.becomeanimal.app.ui.selfie.SelfieActivity
import com.tqascend.becomeanimal.app.util.Str
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class QuizActivity : BaseActivity() {
    override val nativeCollapId: Int = R.string.native_cl_quiz

    @Composable
    override fun ScreenContent() {
        QuizScreen(
            onBack = { finish() },
            onBecome = { a -> showInter { open(SelfieActivity::class.java, finishSelf = true) { putExtra(SelfieActivity.EXTRA_ANIMAL, a.id) } } },
            onShare = { a ->
                val text = Str.get(R.string.share_result_text, a.emoji, Str.get(a.nameRes), Str.get(a.titleRes)) +
                    "\nhttps://play.google.com/store/apps/details?id=$packageName"
                startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null))
            }
        )
    }
}
