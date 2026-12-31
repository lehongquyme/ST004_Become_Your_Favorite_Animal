package com.tqascend.becomeanimal.app.ui.common

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Canvas
import kotlin.math.sin
import kotlin.random.Random

val AppPrimary = Color(0xFF7C4DFF)
val AppGreen = Color(0xFF26A69A)
val AppBg = Color(0xFFF6F1FF)

/**
 * Typography mặc định của Material đặt lineHeight cố định (vd 24sp) nên chữ cỡ lớn xuống dòng bị đè/cắt,
 * dấu tiếng Việt bị cụt; chữ nhỏ thì dòng cách quá xa. Bỏ lineHeight cố định để dòng theo đúng cỡ chữ.
 */
private val AppTypography = Typography().run {
    fun TextStyle.fix() = copy(lineHeight = TextUnit.Unspecified)
    copy(
        displayLarge = displayLarge.fix(), displayMedium = displayMedium.fix(), displaySmall = displaySmall.fix(),
        headlineLarge = headlineLarge.fix(), headlineMedium = headlineMedium.fix(), headlineSmall = headlineSmall.fix(),
        titleLarge = titleLarge.fix(), titleMedium = titleMedium.fix(), titleSmall = titleSmall.fix(),
        bodyLarge = bodyLarge.fix(), bodyMedium = bodyMedium.fix(), bodySmall = bodySmall.fix(),
        labelLarge = labelLarge.fix(), labelMedium = labelMedium.fix(), labelSmall = labelSmall.fix()
    )
}

@Composable
fun BecomeAnimalTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(primary = AppPrimary, secondary = AppGreen, background = AppBg, surface = Color.White),
        typography = AppTypography,
        content = content
    )
}

/** Kích thước action bar theo loại máy: tablet (cạnh ngắn ≥ 600dp) to hơn điện thoại. */
class AppBarMetrics(val height: Dp, val button: Dp, val titleSize: TextUnit, val minTitleSize: TextUnit, val gap: Dp)

@Composable
fun appBarMetrics(): AppBarMetrics {
    val sw = LocalConfiguration.current.smallestScreenWidthDp
    return if (sw >= 600) AppBarMetrics(64.dp, 52.dp, 28.sp, 16.sp, 12.dp)
    else AppBarMetrics(56.dp, 44.dp, 22.sp, 14.sp, 8.dp)
}

val AppBarTitleColor = Color(0xFF311B92)
private val AppBarIcon = Color.Black

/**
 * Khung action bar chung cho MỌI màn: trái - giữa - phải.
 * Tiêu đề luôn nằm đúng giữa màn hình, chừa đủ chỗ cho nút hai bên (bên nào rộng hơn thì chừa theo bên đó)
 * nên không bao giờ đè lên nút; tiêu đề dài (bản dịch dài, máy hẹp) tự thu nhỏ chữ, nhỏ hết mức mới hiện "…".
 */
@Composable
fun AppBarShell(
    modifier: Modifier = Modifier,
    left: @Composable RowScope.() -> Unit = {},
    center: @Composable () -> Unit = {},
    right: @Composable RowScope.() -> Unit = {}
) {
    val m = appBarMetrics()
    Layout(
        modifier = modifier.fillMaxWidth().padding(vertical = 8.dp).height(m.height),
        content = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(m.gap), content = left)
            Box(contentAlignment = Alignment.Center) { center() }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(m.gap), content = right)
        }
    ) { ms, c ->
        val loose = c.copy(minWidth = 0, minHeight = 0)
        val l = ms[0].measure(loose)
        val r = ms[2].measure(loose)
        val side = maxOf(l.width, r.width) + m.gap.roundToPx()
        val titleW = (c.maxWidth - side * 2).coerceAtLeast(0)
        val t = ms[1].measure(loose.copy(maxWidth = titleW))
        layout(c.maxWidth, c.maxHeight) {
            l.place(0, (c.maxHeight - l.height) / 2)
            r.place(c.maxWidth - r.width, (c.maxHeight - r.height) / 2)
            t.place((c.maxWidth - t.width) / 2, (c.maxHeight - t.height) / 2)
        }
    }
}

/** Nút tròn trắng dùng cho mọi action bar (44dp điện thoại / 52dp tablet). */
@Composable
fun AppBarButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    val m = appBarMetrics()
    Box(
        Modifier.size(m.button).shadow(3.dp, CircleShape).background(Color.White, CircleShape).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(icon, description, tint = AppBarIcon, modifier = Modifier.size(m.button * 0.55f)) }
}

