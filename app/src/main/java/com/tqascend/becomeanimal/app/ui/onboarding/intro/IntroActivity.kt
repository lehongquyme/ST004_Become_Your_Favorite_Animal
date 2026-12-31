package com.tqascend.becomeanimal.app.ui.onboarding.intro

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
import com.tqascend.becomeanimal.app.ui.onboarding.permission.PermissionActivity

@AndroidEntryPoint
class IntroActivity : BaseActivity() {
    // Giống ST001: native ads_native_avg2, ẩn ở trang đầu, hiện từ trang thứ 2
    override val nativeInline = NativeInline(
        R.string.native_intro,
        layout = com.leking.ads.R.layout.ads_native_avg2,
        shimmerLayout = com.leking.ads.R.layout.ads_shimmer_avg2
    )

    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        nativeInlineVisible.value = false
        super.onCreate(savedInstanceState)
    }

    @Composable
    override fun ScreenContent() {
        IntroScreen(
            onPageChanged = { page -> nativeInlineVisible.value = page != 0 },
            onDone = { open(PermissionActivity::class.java, finishSelf = true) }
        )
    }
}
