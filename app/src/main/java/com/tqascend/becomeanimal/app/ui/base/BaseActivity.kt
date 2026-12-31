package com.tqascend.becomeanimal.app.ui.base

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Resources
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Bundle
import android.text.TextUtils
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.LayoutRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.movableContentOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.LoadAdError
import com.leking.ads.callback.InterCallback
import com.leking.ads.util.Admob
import com.tqascend.becomeanimal.app.R
import com.tqascend.becomeanimal.app.util.NoAds
import com.tqascend.becomeanimal.app.ui.common.RewardVideoDialog
import com.tqascend.becomeanimal.app.ui.common.BecomeAnimalTheme
import com.tqascend.becomeanimal.app.util.Lang
import java.util.concurrent.atomic.AtomicBoolean

/** Context bọc Activity nhưng dùng Resources theo ngôn ngữ đã chọn. */
class LocaleContext(base: Context, private val res: Resources) : ContextWrapper(base) {
    override fun getResources(): Resources = res
}

/**
 * Activity gốc cho mọi màn hình (mỗi màn là 1 Activity riêng để Adsmod nhìn thấy theo từng màn, giống ST001).
 * Lo phần ngôn ngữ, ẩn thanh điều hướng, khoá dọc trên điện thoại, và khung quảng cáo native ở đáy màn.
 */
abstract class BaseActivity : ComponentActivity() {

    /** ID native collapsible hiện ở đáy màn; null = màn này không có native. */
    @StringRes
    protected open val nativeCollapId: Int? = null

    /**
     * Native thường nằm DƯỚI nội dung (nội dung co lên phía trên), giống native_ads của ST001
     * ở màn Language/Intro/Permission. Có shimmer trong lúc tải.
     */
    protected open val nativeInline: NativeInline? = null

    /** Ẩn/hiện native inline (Intro ẩn ở trang đầu, giống ST001). */
    protected val nativeInlineVisible = mutableStateOf(true)

