package com.tqascend.becomeanimal.app.ui.onboarding.permission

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

@AndroidEntryPoint
class PermissionActivity : BaseActivity() {
    // Giống ST001: native ads_native_collap_avg dưới nội dung, Continue hiện sau 3 giây, bấm thì hiện inter
    override val nativeInline = NativeInline(R.string.native_per)

    @Composable
    override fun ScreenContent() {
        PermissionScreen {
            prefs().edit().putBoolean("onboarded", true).apply()
            showInter { open(HomeActivity::class.java, clearTask = true) }
        }
    }
}
