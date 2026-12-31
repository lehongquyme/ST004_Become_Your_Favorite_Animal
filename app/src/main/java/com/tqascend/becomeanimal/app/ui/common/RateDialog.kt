package com.tqascend.becomeanimal.app.ui.common

import androidx.compose.ui.res.stringResource
import android.app.Activity
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tqascend.becomeanimal.app.R
import com.tqascend.becomeanimal.app.util.AppPrefs
import com.tqascend.becomeanimal.app.util.RateHelper

enum class RateState { LOW, HIGH, CANCEL }

private val faces = listOf(R.drawable.ic_rate0, R.drawable.ic_rate1, R.drawable.ic_rate2, R.drawable.ic_rate3, R.drawable.ic_rate4, R.drawable.ic_rate5)
private val titles = listOf(R.string.rate_t0, R.string.rate_t_low, R.string.rate_t_low, R.string.rate_t_low, R.string.rate_t_high, R.string.rate_t_high)
private val descs = listOf(R.string.rate_s0, R.string.rate_s_low, R.string.rate_s_low, R.string.rate_s_low, R.string.rate_s_high, R.string.rate_s_high)

/** Hộp thoại đánh giá: 1-3 sao cảm ơn, 4-5 sao mở đánh giá của Google Play. */
@Composable
fun RateDialog(activity: Activity, onResult: (RateState) -> Unit) {
    val ctx = LocalContext.current
    var rating by remember { mutableIntStateOf(0) }
    Dialog(onDismissRequest = {}, properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)) {
        Card(shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Image(painterResource(faces[rating]), null, Modifier.size(72.dp))
                Spacer(Modifier.height(12.dp))
                Text(stringResource(titles[rating]), fontSize = 18.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
                Spacer(Modifier.height(6.dp))
                Text(stringResource(descs[rating]), fontSize = 14.sp, color = Color(0xFF757575), textAlign = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (i in 1..5) {
                        Text(
                            "★", fontSize = 40.sp,
                            color = if (i <= rating) Color(0xFFFFB300) else Color(0xFFD7D7D7),
                            modifier = Modifier.clickable { rating = i }
                        )
                    }
                }
                Spacer(Modifier.height(20.dp))
                BigButton(stringResource(R.string.rate_button), {
                    when {
                        rating == 0 -> Toast.makeText(ctx, ctx.getString(R.string.rate_pick), Toast.LENGTH_SHORT).show()
                        rating <= 3 -> {
                            AppPrefs.setRated(ctx)
                            Toast.makeText(ctx, ctx.getString(R.string.rate_thanks), Toast.LENGTH_SHORT).show()
                            onResult(RateState.LOW)
                        }
                        else -> {
                            AppPrefs.setRated(ctx)
                            RateHelper.reviewApp(activity) { onResult(RateState.HIGH) }
                        }
                    }
                }, Modifier.fillMaxWidth())
                TextButton(onClick = { onResult(RateState.CANCEL) }) { Text(stringResource(R.string.rate_later), color = Color(0xFF757575)) }
            }
        }
    }
}
