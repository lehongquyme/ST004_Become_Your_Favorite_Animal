package com.tqascend.becomeanimal.app.ui.onboarding.splash

import android.content.Context
import androidx.compose.runtime.Composable
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.LoadAdError
import com.leking.ads.callback.InterCallback
import com.leking.ads.util.Admob
import com.tqascend.becomeanimal.app.R
import com.tqascend.becomeanimal.app.ui.base.BaseActivity
import com.tqascend.becomeanimal.app.ui.base.NativeInline
import com.tqascend.becomeanimal.app.ui.base.open
import com.tqascend.becomeanimal.app.ui.home.HomeActivity
import com.tqascend.becomeanimal.app.ui.language.LanguageActivity
import dagger.hilt.android.AndroidEntryPoint
import java.util.concurrent.atomic.AtomicBoolean

private fun Context.prefs() = getSharedPreferences("app", Context.MODE_PRIVATE)

/** Màn khởi động: hiện inter splash (giống ST001), rồi vào Home hoặc luồng onboarding lần đầu. */
@AndroidEntryPoint
class SplashActivity : BaseActivity() {
    private val navigated = AtomicBoolean(false)
    private var waitForAd = false

    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        if (isOnline() && !com.tqascend.becomeanimal.app.util.NoAds.active(this)) {
            waitForAd = true
            Admob.getInstance().loadSplashInterAds(
                this, getString(R.string.inter_splash), 30_000, 2_000,
                object : InterCallback() {
                    override fun onNextAction() = goNext()
                    override fun onAdFailedToLoad(error: LoadAdError?) = goNext()
                    override fun onAdFailedToShow(adError: AdError?) = goNext()
                }
            )
        }
    }

    @Composable
    override fun ScreenContent() {
        // Không có mạng thì chuyển màn ngay khi chạy xong thanh tiến trình
        SplashScreen { if (!waitForAd) goNext() }
    }

    private fun goNext() {
        if (!navigated.compareAndSet(false, true)) return
        runOnUiThread {
            if (isFinishing || isDestroyed) return@runOnUiThread
            val onboarded = prefs().getBoolean("onboarded", false)
            when {
                !onboarded -> open(LanguageActivity::class.java, finishSelf = true) {
                    putExtra(LanguageActivity.EXTRA_FIRST_RUN, true)
                }
                else -> open(HomeActivity::class.java, finishSelf = true)
            }
        }
    }
}