    @Composable
    protected abstract fun ScreenContent()

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(Lang.wrap(newBase))
    }

    override fun onResume() {
        super.onResume()
        // đang dùng app thì không gửi thông báo nhắc trong 2 giờ tới
        com.tqascend.becomeanimal.app.util.Reminder.markOpened(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        hideNavigationBar()
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        if (resources.configuration.smallestScreenWidthDp < 600) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        Lang.code = Lang.current(this)
        setContent {
            // Đổi ngôn ngữ ngay trong Compose: không recreate Activity nên không bị nháy màn hình
            val lang = Lang.code
            val lctx = remember(lang) { LocaleContext(this, Lang.wrap(this).resources) }
            val cfg = lctx.resources.configuration
            val dir = if (TextUtils.getLayoutDirectionFromLocale(cfg.locales[0]) == View.LAYOUT_DIRECTION_RTL)
                LayoutDirection.Rtl else LayoutDirection.Ltr
            CompositionLocalProvider(
                LocalContext provides lctx,
                LocalConfiguration provides cfg,
                LocalLayoutDirection provides dir
            ) {
                BecomeAnimalTheme {
                    // giữ nguyên trạng thái màn hình khi quảng cáo native xuất hiện/ẩn (đổi nhánh layout không dựng lại màn)
                    val screen = remember { movableContentOf { ScreenContent() } }
                    NoAds.changes.intValue   // đổi điểm tắt quảng cáo xong thì dựng lại khung quảng cáo (ẩn đi)
                    val adId = nativeCollapId
                    val inline = nativeInline
                    when {
                        inline != null -> Column(Modifier.fillMaxSize()) {
                            Box(Modifier.weight(1f)) { screen() }
                            if (nativeInlineVisible.value) NativeInlineAd(inline)
                        }
                        adId == null -> screen()
                        // Native đè lên trên đáy màn (giống flNativeCollab của ST001), không đẩy nội dung lên
                        else -> Box(Modifier.fillMaxSize()) {
                            screen()
                            Box(Modifier.align(Alignment.BottomCenter).zIndex(1f)) { NativeCollapAd(adId) }
                        }
                    }
                    fallbackVideo.value?.let { fb ->
                        RewardVideoDialog(
                            onDone = { fallbackVideo.value = null; fb.onReward() },
                            onCancel = { fallbackVideo.value = null; fb.onFail() }
                        )
                    }
                }
            }
        }
        window.decorView.post { initAdsOnce() }
    }

    override fun onStop() {
        super.onStop()
        NoAds.refresh(this)   // hết hạn tắt quảng cáo thì bật lại quảng cáo mở app cho lần quay lại sau
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideNavigationBar()
    }

    private fun hideNavigationBar() {
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.navigationBars())
        }
    }

    /** Native thường + shimmer, tải 1 lần cho mỗi màn (giống Admob.loadNativeAd ở ST001). */
    @Composable
    private fun NativeInlineAd(ad: NativeInline) {
        if (!isOnline() || NoAds.active(this)) return
        AndroidView(
            modifier = Modifier.fillMaxWidth().navigationBarsPadding(),
            factory = { _ ->
                // Giữ lại frame đã tải để ẩn/hiện (Intro) không phải tải lại quảng cáo
                inlineFrame?.also { (it.parent as? android.view.ViewGroup)?.removeView(it) } ?: FrameLayout(this).also { frame ->
                    inlineFrame = frame
                    LayoutInflater.from(this).inflate(ad.shimmerLayout, frame, true)
                    frame.post {
                        Admob.getInstance().loadNativeAd(this, getString(ad.adId), frame, ad.layout)
                    }
                }
            }
        )
    }
    private var inlineFrame: FrameLayout? = null

    /** Khung native collapsible (giống flNativeCollab của ST001). */
    @Composable
    private fun NativeCollapAd(@StringRes adId: Int) {
        if (!isOnline() || NoAds.active(this)) return
        AndroidView(
            modifier = Modifier.fillMaxWidth().navigationBarsPadding(),
            factory = { _ ->
                FrameLayout(this).also { frame ->
                    Admob.getInstance().loadNativeCollapNotBanner(this, getString(adId), frame)
                }
            }
        )
    }

    /** Hiện inter rồi chạy [action] (luôn chạy đúng 1 lần, kể cả khi lỗi/không có mạng). */
    fun showInter(action: () -> Unit) {
        if (!isOnline() || NoAds.active(this)) { action(); return }
        val done = AtomicBoolean(false)
        fun next() { if (done.compareAndSet(false, true)) runOnUiThread(action) }
        Admob.getInstance().showInterAll(this, object : InterCallback() {
            override fun onNextAction() = next()
            override fun onAdClosed() = next()
            override fun onAdClosedByUser() = next()
            override fun onAdFailedToLoad(error: LoadAdError?) = next()
            override fun onAdFailedToShow(adError: AdError?) = next()
        }, increaseInterCount())
    }

    /** Banner của Adsmod (layout_banner) đặt trong Compose; không có mạng thì không hiện. */
    @Composable
    fun BannerAd(@StringRes adId: Int, modifier: Modifier = Modifier) {
        NoAds.changes.intValue
        if (!isOnline() || NoAds.active(this)) return
        AndroidView(
            modifier = modifier.fillMaxWidth(),
            factory = { _ ->
                FrameLayout(this).also { frame ->
                    LayoutInflater.from(this).inflate(com.leking.ads.R.layout.layout_banner, frame, true)
                    frame.post { runCatching { Admob.getInstance().loadBannerFragment(this, getString(adId), frame) } }
                }
            }
        )
    }

    /**
     * Quảng cáo có thưởng: chỉ gọi [onReward] khi người dùng xem xong; lỗi/không có mạng thì gọi [onFail].
     * Dùng cho phần thưởng xu trong game (không bắt buộc xem).
     */
    fun showReward(@StringRes adId: Int, onReward: () -> Unit, onFail: () -> Unit = {}) {
        // không tải được quảng cáo thật (mất mạng / hết quảng cáo) thì phát video dự phòng
        if (!isOnline()) { fallbackVideo.value = FallbackReward(onReward, onFail); return }
        val earned = AtomicBoolean(false)
        val ended = AtomicBoolean(false)
        fun end(failed: Boolean) {
            if (!ended.compareAndSet(false, true)) return
            runOnUiThread {
                when {
                    earned.get() -> onReward()
                    failed && !isFinishing && !isDestroyed -> fallbackVideo.value = FallbackReward(onReward, onFail)
                    else -> onFail()
                }
            }
        }
        Admob.getInstance().loadAndShowRewardAds(this, getString(adId), object : com.leking.ads.callback.RewardCallback() {
            override fun onEarnedReward(rewardItem: com.google.android.gms.ads.rewarded.RewardItem) { earned.set(true) }
            override fun onAdClosed() = end(failed = false)
            override fun onAdFailedToShow(codeError: Int) = end(failed = true)
            override fun onAdFailedToLoad() = end(failed = true)
        })
    }

    /** Video dự phòng đang phát (null = không). */
    private val fallbackVideo = mutableStateOf<FallbackReward?>(null)
    private class FallbackReward(val onReward: () -> Unit, val onFail: () -> Unit)

    private fun increaseInterCount(): Int {
        val prefs = getSharedPreferences("ads_count", MODE_PRIVATE)
        val count = prefs.getInt(KEY_INTER_COUNT, 0) + 1
        prefs.edit().putInt(KEY_INTER_COUNT, count).apply()
        return count
    }

    private fun initAdsOnce() {
        if (NoAds.active(this)) return   // đang tắt quảng cáo: khỏi tải trước inter/native (lần sau hết hạn sẽ tải)
        if (!adsInitialized.compareAndSet(false, true)) return
        Admob.getInstance().setTimeLimitShowAds(20_000)
        Admob.getInstance().loadNativeAll(this, getString(R.string.native_all))
        Admob.getInstance().loadInterAll(this, getString(R.string.inter_all))
    }

    fun isOnline(): Boolean {
        val cm = getSystemService(ConnectivityManager::class.java) ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    companion object {
        private const val KEY_INTER_COUNT = "GLOBAL_INTER_COUNT"
        private val adsInitialized = AtomicBoolean(false)
    }
}

/** Cấu hình native inline: ID quảng cáo, layout native và layout shimmer (đều lấy từ thư viện Adsmod). */
class NativeInline(
    @StringRes val adId: Int,
    @LayoutRes val layout: Int = com.leking.ads.R.layout.ads_native_collap_avg,
    @LayoutRes val shimmerLayout: Int = com.leking.ads.R.layout.ads_native_collap_avg_shimmer
)

/** Mở Activity khác; [finishSelf] để đóng màn hiện tại, [clearTask] để xoá hết các màn trước. */
fun Activity.open(cls: Class<out Activity>, finishSelf: Boolean = false, clearTask: Boolean = false, extras: Intent.() -> Unit = {}) {
    val i = Intent(this, cls).apply(extras)
    if (clearTask) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    startActivity(i)
    if (finishSelf && !clearTask) finish()
}
