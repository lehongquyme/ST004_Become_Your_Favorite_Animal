package com.tqascend.becomeanimal.app.ui.account

import android.app.Activity
import androidx.compose.runtime.Composable
import com.tqascend.becomeanimal.app.ui.base.BaseActivity
import dagger.hilt.android.AndroidEntryPoint

/** Đăng nhập / đăng ký / hồ sơ. Trả RESULT_OK khi vừa đăng nhập xong (Home sẽ mở Thị trấn). */
@AndroidEntryPoint
class AccountActivity : BaseActivity() {
    @Composable
    override fun ScreenContent() {
        AccountScreen(
            onBack = { finish() },
            onSignedIn = { setResult(Activity.RESULT_OK); finish() },
            onSignedOut = { setResult(Activity.RESULT_CANCELED) }
        )
    }
}
