package com.tqascend.becomeanimal.app

import com.leking.ads.util.AdsApplication
import com.leking.ads.util.AppOpenManager
import com.tqascend.becomeanimal.app.ui.onboarding.splash.SplashActivity
import com.tqascend.becomeanimal.app.util.Str
import com.tqascend.becomeanimal.app.data.Account
import com.tqascend.becomeanimal.app.data.Cloud
import com.tqascend.becomeanimal.app.ui.account.AccountActivity
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.launch

@HiltAndroidApp
class BecomeAnimalApp : AdsApplication() {
    private val appScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Main)
    override fun onCreate() {
        super.onCreate()
        Str.app = this
        // Không hiện quảng cáo mở app (resume) đè lên màn Splash, vì Splash đã có inter riêng
        AppOpenManager.getInstance().disableAppResumeWithActivity(SplashActivity::class.java)
        // không chen quảng cáo khi quay lại từ màn chọn tài khoản Google / email đặt lại mật khẩu
        AppOpenManager.getInstance().disableAppResumeWithActivity(AccountActivity::class.java)
        // đã đăng nhập: thay đổi xu/đồ/XP tự đồng bộ lên mây
        // đã đăng nhập: tải dữ liệu từ mây (hoặc đẩy lên nếu chưa có), rồi tự đồng bộ mỗi khi xu/đồ/XP đổi
        com.tqascend.becomeanimal.app.util.NoAds.refresh(this)
        // đồng hồ theo giờ server cho điểm danh (chống chỉnh giờ máy)
        com.tqascend.becomeanimal.app.util.TrustedTime.init(this)
        // thông báo nhắc theo giờ mỗi ngày (sáng / trưa / tối)
        com.tqascend.becomeanimal.app.util.Reminder.createChannel(this)
        com.tqascend.becomeanimal.app.util.Reminder.schedule(this)
        if (Account.isLoggedIn(this)) {
            Cloud.startAutoSync(this)
            appScope.launch { runCatching { Cloud.pull(this@BecomeAnimalApp) }.onFailure { android.util.Log.w("Cloud", "pull failed", it) } }
        }
    }

    override fun enableAdsResume(): Boolean = true
    override fun getListTestDeviceId(): MutableList<String>? = null
    override fun getResumeAdId(): String = getString(R.string.open_resume)
    override fun buildDebug(): Boolean = false
}
