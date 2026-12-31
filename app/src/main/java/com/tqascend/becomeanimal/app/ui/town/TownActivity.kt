package com.tqascend.becomeanimal.app.ui.town

import androidx.compose.runtime.Composable
import com.tqascend.becomeanimal.app.R
import com.tqascend.becomeanimal.app.ui.base.BaseActivity
import dagger.hilt.android.AndroidEntryPoint

/**
 * Thị trấn thú. Quảng cáo: banner trên cùng, inter khi vào mini-game/cửa hàng,
 * quảng cáo có thưởng (tự chọn xem) để nhân đôi xu hái quả hoặc nhận xu miễn phí ở cửa hàng.
 * Không đặt native ở đáy vì cần chỗ cho joystick và nút hành động.
 */
@AndroidEntryPoint
class TownActivity : BaseActivity() {
    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        // Thị trấn bắt buộc đăng nhập (ví dụ vừa đăng xuất ở máy khác / phiên hết hạn)
        if (!com.tqascend.becomeanimal.app.data.Account.isLoggedIn(this)) {
            startActivity(android.content.Intent(this, com.tqascend.becomeanimal.app.ui.account.AccountActivity::class.java))
            finish()
        }
    }

    @Composable
    override fun ScreenContent() {
        TownScreen(
            onExit = { finish() },
            showInter = { action -> showInter(action) },
            showReward = { ok, fail -> showReward(R.string.reward_coins, ok, fail) },
            banner = { BannerAd(R.string.banner_town) }
        )
    }
}
