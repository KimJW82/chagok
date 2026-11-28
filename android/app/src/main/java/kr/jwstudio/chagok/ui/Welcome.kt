package kr.jwstudio.chagok.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kr.jwstudio.chagok.data.Repository

/**
 * 첫 화면(시작 선택) — 시안 A4 세계: 뼈색 바탕 + 어두운 히어로 한 장(빛줄기·빛나며 그려지는 예시 경로·굴러가는 숫자),
 * 글줄 마스크 제목 '운행일지,' + 순환 단어, 차콜 알약 '혼자 시작하기'(주황 점 빛 + 한 번 반짝), 외곽선 '초대 코드'·'로그인'.
 * 로고를 길게 누르면 개발용 서버 주소 설정(화면에는 주소를 보이지 않는다).
 */
@Composable
fun WelcomeHero(vm: AppViewModel, onJoin: () -> Unit, onLogin: () -> Unit, onLocal: () -> Unit) {
    val session by vm.session.collectAsStateWithLifecycle()
    val still = reduceMotion()
    val buzz = rememberHaptic()
    var editUrl by remember { mutableStateOf(false) }
    val fromCurtain = remember { !IntroGate.open.value }
    val t = rememberTimeline(true, 3200)
    val c = LocalChagok.current

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val maxH = maxHeight
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).heightIn(min = maxH)
                .statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(10.dp))
            Wordmark(Modifier.rise(t, 0f, 500f, 8.dp).pointerLongPress { editUrl = true })
            Spacer(Modifier.height(18.dp))

            // ---- 어두운 히어로: 예시 운행 ----
            HeroSurface(
                Modifier.fillMaxWidth()
                    .onGloballyPositioned { IntroGate.heroRect.value = it.boundsInWindow() }
                    .graphicsLayer {
                        if (!fromCurtain) { val h = easeOutExpo(seg(t.value, 60f, 700f)); alpha = clamp01(h * 1.5f); translationY = (1f - h) * 24.dp.toPx() }
                    }
                    .glossOnce(t, 1800f),
            ) {
                HeroFx(t, moving = !still, modifier = Modifier.matchParentSize())
                Column(Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Kick("오늘 · 예시", modifier = Modifier.rise(t, 200f, 500f, 6.dp).weight(1f))
                        Text("09:12 → 09:41", style = MaterialTheme.typography.labelSmall, color = Palette.HeroSub, modifier = Modifier.rise(t, 260f, 500f, 6.dp))
                    }
                    Canvas(Modifier.fillMaxWidth().height(96.dp).padding(vertical = 8.dp)) {
                        val w = size.width; val h = size.height
                        val path = Path().apply {
                            moveTo(w * 0.03f, h * 0.80f)
                            cubicTo(w * 0.22f, h * 0.98f, w * 0.30f, h * 0.18f, w * 0.48f, h * 0.36f)
                            cubicTo(w * 0.62f, h * 0.50f, w * 0.70f, h * 0.90f, w * 0.82f, h * 0.55f)
                            cubicTo(w * 0.88f, h * 0.36f, w * 0.93f, h * 0.18f, w * 0.97f, h * 0.16f)
                        }
                        drawPath(path, Palette.HeroLine, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round))
                        val pm = PathMeasure().apply { setPath(path, false) }
                        val d = easeOut3(seg(t.value, 600f, 1500f))
                        if (d > 0f) {
                            val sg = Path(); pm.getSegment(0f, pm.length * d, sg, true)
                            glowPath(sg, Palette.OrangeBright, 4.dp.toPx(), glow = 6.dp.toPx())
                        }
                        val st = pm.getPosition(0f)
                        drawCircle(Color.White, 5.dp.toPx(), st); drawCircle(Palette.Night, 2.5.dp.toPx(), st)
                        val head = pm.getPosition(pm.length * d.coerceAtLeast(0.001f))
                        val pl = pulseTwice(t.value, 2200f)
                        if (pl > 0f) { val k = pl % 1f; drawCircle(Palette.OrangeBright.copy(alpha = (1 - k) * 0.8f), 6.dp.toPx() + 12.dp.toPx() * k, head, style = Stroke(2.dp.toPx())) }
                        drawCircle(Palette.Night, 8.dp.toPx(), head); glowDot(head, 5.dp.toPx(), Palette.OrangeBright)
                    }
                    Row(verticalAlignment = Alignment.Bottom) {
                        Column(Modifier.weight(1f)) {
                            Text("풍덕천동 → 역삼동", style = MaterialTheme.typography.titleMedium, color = Color.White)
                            Text("업무 · 거래처 미팅", style = MaterialTheme.typography.bodySmall, color = Palette.HeroSub)
                        }
                        RollingNumber(12.4, MaterialTheme.typography.displayLarge.copy(fontSize = 34.sp), Color.White, from = 0.0, delayMs = 600, durationMs = 1500,
                            unit = "킬로미터")
                        Text("km", style = MaterialTheme.typography.titleMedium, color = Palette.HeroMuted, modifier = Modifier.padding(start = 3.dp, bottom = 4.dp))
                    }
                }
            }

            Spacer(Modifier.height(28.dp))
            MaskedLine(t, 300f) { Text("운행일지,", style = heroType(), color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.semantics { heading() }) }
            MaskedLine(t, 410f) { RotatingLine(enabled = !still) }
            Text("버튼 한 번이면 국세청 양식까지.", style = MaterialTheme.typography.bodyLarge, color = c.sub,
                modifier = Modifier.padding(top = 10.dp).rise(t, 520f, 500f, 6.dp))

            Spacer(Modifier.weight(1f))
            Spacer(Modifier.height(24.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 12.dp)) {
                Box(Modifier.rise(t, 650f, 600f, 20.dp)) {
                    MorphButton("혼자 시작하기", onClick = onLocal, haptic = HapticFeedbackType.Confirm, dot = true, gloss = t to 2000f)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.rise(t, 720f, 600f, 20.dp)) {
                    MorphButton("초대 코드", onClick = onJoin, outlined = true, height = 54.dp, modifier = Modifier.weight(1f))
                    MorphButton("로그인", onClick = onLogin, outlined = true, height = 54.dp, modifier = Modifier.weight(1f))
                }
                Text("회사에서 초대 코드를 받았다면 초대 코드로 시작하세요.", style = MaterialTheme.typography.bodySmall, color = c.sub,
                    modifier = Modifier.padding(top = 2.dp).rise(t, 780f, 500f, 6.dp))
            }
        }
    }

    if (editUrl) ServerUrlDialog(session.serverUrl, onDismiss = { editUrl = false }) { url ->
        buzz(HapticFeedbackType.Confirm)
        kr.jwstudio.chagok.data.Graph.prefs.update { copy(serverUrl = Repository.normalizeUrl(url)) }
        editUrl = false
    }
}

