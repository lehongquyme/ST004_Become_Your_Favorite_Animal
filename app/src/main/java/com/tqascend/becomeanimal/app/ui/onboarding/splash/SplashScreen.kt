package com.tqascend.becomeanimal.app.ui.onboarding.splash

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

// ── SPLASH ──────────────────────────────────────────────────────────────────
@Composable
fun SplashScreen(onDone: () -> Unit) {
    var target by remember { mutableFloatStateOf(0f) }
    val progress by animateFloatAsState(target, tween(1800), label = "splash")
    LaunchedEffect(Unit) {
        target = 1f
        delay(2000)
        onDone()
    }
    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF9575CD), Color(0xFFF3E5F5)))),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.widthIn(max = 400.dp).padding(32.dp)) {
            Text("🦊", fontSize = 96.sp)
            Text(stringResource(R.string.app_name), fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF4527A0), textAlign = TextAlign.Center)
            Text("🦁 🐱 🐼 🐰 🐷", fontSize = 28.sp)
            Spacer(Modifier.height(36.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)),
                color = Color(0xFF5E35B1), trackColor = Color.White
            )
        }
    }
}
