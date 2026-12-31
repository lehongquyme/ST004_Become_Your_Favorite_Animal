package com.tqascend.becomeanimal.app.ui.noads

import android.content.Intent
import androidx.compose.runtime.Composable
import com.tqascend.becomeanimal.app.ui.account.AccountActivity
import com.tqascend.becomeanimal.app.ui.base.BaseActivity
import dagger.hilt.android.AndroidEntryPoint

/** Màn đổi điểm lấy thời gian không quảng cáo. */
@AndroidEntryPoint
class NoAdsActivity : BaseActivity() {
    @Composable
    override fun ScreenContent() {
        NoAdsScreen(onBack = { finish() }, onLogin = { startActivity(Intent(this, AccountActivity::class.java)) })
    }
}
