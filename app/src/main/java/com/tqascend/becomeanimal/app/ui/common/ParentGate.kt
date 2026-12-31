package com.tqascend.becomeanimal.app.ui.common

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.tqascend.becomeanimal.app.R
import kotlin.random.Random

/**
 * Cổng phụ huynh: một phép nhân đơn giản cho người lớn trước khi rời app (mở store, link, chia sẻ app).
 * Google Play Families khuyến nghị có bước này với app có người dùng là trẻ em.
 */
@Composable
fun ParentGate(onPass: () -> Unit, onCancel: () -> Unit) {
    var round by remember { mutableIntStateOf(0) }
    val (a, b, options) = remember(round) {
        val a = Random.nextInt(3, 10); val b = Random.nextInt(3, 10); val ans = a * b
        val opts = (setOf(ans) + generateSequence { ans + Random.nextInt(-12, 13) }.filter { it > 0 && it != ans }.take(8)).take(4).shuffled()
        Triple(a, b, opts)
    }
    var wrong by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = onCancel) {
        Card(shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("👨‍👩‍👧", fontSize = 44.sp)
                Text(stringResource(R.string.gate_title), fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF311B92), textAlign = TextAlign.Center)
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.gate_question, a, b), fontSize = 18.sp, color = Color(0xFF424242), textAlign = TextAlign.Center)
                if (wrong) Text(stringResource(R.string.gate_wrong), fontSize = 14.sp, color = Color(0xFFE53935))
                Spacer(Modifier.height(14.dp))
                options.chunked(2).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { n ->
                            BigButton("$n", {
                                if (n == a * b) onPass() else { wrong = true; round++ }
                            }, Modifier.weight(1f))
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
                TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel), color = Color(0xFF757575)) }
            }
        }
    }
}
