package com.tqascend.becomeanimal.app.ui.animals

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.tqascend.becomeanimal.app.R
import com.tqascend.becomeanimal.app.model.Animal
import com.tqascend.becomeanimal.app.model.Animals
import com.tqascend.becomeanimal.app.ui.common.BigButton
import com.tqascend.becomeanimal.app.ui.common.GameTopBar
import com.tqascend.becomeanimal.app.ui.mask.drawMaskPreview
import com.tqascend.becomeanimal.app.ui.quiz.label
import com.tqascend.becomeanimal.app.util.AppPrefs

/** Danh sách 12 con vật; bấm vào để xem tính cách và hoá thân thành con đó. */
@Composable
fun AnimalsScreen(onBack: () -> Unit, onBecome: (Animal) -> Unit) {
    val ctx = LocalContext.current
    val mine = remember { AppPrefs.myAnimal(ctx) }
    val collected = remember { AppPrefs.collected(ctx) }
    var open by remember { mutableStateOf<Animal?>(null) }
    Box(Modifier.fillMaxSize().background(Color(0xFFF6F1FF)).safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 720.dp).fillMaxSize().padding(horizontal = 16.dp)) {
            GameTopBar(stringResource(R.string.t_animals), onBack)
            Text(
                stringResource(R.string.collect_progress, collected.size, Animals.all.size), fontSize = 15.sp, fontWeight = FontWeight.Bold,
                color = Color(0xFF4527A0), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
            )
            LazyVerticalGrid(
                GridCells.Adaptive(150.dp),
                contentPadding = PaddingValues(top = 6.dp, bottom = 140.dp, start = 4.dp, end = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(Animals.all, key = { it.id }) { a ->
                    val shape = RoundedCornerShape(24.dp)
                    Column(
                        Modifier.fillMaxWidth().shadow(5.dp, shape).background(Color.White, shape).clip(shape)
                            .clickable {
                                open = a
                                // xem mỗi con vật: +💎 +XP (mỗi con 1 lần/ngày)
                                com.tqascend.becomeanimal.app.util.Rewards.give(ctx, com.tqascend.becomeanimal.app.util.Rewards.Kind.ANIMAL, key = a.id, toast = true)
                            }.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            Modifier.fillMaxWidth().aspectRatio(1.2f).background(lerp(a.color, Color.White, 0.75f), RoundedCornerShape(18.dp)),
                            contentAlignment = Alignment.TopEnd
                        ) {
                            Canvas(Modifier.fillMaxSize()) { drawMaskPreview(a.mask) }
                            Text(if (a.id in collected) "🏆" else a.emoji, fontSize = 28.sp, modifier = Modifier.padding(6.dp))
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(stringResource(a.nameRes), fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = a.color)
                        Text(stringResource(a.titleRes), fontSize = 12.sp, color = Color(0xFF616161), textAlign = TextAlign.Center, maxLines = 2)
                        if (a.id == mine) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                stringResource(R.string.animals_mine), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White,
                                modifier = Modifier.background(a.color, RoundedCornerShape(10.dp)).padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
    open?.let { a -> AnimalDialog(a, onClose = { open = null }, onBecome = { open = null; onBecome(a) }) }
}

@Composable
private fun AnimalDialog(a: Animal, onClose: () -> Unit, onBecome: () -> Unit) {
    Dialog(onDismissRequest = onClose) {
        Card(shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(110.dp).background(lerp(a.color, Color.White, 0.6f), CircleShape), contentAlignment = Alignment.Center) {
                    Text(a.emoji, fontSize = 64.sp)
                }
                Spacer(Modifier.height(10.dp))
                Text(stringResource(a.nameRes), fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = a.color)
                Text(stringResource(a.titleRes), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF4527A0), textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(a.primary, a.secondary).forEach { tr ->
                        Text(
                            stringResource(tr.label()), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White,
                            modifier = Modifier.background(a.color, RoundedCornerShape(12.dp)).padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(stringResource(a.descRes), fontSize = 15.sp, color = Color(0xFF424242), textAlign = TextAlign.Center)
                Spacer(Modifier.height(18.dp))
                BigButton(stringResource(R.string.quiz_become, stringResource(a.nameRes)), onBecome, Modifier.fillMaxWidth(), color = a.color)
                TextButton(onClick = onClose) { Text(stringResource(R.string.close), color = Color(0xFF757575)) }
            }
        }
    }
}
