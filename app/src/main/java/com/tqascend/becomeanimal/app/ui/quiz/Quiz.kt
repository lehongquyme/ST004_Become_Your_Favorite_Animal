package com.tqascend.becomeanimal.app.ui.quiz

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tqascend.becomeanimal.app.R
import com.tqascend.becomeanimal.app.model.Animal
import com.tqascend.becomeanimal.app.model.Animals
import com.tqascend.becomeanimal.app.model.Quiz
import com.tqascend.becomeanimal.app.model.Trait
import com.tqascend.becomeanimal.app.ui.common.AppPrimary
import com.tqascend.becomeanimal.app.ui.common.BigButton
import com.tqascend.becomeanimal.app.ui.common.Confetti
import com.tqascend.becomeanimal.app.ui.common.GameTopBar
import com.tqascend.becomeanimal.app.util.Analytics
import com.tqascend.becomeanimal.app.util.AppPrefs
import kotlinx.coroutines.delay

@androidx.annotation.StringRes
fun Trait.label(): Int = when (this) {
    Trait.BRAVE -> R.string.trait_brave
    Trait.CALM -> R.string.trait_calm
    Trait.SOCIAL -> R.string.trait_social
    Trait.CLEVER -> R.string.trait_clever
    Trait.PLAYFUL -> R.string.trait_playful
    Trait.LOYAL -> R.string.trait_loyal
}

/**
 * Quiz: 8 câu hỏi tính cách → phân tích → kết quả con vật.
 * [onBecome] mở màn selfie với con vật đó; [onShare] chia sẻ kết quả.
 */
@Composable
fun QuizScreen(onBack: () -> Unit, onBecome: (Animal) -> Unit, onShare: (Animal) -> Unit) {
    val ctx = LocalContext.current
    var picks by rememberSaveable { mutableStateOf(listOf<Int>()) }
    var resultId by rememberSaveable { mutableStateOf<String?>(null) }
    val total = Quiz.questions.size
    val analyzing = picks.size == total && resultId == null

    fun back() {
        when {
            resultId != null || picks.isEmpty() -> onBack()
            !analyzing -> picks = picks.dropLast(1)
        }
    }
    BackHandler { back() }

    LaunchedEffect(analyzing) {
        if (analyzing) {
            delay(1800)
            val a = Quiz.result(picks)
            AppPrefs.setMyAnimal(ctx, a.id)
            Analytics.log("quiz_result_${a.id}", a.id)
            com.tqascend.becomeanimal.app.util.Rewards.give(ctx, com.tqascend.becomeanimal.app.util.Rewards.Kind.QUIZ, toast = true)
            resultId = a.id
        }
    }

    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFFE1D5FF), Color(0xFFF6F1FF)))).safeDrawingPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(Modifier.widthIn(max = 600.dp).fillMaxSize().padding(horizontal = 16.dp)) {
            GameTopBar(stringResource(R.string.t_quiz), ::back)
            val result = Animals.byId(resultId)
            when {
                result != null -> ResultView(
                    result,
                    onBecome = { onBecome(result) },
                    onRetake = { picks = emptyList(); resultId = null },
                    onShare = { onShare(result) }
                )
                analyzing -> Analyzing()
                else -> QuestionView(picks.size, total) { answer -> picks = picks + answer }
            }
        }
    }
}

@Composable
private fun QuestionView(index: Int, total: Int, onPick: (Int) -> Unit) {
    val progress by animateFloatAsState((index + 1f) / total, label = "progress")
    Column(Modifier.fillMaxSize()) {
        Text(stringResource(R.string.quiz_progress, index + 1, total), fontSize = 14.sp, color = Color(0xFF5E35B1), fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)),
            color = AppPrimary, trackColor = Color.White
        )
        Spacer(Modifier.height(20.dp))
        AnimatedContent(
            targetState = index,
            transitionSpec = { (slideInHorizontally { it / 2 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 2 } + fadeOut()) },
            label = "question"
        ) { i ->
            val q = Quiz.questions[i]
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 140.dp)) {
                Text(
                    stringResource(q.text), fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF311B92),
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
                )
                Spacer(Modifier.height(8.dp))
                q.answers.forEachIndexed { ai, a ->
                    val shape = RoundedCornerShape(22.dp)
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 7.dp).shadow(4.dp, shape).background(Color.White, shape)
                            .clip(shape).clickable { onPick(ai) }.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(48.dp).background(Color(0xFFEDE7F6), CircleShape), contentAlignment = Alignment.Center) {
                            Text(a.emoji, fontSize = 26.sp)
                        }
                        Spacer(Modifier.width(14.dp))
                        Text(stringResource(a.text), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF4527A0), modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun Analyzing() {
    val t = rememberInfiniteTransition(label = "analyzing")
    val angle by t.animateFloat(-15f, 15f, infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "angle")
    var i by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(220); i = (i + 1) % Animals.all.size } }
    Column(Modifier.fillMaxSize().padding(bottom = 120.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(180.dp).shadow(8.dp, CircleShape).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
            Text(Animals.all[i].emoji, fontSize = 96.sp, modifier = Modifier.rotate(angle))
        }
        Spacer(Modifier.height(24.dp))
        Text(stringResource(R.string.quiz_analyzing), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color(0xFF4527A0), textAlign = TextAlign.Center)
    }
}

@Composable
private fun ResultView(a: Animal, onBecome: () -> Unit, onRetake: () -> Unit, onShare: () -> Unit) {
    val pop = remember { Animatable(0.3f) }
    LaunchedEffect(a.id) { pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 300f)) }
    Box(Modifier.fillMaxSize()) {
        Confetti()
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 140.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.quiz_you_are), fontSize = 18.sp, color = Color(0xFF5E35B1), fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            Box(
                Modifier.size(190.dp).scale(pop.value).shadow(10.dp, CircleShape)
                    .background(Brush.radialGradient(listOf(lerp(a.color, Color.White, 0.5f), a.color)), CircleShape),
                contentAlignment = Alignment.Center
            ) { Text(a.emoji, fontSize = 110.sp) }
            Spacer(Modifier.height(14.dp))
            Text(stringResource(a.nameRes), fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, color = a.color)
            Text(stringResource(a.titleRes), fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF4527A0))
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(a.primary, a.secondary).forEach { tr ->
                    Text(
                        stringResource(tr.label()), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White,
                        modifier = Modifier.background(a.color, RoundedCornerShape(14.dp)).padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                stringResource(a.descRes), fontSize = 16.sp, color = Color(0xFF424242), textAlign = TextAlign.Center,
                modifier = Modifier.shadow(3.dp, RoundedCornerShape(20.dp)).background(Color.White, RoundedCornerShape(20.dp)).padding(16.dp)
            )
            Spacer(Modifier.height(20.dp))
            BigButton(stringResource(R.string.quiz_become, stringResource(a.nameRes)), onBecome, Modifier.fillMaxWidth(), color = a.color)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                TextButton(onClick = onRetake) { Text("🔄 " + stringResource(R.string.quiz_retake), fontSize = 16.sp, color = Color(0xFF5E35B1)) }
                TextButton(onClick = onShare) { Text("📤 " + stringResource(R.string.quiz_share), fontSize = 16.sp, color = Color(0xFF5E35B1)) }
            }
        }
    }
}
