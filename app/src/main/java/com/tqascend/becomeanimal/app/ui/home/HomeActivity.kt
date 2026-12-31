package com.tqascend.becomeanimal.app.ui.home

import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import android.app.Activity
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import com.tqascend.becomeanimal.app.data.Account
import com.tqascend.becomeanimal.app.ui.account.AccountActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.tqascend.becomeanimal.app.ui.common.NoNetworkDialog
import com.tqascend.becomeanimal.app.util.Net
import com.tqascend.becomeanimal.app.R
import com.tqascend.becomeanimal.app.ui.animals.AnimalsActivity
import com.tqascend.becomeanimal.app.ui.base.BaseActivity
import com.tqascend.becomeanimal.app.ui.base.open
import com.tqascend.becomeanimal.app.ui.gallery.GalleryActivity
import com.tqascend.becomeanimal.app.ui.language.LanguageActivity
import com.tqascend.becomeanimal.app.ui.quiz.QuizActivity
import com.tqascend.becomeanimal.app.ui.selfie.SelfieActivity
import com.tqascend.becomeanimal.app.ui.town.TownActivity
import com.tqascend.becomeanimal.app.util.Analytics
import com.tqascend.becomeanimal.app.util.AppPrefs
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class HomeActivity : BaseActivity() {
    private var pendingTown = false
    override val nativeCollapId: Int = R.string.native_cl_home

    @Composable
    override fun ScreenContent() {
        var noNet by remember { mutableStateOf(false) }
        // đăng nhập xong thì vào thẳng Thị trấn
        val signIn = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
            if (r.resultCode == Activity.RESULT_OK && pendingTown) showInter { open(TownActivity::class.java) }
            pendingTown = false
        }
        var noNetFriends by remember { mutableStateOf(false) }
        if (noNet) NoNetworkDialog(
            onRetry = { if (Net.isOnline(this)) { noNet = false; showInter { open(TownActivity::class.java) } } },
            onDismiss = { noNet = false }
        )
        if (noNetFriends) NoNetworkDialog(
            onRetry = { if (Net.isOnline(this)) { noNetFriends = false; open(com.tqascend.becomeanimal.app.ui.friends.FriendsActivity::class.java) } },
            onDismiss = { noNetFriends = false },
            message = R.string.net_friends_msg
        )
        HomeScreen(onNavigate = { route ->
            // Log khi bấm item ở Home: home_click_quiz / selfie / animals / gallery / language
            Analytics.log("home_click_$route", route)
            val target: Class<out Activity>? = when (route) {
                "quiz" -> QuizActivity::class.java
                "town" -> TownActivity::class.java
                "selfie" -> SelfieActivity::class.java
                "animals" -> AnimalsActivity::class.java
                "gallery" -> GalleryActivity::class.java
                "language" -> LanguageActivity::class.java
                "account" -> AccountActivity::class.java
                "noads" -> com.tqascend.becomeanimal.app.ui.noads.NoAdsActivity::class.java
                "friends" -> com.tqascend.becomeanimal.app.ui.friends.FriendsActivity::class.java
                else -> null
            }
            when {
                target == null -> Unit
                route == "language" -> open(target)
                // Thị trấn là chế độ online: phải có mạng mới vào được
                route == "town" && !Net.isOnline(this) -> { noNet = true; Analytics.log("town_no_network") }
                // Thị trấn bắt buộc đăng nhập
                route == "town" && !Account.isLoggedIn(this) -> { pendingTown = true; signIn.launch(Intent(this, AccountActivity::class.java)) }
                // Bạn bè & Tin nhắn chỉ dùng được khi có mạng (đã đăng nhập mà mất mạng thì báo luôn)
                route == "friends" && Account.isLoggedIn(this) && !Net.isOnline(this) -> { noNetFriends = true; Analytics.log("friends_no_network") }
                route == "account" || route == "noads" || route == "friends" || route == "gallery" -> open(target)
                route == "selfie" -> showInter {
                    open(target) { AppPrefs.myAnimal(this@HomeActivity)?.let { putExtra(SelfieActivity.EXTRA_ANIMAL, it) } }
                }
                else -> showInter { open(target) }
            }
        })
    }
}
