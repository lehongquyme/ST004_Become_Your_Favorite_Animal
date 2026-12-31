package com.tqascend.becomeanimal.app.ui.friends

import android.content.Intent
import androidx.compose.runtime.Composable
import com.tqascend.becomeanimal.app.ui.account.AccountActivity
import com.tqascend.becomeanimal.app.ui.base.BaseActivity
import dagger.hilt.android.AndroidEntryPoint

/** Bạn bè & Tin nhắn (mở từ Home). */
@AndroidEntryPoint
class FriendsActivity : BaseActivity() {
    @Composable
    override fun ScreenContent() {
        FriendsScreen(onBack = { finish() }, onLogin = { startActivity(Intent(this, AccountActivity::class.java)) })
    }
}
