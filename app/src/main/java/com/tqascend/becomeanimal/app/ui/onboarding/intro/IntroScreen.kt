package com.tqascend.becomeanimal.app.ui.onboarding.intro

import com.tqascend.becomeanimal.app.R
import androidx.compose.ui.res.stringResource
import android.Manifest
import android.content.Context
import androidx.compose.runtime.saveable.rememberSaveable
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Switch
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.tqascend.becomeanimal.app.ui.common.AppPrimary
import com.tqascend.becomeanimal.app.ui.common.BigButton
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// ── INTRO ───────────────────────────────────────────────────────────────────
private data class IntroPage(val emoji: String, val title: Int, val desc: Int, val color: Color)

private val introPages = listOf(
    IntroPage("🏝️", R.string.t_town, R.string.intro_town, Color(0xFF43A047)),
    IntroPage("🔮", R.string.t_quiz, R.string.intro_quiz, Color(0xFF7C4DFF)),
    IntroPage("📸", R.string.t_selfie, R.string.intro_selfie, Color(0xFFEC407A)),
    IntroPage("🖼️", R.string.t_gallery, R.string.intro_gallery, Color(0xFFFFA726))
)

@Composable
fun IntroScreen(onPageChanged: (Int) -> Unit = {}, onDone: () -> Unit) {
    val pager = rememberPagerState(pageCount = { introPages.size })
    LaunchedEffect(pager.currentPage) { onPageChanged(pager.currentPage) }
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == introPages.lastIndex
    Box(Modifier.fillMaxSize().background(Color(0xFFF6F1FF)).safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.fillMaxHeight().widthIn(max = 560.dp).fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDone) { Text(if (last) "" else stringResource(R.string.skip), fontSize = 16.sp) }
            }
            HorizontalPager(pager, Modifier.weight(1f)) { i ->
                val p = introPages[i]
                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Box(Modifier.size(200.dp).clip(CircleShape).background(p.color), contentAlignment = Alignment.Center) {
                        Text(p.emoji, fontSize = 100.sp)
                    }
                    Spacer(Modifier.height(32.dp))
                    Text(stringResource(p.title), fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, color = p.color)
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(p.desc), fontSize = 17.sp, textAlign = TextAlign.Center, color = Color(0xFF4527A0))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 16.dp)) {
                repeat(introPages.size) { i ->
                    Box(
                        Modifier.size(if (i == pager.currentPage) 24.dp else 10.dp, 10.dp).clip(CircleShape)
                            .background(if (i == pager.currentPage) AppPrimary else Color(0xFFD7CCC8))
                    )
                }
            }
            BigButton(
                if (last) stringResource(R.string.start) else stringResource(R.string.next),
                { if (last) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
                Modifier.fillMaxWidth()
            )
        }
    }
}
