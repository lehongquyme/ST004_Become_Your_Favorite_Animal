package com.tqascend.becomeanimal.app.ui.language

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tqascend.becomeanimal.app.R
import com.tqascend.becomeanimal.app.ui.common.AppBarButton
import com.tqascend.becomeanimal.app.ui.common.AppBarShell
import com.tqascend.becomeanimal.app.ui.common.AppBarSpacer
import com.tqascend.becomeanimal.app.ui.common.AppBarTitle
import com.tqascend.becomeanimal.app.util.Lang

/**
 * Màn chọn ngôn ngữ (giống app Photo-Frame): nền trắng, mỗi ngôn ngữ là 1 thẻ bo góc có bóng (cờ + tên + radio),
 * dòng đang chọn tô đặc màu chủ đạo. Ngôn ngữ hiện tại đứng đầu danh sách. Nút ✓ chỉ hiện khi đã chọn.
 * [firstRun] = lần mở app đầu tiên: chưa chọn sẵn ngôn ngữ nào, không có nút Back.
 */
@Composable
fun LanguageScreen(firstRun: Boolean, onDone: () -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val current = remember { Lang.current(ctx) }
    var selected by remember { mutableStateOf(if (firstRun) "" else current) }
    val list = remember { Lang.supported.sortedByDescending { it.first == current } }
    if (!firstRun) BackHandler(onBack = onBack)

    Column(
        Modifier.fillMaxSize().background(Color.White).safeDrawingPadding().padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().weight(1f)) {
            AppBarShell(
                left = { if (firstRun) AppBarSpacer() else AppBarButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack) },
                center = { AppBarTitle(stringResource(R.string.language_title)) },
                right = {
                    if (selected.isNotEmpty()) AppBarButton(Icons.Default.Check, "OK") { Lang.set(ctx, selected); onDone() }
                    else AppBarSpacer()
                }
            )
            LazyColumn(
                Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp, start = 4.dp, end = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(list, key = { it.first }) { (code, label) ->
                    val on = code == selected
                    val shape = RoundedCornerShape(16.dp)
                    val flag = label.substringBefore(' ')
                    val name = label.substringAfter(' ').trim()
                    Row(
                        Modifier.fillMaxWidth().height(56.dp).shadow(4.dp, shape)
                            .background(if (on) Color(0xFF7C4DFF) else Color.White, shape)
                            .clip(shape).clickable { selected = code }
                            .padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(flag, fontSize = 28.sp)
                        Spacer(Modifier.width(16.dp))
                        Text(name, fontSize = 18.sp, color = if (on) Color.White else Color.Black, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.weight(1f))
                        Box(
                            Modifier.size(22.dp).clip(CircleShape)
                                .background(if (on) Color.White else Color.Transparent)
                                .border(BorderStroke(2.dp, if (on) Color.White else Color(0xFFBDBDBD)), CircleShape),
                            contentAlignment = Alignment.Center
                        ) { if (on) Box(Modifier.size(10.dp).background(Color(0xFF7C4DFF), CircleShape)) }
                    }
                }
            }
        }
    }
}