@Composable
private fun heroType() = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold, fontSize = 40.sp, lineHeight = 50.sp, letterSpacing = (-1.4).sp)

/** 글줄 마스크 등장: 잘린 칸 안에서 아래 → 위 */
@Composable
private fun MaskedLine(t: androidx.compose.runtime.State<Float>, start: Float, content: @Composable () -> Unit) {
    Box(Modifier.clipToBounds()) {
        Box(Modifier.graphicsLayer { val p = easeOutExpo(seg(t.value, start, 720f)); translationY = (1f - p) * size.height * 1.1f; alpha = if (p <= 0f) 0.004f else 1f }) {
            content()
        }
    }
}

/** 두 번째 줄: 2.6초마다 아래에서 올라와 바뀐다(마지막 마침표만 주황) */
@Composable
private fun RotatingLine(enabled: Boolean) {
    val lines = remember { listOf("알아서 차곡차곡", "누락 없이 정확히", "국세청 양식으로") }
    var i by remember { mutableIntStateOf(0) }
    LaunchedEffect(enabled) { if (enabled) while (true) { delay(2600); i = (i + 1) % lines.size } }
    Row(verticalAlignment = Alignment.Bottom) {
        AnimatedContent(
            targetState = i, label = "heroLine",
            transitionSpec = {
                (slideInVertically(tween(560, easing = BrandEase)) { it } + fadeIn(tween(280))) togetherWith
                    (slideOutVertically(tween(440, easing = BrandEase)) { -it } + fadeOut(tween(200)))
            },
            modifier = Modifier.clipToBounds(),
        ) { idx -> Text(lines[idx], style = heroType(), color = MaterialTheme.colorScheme.onBackground, maxLines = 1) }
        Text(".", style = heroType(), color = LocalChagok.current.accent)
    }
}
