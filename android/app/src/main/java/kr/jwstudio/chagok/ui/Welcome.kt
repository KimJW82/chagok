package kr.jwstudio.chagok.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kr.jwstudio.chagok.data.Repository
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val EaseOutExpo = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

/**
 * 첫 화면 — 흰 바탕 + 보라·핑크·파랑 오로라.
 * 안무(ms): 오로라 0 → 로고 120 → 제목 1줄 300 / 2줄 410 → 경로 카드 600(선이 그려지고 점이 달림, 계기판 굴림)
 *          → 떠다니는 칩 900 → 시작 버튼 1000. '애니메이션 제거' 설정이면 최종 상태로 바로.
 * 로고를 길게 누르면 개발용 서버 주소 설정.
 */
@Composable
fun WelcomeHero(vm: AppViewModel, onJoin: () -> Unit, onLogin: () -> Unit, onLocal: () -> Unit) {
    val session by vm.session.collectAsStateWithLifecycle()
    val still = reduceMotion()
    val buzz = rememberHaptic()
    var editUrl by remember { mutableStateOf(false) }
    val dark = LocalChagok.current.dark

    val aurora = remember { Animatable(if (still) 1f else 0f) }
    val logo = remember { Animatable(if (still) 1f else 0f) }
    val line1 = remember { Animatable(if (still) 1f else 0f) }
    val line2 = remember { Animatable(if (still) 1f else 0f) }
    val card = remember { Animatable(if (still) 1f else 0f) }
    val draw = remember { Animatable(if (still) 1f else 0f) }
    val chips = remember { Animatable(if (still) 1f else 0f) }
    val cta = remember { Animatable(if (still) 1f else 0f) }
    var km by remember { mutableStateOf(if (still) 12.4 else 0.0) }

    LaunchedEffect(Unit) {
        if (still) return@LaunchedEffect
        launch { aurora.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
        launch { delay(120); logo.animateTo(1f, tween(600, easing = EaseOutExpo)) }
        launch { delay(300); line1.animateTo(1f, tween(720, easing = EaseOutExpo)) }
        launch { delay(410); line2.animateTo(1f, tween(720, easing = EaseOutExpo)) }
        launch {
            delay(600)
            launch { card.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = 220f)) }
            delay(150)
            launch { draw.animateTo(1f, tween(1500, easing = FastOutSlowInEasing)) }
            val run = Animatable(0f)
            run.animateTo(12.4f, tween(1500, easing = FastOutSlowInEasing)) { km = value.toDouble() }
        }
        launch { delay(900); chips.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 200f)) }
        launch { delay(1000); cta.animateTo(1f, spring(dampingRatio = 0.85f, stiffness = 240f)) }
    }

    val ink = MaterialTheme.colorScheme.onBackground
    val sub = MaterialTheme.colorScheme.onSurfaceVariant

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Aurora(moving = !still, modifier = Modifier.fillMaxSize().graphicsLayer { alpha = aurora.value })

        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp)) {
            Spacer(Modifier.height(12.dp))
            Wordmark(
                Modifier
                    .graphicsLayer { alpha = logo.value; translationY = (1f - logo.value) * -24f }
                    .pointerInput(Unit) { detectTapGestures(onLongPress = { editUrl = true }) },
            )
            Spacer(Modifier.height(36.dp))

            Row(
                Modifier
                    .graphicsLayer { alpha = line1.value }
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.75f))
                    .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), CircleShape)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(Palette.BrandBrush))
                Spacer(Modifier.width(8.dp))
                Text("업무용 차량 운행기록부", style = MaterialTheme.typography.labelMedium, color = ink)
            }
            Spacer(Modifier.height(14.dp))
            MaskedLine(line1.value) {
                Text("운행일지,", style = heroType(), color = ink, modifier = Modifier.semantics { heading() })
            }
            MaskedLine(line2.value) { RotatingLine(enabled = !still) }
            Spacer(Modifier.height(10.dp))
            Text("버튼 한 번이면 국세청 양식까지.", style = MaterialTheme.typography.bodyLarge, color = sub,
                modifier = Modifier.graphicsLayer { alpha = line2.value })

            Spacer(Modifier.weight(1f))

            Box(Modifier.fillMaxWidth()) {
                RouteCard(
                    draw = draw.value, km = km, animate = !still, dark = dark,
                    modifier = Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 14.dp).graphicsLayer {
                        alpha = card.value
                        translationY = (1f - card.value) * 80f
                        val sc = 0.94f + 0.06f * card.value; scaleX = sc; scaleY = sc
                        rotationX = (1f - card.value) * 12f
                    },
                )
                FloatChip("자동 기록", Palette.Aqua, chips.value, !still, phase = 0f,
                    Modifier.align(Alignment.TopEnd).padding(end = 6.dp))
                FloatChip("업무비율 92%", Palette.Accent, chips.value, !still, phase = 0.5f,
                    Modifier.align(Alignment.BottomStart).padding(start = 8.dp))
            }

            Spacer(Modifier.weight(0.6f))

            Column(
                Modifier.graphicsLayer { alpha = cta.value; translationY = (1f - cta.value) * 120f },
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MorphButton(
                    "혼자 시작하기", onClick = onLocal, haptic = HapticFeedbackType.Confirm,
                    modifier = Modifier.shadow(18.dp, RoundedCornerShape(32.dp), ambientColor = Palette.Brand, spotColor = Palette.Brand)
                        .gloss(enabled = !still, radius = 32.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MorphButton("초대 코드", onClick = onJoin, outlined = true, height = 52.dp, rest = 26.dp,
                        content = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                    MorphButton("로그인", onClick = onLogin, outlined = true, height = 52.dp, rest = 26.dp,
                        content = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                }
                Text("회사에서 초대 코드를 받았다면 초대 코드로 시작하세요.",
                    style = MaterialTheme.typography.bodySmall, color = sub,
                    modifier = Modifier.padding(top = 2.dp, bottom = 8.dp))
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
private fun heroType() = MaterialTheme.typography.displayMedium.copy(
    fontWeight = FontWeight.ExtraBold, fontSize = 44.sp, lineHeight = 54.sp, letterSpacing = (-1.4).sp,
)

/** 줄 단위 마스크 등장: 잘린 칸 안에서 아래 → 위 */
@Composable
private fun MaskedLine(progress: Float, content: @Composable () -> Unit) {
    Box(Modifier.clipToBounds()) {
        Box(Modifier.graphicsLayer { translationY = (1f - progress) * size.height * 1.1f; alpha = if (progress <= 0f) 0f else 1f }) {
            content()
        }
    }
}

/** 두 번째 줄: 그라데이션 글자, 2.6초마다 아래에서 올라와 바뀐다 */
@Composable
private fun RotatingLine(enabled: Boolean) {
    val lines = remember { listOf("알아서 차곡차곡.", "누락 없이 정확히.", "국세청 양식으로.") }
    var i by remember { mutableIntStateOf(0) }
    LaunchedEffect(enabled) { if (enabled) while (true) { delay(2600); i = (i + 1) % lines.size } }
    AnimatedContent(
        targetState = i, label = "heroLine",
        transitionSpec = {
            (slideInVertically(tween(560, easing = EaseOutExpo)) { it } + fadeIn(tween(280))) togetherWith
                (slideOutVertically(tween(440, easing = EaseOutExpo)) { -it } + fadeOut(tween(200)))
        },
        modifier = Modifier.clipToBounds(),
    ) { idx ->
        Text(lines[idx], style = heroType().copy(brush = Brush.linearGradient(listOf(Palette.Brand, Palette.Purple, Palette.Accent))),
            maxLines = 1)
    }
}

/** 흐르는 오로라: 큰 원형 빛 네 개(보라·핑크·파랑·민트)가 천천히 궤도를 돈다 */
@Composable
fun Aurora(moving: Boolean, modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "aurora")
    val a by t.animateFloat(0f, 1f, infiniteRepeatable(tween(14000, easing = LinearEasing), RepeatMode.Restart), label = "a")
    val ph = if (moving) a else 0.12f
    Canvas(modifier) {
        val w = size.width; val h = size.height
        fun blob(c: Color, cx: Float, cy: Float, r: Float, alpha: Float) =
            drawCircle(Brush.radialGradient(listOf(c.copy(alpha = alpha), c.copy(alpha = 0f)), center = Offset(cx, cy), radius = r),
                radius = r, center = Offset(cx, cy))
        val k = (ph * 2 * PI).toFloat()
        blob(Palette.Brand, w * (0.85f + 0.10f * cos(k)), h * (0.10f + 0.05f * sin(k)), w * 0.75f, 0.30f)
        blob(Palette.Accent, w * (0.05f + 0.12f * sin(k)), h * (0.42f + 0.06f * cos(k)), w * 0.70f, 0.24f)
        blob(Palette.CommuteBlue, w * (0.95f - 0.10f * sin(k)), h * (0.70f + 0.05f * cos(k)), w * 0.70f, 0.20f)
        blob(Palette.Aqua, w * (0.30f + 0.08f * cos(k)), h * 0.95f, w * 0.55f, 0.12f)
    }
}

/** 유리 느낌 카드: 그려지는 경로 + 달리는 점 + 출발/도착 + 굴러가는 거리 */
@Composable
private fun RouteCard(draw: Float, km: Double, animate: Boolean, dark: Boolean, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(28.dp)
    val t = rememberInfiniteTransition(label = "pulse")
    val pulse by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart), label = "p")
    Column(
        modifier
            .shadow(24.dp, shape, ambientColor = Palette.Brand.copy(alpha = 0.5f), spotColor = Palette.Brand.copy(alpha = 0.5f))
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = if (dark) 0.85f else 0.92f))
            .border(BorderStroke(1.dp, Color.White.copy(alpha = if (dark) 0.08f else 0.9f)), shape)
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("오늘 · 업무", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.weight(1f))
            Text("09:12 → 09:41", style = MaterialTheme.typography.labelMedium.merge(Tnum), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(8.dp))
        val lineBase = MaterialTheme.colorScheme.outlineVariant
        Canvas(Modifier.fillMaxWidth().height(96.dp)) {
            val w = size.width; val h = size.height
            val path = Path().apply {
                moveTo(w * 0.04f, h * 0.78f)
                cubicTo(w * 0.22f, h * 0.95f, w * 0.30f, h * 0.20f, w * 0.48f, h * 0.38f)
                cubicTo(w * 0.62f, h * 0.52f, w * 0.70f, h * 0.88f, w * 0.82f, h * 0.55f)
                cubicTo(w * 0.88f, h * 0.38f, w * 0.92f, h * 0.22f, w * 0.96f, h * 0.20f)
            }
            drawPath(path, lineBase, style = Stroke(width = 10f, cap = StrokeCap.Round))
            val pm = PathMeasure().apply { setPath(path, false) }
            val len = pm.length
            val seg = Path()
            pm.getSegment(0f, len * draw, seg, true)
            drawPath(seg, Brush.linearGradient(listOf(Palette.Brand, Palette.Purple, Palette.Accent), start = Offset.Zero, end = Offset(w, 0f)),
                style = Stroke(width = 10f, cap = StrokeCap.Round))
            val start = pm.getPosition(0f)
            drawCircle(Color.White, 11f, start); drawCircle(Palette.Brand, 7f, start)
            val head = pm.getPosition(len * draw.coerceIn(0.001f, 1f))
            if (animate) drawCircle(Palette.Accent.copy(alpha = (1f - pulse) * 0.35f), 12f + 26f * pulse, head)
            drawCircle(Color.White, 14f, head); drawCircle(Palette.Accent, 9f, head)
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text("풍덕천동 → 역삼동", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text("거래처 미팅", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OdometerDrum(km, intDigits = 3, decimals = 1, cellHeight = 40.dp, animate = animate)
            Spacer(Modifier.width(6.dp))
            Text("km", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp))
        }
    }
}