/** Chỗ trống bằng đúng một nút, để giữ tiêu đề cân giữa khi một bên không có nút. */
@Composable
fun AppBarSpacer() = Spacer(Modifier.size(appBarMetrics().button))

@Composable
fun AppBarTitle(text: String, color: Color = AppBarTitleColor) {
    val m = appBarMetrics()
    AutoSizeText(text, maxSize = m.titleSize, minSize = m.minTitleSize, color = color, fontWeight = FontWeight.ExtraBold)
}

/** Chữ 1 dòng tự thu nhỏ cho vừa chỗ (Compose 1.7 chưa có sẵn autoSize); nhỏ hết mức thì cắt bằng "…". */
@Composable
fun AutoSizeText(
    text: String, maxSize: TextUnit, minSize: TextUnit, modifier: Modifier = Modifier,
    color: Color = Color.Unspecified, fontWeight: FontWeight? = null, textAlign: TextAlign = TextAlign.Center
) {
    var size by remember(text, maxSize) { mutableStateOf(maxSize) }
    var ready by remember(text, maxSize) { mutableStateOf(false) }
    Text(
        text, fontSize = size, fontWeight = fontWeight, color = color, maxLines = 1, softWrap = false,
        overflow = TextOverflow.Ellipsis, textAlign = textAlign,
        modifier = modifier.drawWithContent { if (ready) drawContent() },
        onTextLayout = { r ->
            if (r.hasVisualOverflow && size.value > minSize.value) size = (size.value - 1f).coerceAtLeast(minSize.value).sp
            else ready = true
        }
    )
}

@Composable
fun GameTopBar(title: String, onBack: () -> Unit, modifier: Modifier = Modifier, trailing: @Composable RowScope.() -> Unit = {}) {
    AppBarShell(
        modifier,
        left = { AppBarButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack) },
        center = { AppBarTitle(title) },
        right = trailing
    )
}

@Composable
fun BigButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = AppPrimary, enabled: Boolean = true) {
    Button(
        onClick = onClick, enabled = enabled, modifier = modifier.heightIn(min = 52.dp),
        shape = RoundedCornerShape(26.dp), colors = ButtonDefaults.buttonColors(containerColor = color)
    ) { Text(text, fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) }
}

@Composable
fun Loading() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
}

private class Particle(val x: Float, val y0: Float, val speed: Float, val size: Float, val color: Color, val phase: Float, val freq: Float)

@Composable
fun Confetti(modifier: Modifier = Modifier) {
    val colors = listOf(Color(0xFFFF5252), Color(0xFFFFC107), Color(0xFF4CAF50), Color(0xFF2196F3), Color(0xFFE040FB), Color(0xFFFF8A3D))
    val particles = remember {
        val r = Random(7)
        List(60) { Particle(r.nextFloat(), r.nextFloat(), 0.6f + r.nextFloat() * 0.8f, 8f + r.nextFloat() * 10f, colors[r.nextInt(colors.size)], r.nextFloat() * 6.28f, 1f + r.nextFloat() * 3f) }
    }
    val tState = rememberInfiniteTransition(label = "confetti")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(3500, easing = LinearEasing)), label = "t")
    Canvas(modifier.fillMaxSize()) {
        val t = tState.value          // đọc ở bước vẽ: chỉ vẽ lại, không recompose
        particles.forEach { p ->
            val y = ((p.y0 + t * p.speed) % 1f) * size.height
            val x = p.x * size.width + sin(t * 6.28f * p.freq + p.phase) * 30f
            rotate(t * 360f * p.freq, Offset(x, y)) {
                drawRect(p.color, Offset(x, y), Size(p.size, p.size * 1.6f))
            }
        }
    }
}

/** Lớp phủ kết quả (thắng / thua). */
@Composable
fun ResultOverlay(
    emoji: String, title: String, message: String, confetti: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.Center
    ) {
        if (confetti) Confetti()
        Card(Modifier.padding(32.dp).widthIn(max = 480.dp).fillMaxWidth(), shape = RoundedCornerShape(28.dp)) {
            Column(Modifier.padding(24.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(emoji, fontSize = 64.sp)
                Text(title, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
                Text(message, fontSize = 16.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(6.dp))
                content()
            }
        }
    }
}

/** Activity thật đằng sau LocalContext (LocalContext đã bị bọc bởi LocaleContext). */
@Composable
fun rememberActivity(): android.app.Activity {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    return remember(ctx) {
        generateSequence(ctx) { (it as? android.content.ContextWrapper)?.baseContext }
            .filterIsInstance<android.app.Activity>().first()
    }
}