/** 둥둥 떠 있는 칩(살짝 위아래로 흔들림) */
@Composable
private fun FloatChip(text: String, dot: Color, appear: Float, moving: Boolean, phase: Float, modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "float")
    val f by t.animateFloat(0f, 1f, infiniteRepeatable(tween(3200, easing = LinearEasing), RepeatMode.Restart), label = "f")
    val bob = if (moving) sin(((f + phase) * 2 * PI).toFloat()) * 6f else 0f
    Row(
        modifier
            .graphicsLayer {
                alpha = appear.coerceIn(0f, 1f)
                val s = 0.6f + 0.4f * appear; scaleX = s; scaleY = s
                translationY = bob * density
            }
            .shadow(10.dp, CircleShape, ambientColor = dot, spotColor = dot)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** 쌓인 기록 세 줄 — 공용 마크 */
@Composable
fun StackMark(modifier: Modifier = Modifier, unit: Dp = 10.dp) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(unit * 0.5f)) {
        Box(Modifier.size(width = unit * 3.6f, height = unit).clip(RoundedCornerShape(unit / 3)).background(Color.White))
        Box(Modifier.size(width = unit * 2.7f, height = unit).clip(RoundedCornerShape(unit / 3)).background(Color.White))
        Box(Modifier.size(width = unit * 1.6f, height = unit).clip(RoundedCornerShape(unit / 3)).background(Palette.Accent))
    }
}

/** 버튼 위를 지나가는 빛. 3.4초 주기, 앞 0.9초 동안만 지나간다 */
@Composable
fun Modifier.gloss(enabled: Boolean, radius: Dp): Modifier {
    if (!enabled) return this
    val t = rememberInfiniteTransition(label = "gloss")
    val p by t.animateFloat(0f, 1f, infiniteRepeatable(tween(3400, easing = LinearEasing), RepeatMode.Restart), label = "g")
    return this.clip(RoundedCornerShape(radius)).drawWithContent {
        drawContent()
        val k = p / 0.27f
        if (k < 1.2f) {
            val x = (k * 1.6f - 0.3f) * size.width
            drawRect(Brush.linearGradient(
                listOf(Color.Transparent, Color.White.copy(alpha = 0.30f), Color.Transparent),
                start = Offset(x - size.width * 0.16f, 0f), end = Offset(x + size.width * 0.16f, size.height)))
        }
    }
}
