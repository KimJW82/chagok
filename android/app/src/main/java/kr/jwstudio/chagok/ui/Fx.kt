package kr.jwstudio.chagok.ui

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.wrapContentWidth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

// =====================================================================
// 모션 문법 (시안 A4의 render(t)를 그대로 옮긴 것)
// =====================================================================

/** 브랜드 곡선 cubic-bezier(0.16, 1, 0.3, 1) */
val BrandEase = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

fun clamp01(x: Float) = x.coerceIn(0f, 1f)
/** 구간 진행률: a ms 부터 d ms 동안 0→1 */
fun seg(t: Float, a: Float, d: Float) = clamp01((t - a) / d)
fun easeOut3(x: Float) = 1f - (1f - clamp01(x)).pow(3)
fun easeOutExpo(x: Float) = clamp01(x).let { if (it >= 1f) 1f else 1f - 2f.pow(-10f * it) }
fun easeInCubic(x: Float) = clamp01(x).pow(3)
/** 감쇠 스프링 모양(살짝 넘쳤다 돌아옴) */
fun springy(x: Float, k: Float = 7f, w: Float = 11f) = clamp01(x).let { if (it >= 1f) 1f else 1f - exp(-k * it) * cos(w * it) }

/** 시스템 '애니메이션 제거'를 따른다 */
@Composable
fun reduceMotion(): Boolean {
    val ctx = LocalContext.current
    return remember {
        Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

/** 짧은 촉각 피드백. 시스템 '터치 진동' 설정을 따른다 */
@Composable
fun rememberHaptic(): (HapticFeedbackType) -> Unit {
    val h = LocalHapticFeedback.current
    return remember(h) { { t: HapticFeedbackType -> h.performHapticFeedback(t) } }
}

/**
 * 인트로(스플래시 이어지는 화면)가 끝날 때까지 화면 등장 연출을 기다리게 하는 문.
 * 인트로가 없으면 처음부터 열려 있다.
 */
object IntroGate {
    val open = MutableStateFlow(true)
    /** 인트로가 끝나며 줄어들어 들어갈 자리(히어로 카드)의 창 좌표. 없으면 그냥 사라진다 */
    val heroRect = MutableStateFlow<androidx.compose.ui.geometry.Rect?>(null)
    /** 이번 프로세스에서 '혼자 쓰기 설정'을 막 끝냈는지 → 첫 운행 탭에 '준비됐어요' 연출 1회 */
    var justSetUp = false
    /** 이번 프로세스에서 운행 탭 등장 연출을 이미 보여 줬는지(두 번째부터 생략) */
    var drivePlayed = false
    var recordsPlayed = false
}

/**
 * 한 화면의 등장 시간축(ms). play=false 또는 모션 제거면 처음부터 끝 값(아주 큰 수).
 * 값은 State로 돌려주므로 graphicsLayer/draw 안에서 읽으면 다시 그리기만 일어난다.
 */
@Composable
fun rememberTimeline(play: Boolean, totalMs: Int, key: Any? = Unit, waitIntro: Boolean = true): State<Float> {
    val still = reduceMotion()
    val run = play && !still
    val t = remember(key) { mutableFloatStateOf(if (run) 0f else 1e7f) }
    LaunchedEffect(key, run) {
        if (!run) { t.floatValue = 1e7f; return@LaunchedEffect }
        if (waitIntro) IntroGate.open.first { it }
        val start = withFrameMillis { it }
        while (true) {
            val now = withFrameMillis { it }
            t.floatValue = (now - start).toFloat()
            if (now - start > totalMs) break
        }
        t.floatValue = 1e7f
    }
    return t
}

/** 아래에서 떠오르며 나타남(A4 rise) */
fun Modifier.rise(t: State<Float>, start: Float, dur: Float = 500f, dy: Dp = 14.dp): Modifier = graphicsLayer {
    val p = easeOut3(seg(t.value, start, dur))
    // 완전 0이면 그리기를 건너뛰어 첫 등장 프레임에 글자 래스터가 몰린다 → 거의 0으로 미리 그려 둔다
    alpha = clamp01(p * 1.4f).coerceAtLeast(0.004f)
    translationY = (1f - p) * dy.toPx()
}

// =====================================================================
// 재질: 테두리 대신 겹친 그림자 + 위 하이라이트
// =====================================================================

/** 카드 재질. 1px 약한 그림자 + 큰 부드러운 그림자 + 위쪽 안쪽 하이라이트 */
@Composable
fun Modifier.softCard(radius: Dp = 18.dp, color: Color = LocalChagok.current.card, elevation: Dp = 10.dp): Modifier {
    val dark = LocalChagok.current.dark
    val shape = RoundedCornerShape(radius)
    return this
        .shadow(elevation, shape, ambientColor = Color(0xFF281F14).copy(alpha = if (dark) 0.5f else 0.10f),
            spotColor = Color(0xFF281F14).copy(alpha = if (dark) 0.6f else 0.14f))
        .clip(shape)
        .background(color)
        .drawWithContent {
            drawContent()
            // inset 0 1px 0 rgba(255,255,255,.9)
            drawRoundRect(
                Brush.verticalGradient(0f to Color.White.copy(alpha = if (dark) 0.06f else 0.9f), 1.dp.toPx() / size.height to Color.Transparent),
                cornerRadius = CornerRadius(radius.toPx()),
            )
        }
}

// =====================================================================
// 빛: 그래프 표식에만. 같은 경로를 굵고 투명하게 여러 번 겹쳐 그린다.
// =====================================================================

fun DrawScope.glowPath(path: Path, color: Color, width: Float, glow: Float = 6.dp.toPx(), strength: Float = 1f) {
    val passes = floatArrayOf(2.0f, 1.25f, 0.6f)
    val alphas = floatArrayOf(0.08f, 0.14f, 0.24f)
    for (i in passes.indices) {
        drawPath(path, color.copy(alpha = alphas[i] * strength), style = Stroke(width + glow * passes[i], cap = StrokeCap.Round))
    }
    drawPath(path, color, style = Stroke(width, cap = StrokeCap.Round))
}

fun DrawScope.glowDot(center: Offset, r: Float, color: Color, glow: Float = 6.dp.toPx(), strength: Float = 1f) {
    drawCircle(color.copy(alpha = 0.10f * strength), r + glow, center)
    drawCircle(color.copy(alpha = 0.18f * strength), r + glow * 0.55f, center)
    drawCircle(color, r, center)
}

fun DrawScope.glowRoundRect(topLeft: Offset, size: Size, radius: Float, color: Color, glow: Float = 6.dp.toPx(), strength: Float = 1f) {
    val steps = floatArrayOf(1f, 0.6f, 0.3f)
    val alphas = floatArrayOf(0.07f, 0.12f, 0.2f)
    for (i in steps.indices) {
        val g = glow * steps[i]
        drawRoundRect(color.copy(alpha = alphas[i] * strength), Offset(topLeft.x - g, topLeft.y - g),
            Size(size.width + 2 * g, size.height + 2 * g), CornerRadius(radius + g))
    }
    drawRoundRect(color, topLeft, size, CornerRadius(radius))
}

// =====================================================================
// 한 번 훑는 빛(gloss) — 카드마다 한 번
// =====================================================================

fun Modifier.glossOnce(t: State<Float>, start: Float, dur: Float = 900f, alpha: Float = 0.22f): Modifier = drawWithContent {
    drawContent()
    val p = seg(t.value, start, dur)
    if (p > 0f && p < 1f) {
        val w = size.width * 0.3f
        val x = -size.width * 0.4f + p * size.width * 1.7f
        drawRect(Brush.linearGradient(
            listOf(Color.Transparent, Color.White.copy(alpha = alpha), Color.Transparent),
            start = Offset(x, 0f), end = Offset(x + w, size.height * 0.35f)))
    }
}

// =====================================================================
// 어두운 히어로의 빛 띠(느리게 흐름 — 유일한 무한 반복)와 혜성(날아와 머문 뒤 살짝 떠다님)
// =====================================================================

private data class Flow(val top: Float, val width: Float, val color: Color, val period: Float, val phase: Float)
private val Flows = listOf(
    Flow(0.16f, 0.40f, Palette.OrangeBright, 7f, 0f), Flow(0.38f, 0.30f, Palette.OrangeCream, 9f, -3f),
    Flow(0.62f, 0.46f, Palette.OrangeBright, 8f, -5f), Flow(0.80f, 0.24f, Color.White, 11f, -2f),
)

private data class Comet(val rightFrac: Float, val topFrac: Float, val w: Dp, val h: Dp, val alpha: Float, val head: Color, val tail: Color, val delay: Float)
private val Comets = listOf(
    Comet(0.34f, 0.06f, 170.dp, 14.dp, 0.55f, Palette.OrangeBright, Palette.OrangeBright.copy(alpha = 0.35f), 250f),
    Comet(0.44f, 0.40f, 120.dp, 10.dp, 0.45f, Palette.OrangeCream, Palette.OrangeCream.copy(alpha = 0.30f), 500f),
    Comet(0.02f, 0.02f, 80.dp, 7.dp, 0.5f, Color.White, Color.White.copy(alpha = 0.18f), 750f),
)

/**
 * 히어로 배경 효과. [t] 등장 시간축(ms), [moving] 빛 띠가 흐르는지(모션 제거면 false).
 * [flowCount]/[cometCount]로 밀도 조절.
 */
@Composable
fun HeroFx(t: State<Float>, moving: Boolean, modifier: Modifier = Modifier, flowCount: Int = 4, cometCount: Int = 3) {
    // 빛 띠는 화면에 들어온 뒤 12초만 흐르고 멈춘다(배터리: 무한 다시 그리기 금지). 화면을 다시 열면 다시 흐름.
    val clock = remember { mutableFloatStateOf(3.2f) }
    LaunchedEffect(moving) {
        if (!moving) return@LaunchedEffect
        val start = withFrameMillis { it }
        while (true) {
            val now = withFrameMillis { it }
            clock.floatValue = 3.2f + (now - start) / 1000f
            if (now - start > 12_000) break
        }
    }
    Canvas(modifier.clipToBounds()) {
        val w = size.width; val h = size.height
        val secs = clock.value
        // 빛 띠: -32° 기울어진 넓은 판 위를 오른쪽으로 흐름
        rotate(-32f, Offset(w / 2, h / 2)) {
            val bw = w * 1.8f; val bh = h * 1.8f; val left = (w - bw) / 2; val top = (h - bh) / 2
            Flows.take(flowCount).forEach { f ->
                val p = (((secs - f.phase) / f.period) % 1f + 1f) % 1f
                val lw = bw * f.width
                val x = left - bw * 0.3f + p * lw * 2.6f + p * bw * 0.2f
                val y = top + bh * f.top
                drawLine(Brush.horizontalGradient(listOf(Color.Transparent, f.color.copy(alpha = 0.45f)), startX = x, endX = x + lw),
                    Offset(x, y), Offset(x + lw, y), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
            }
        }
        // 혜성
        val tv = t.value
        Comets.take(cometCount).forEachIndexed { i, c ->
            val p = easeOutExpo(seg(tv, c.delay, 1200f))
            if (p <= 0f) return@forEachIndexed
            val cw = c.w.toPx(); val ch = c.h.toPx()
            val right = w * (1f - c.rightFrac); val y = h * c.topFrac + ch / 2
            val drift = if (moving) sin((secs - c.delay / 1000f) * 0.9f + i) * 0.08f * clamp01((tv - c.delay - 1200f) / 1000f) else 0f
            val shift = ((1f - p) * -1.4f + drift) * cw
            rotate(-32f, Offset(right, y)) {
                val x1 = right - cw + shift; val x2 = right + shift
                drawLine(Brush.horizontalGradient(0f to Color.Transparent, 0.62f to c.tail, 1f to c.head, startX = x1, endX = x2),
                    Offset(x1 + ch / 2, y), Offset(x2 - ch / 2, y), strokeWidth = ch, cap = StrokeCap.Round, alpha = c.alpha * p)
                drawCircle(c.head.copy(alpha = c.alpha * p), ch / 2, Offset(x2 - ch / 2, y))
            }
        }
    }
}

/** 어두운 히어로 카드 면: 방사 그라데이션 + 큰 부드러운 그림자, 반경 22 */
@Composable
fun HeroSurface(modifier: Modifier = Modifier, radius: Dp = 22.dp, content: @Composable BoxScope.() -> Unit) {
    val shape = RoundedCornerShape(radius)
    Box(
        modifier
            .shadow(16.dp, shape, ambientColor = Color(0xFF1E190F).copy(alpha = 0.35f), spotColor = Color(0xFF1E190F).copy(alpha = 0.45f))
            .clip(shape)
            .drawBehind {
                drawRect(Palette.heroBrush(size.width, size.height))
                drawRoundRect(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.07f), (1.dp.toPx() / size.height) to Color.Transparent),
                    cornerRadius = CornerRadius(radius.toPx()))
            },
        content = content,
    )
}

// =====================================================================
// 굴러가는 숫자 (A4 기계식 숫자): 자릿수마다 세로로 굴러 올라간다
// =====================================================================

/**
 * [value]를 [decimals] 자리로 보여 준다. [from]이 있으면 처음에 거기서부터 굴러 온다.
 * 아랫자리가 9→0으로 넘어갈 때만 윗자리가 같이 굴러가는 계기판 방식.
 * 앞자리 0(굴러오는 중)은 흐리게. 읽기용 값은 contentDescription.
 */
@Composable
fun RollingNumber(
    value: Double, style: TextStyle, color: Color, modifier: Modifier = Modifier,
    decimals: Int = 1, from: Double? = null, durationMs: Int = 1300, delayMs: Int = 0, grouping: Boolean = true,
    animate: Boolean = !reduceMotion(), unit: String = "",
) {
    // 표시 자릿수 아래는 버린다(마지막 칸이 숫자 사이에 걸려 멈추지 않게)
    val value = floor(value.coerceAtLeast(0.0) * 10.0.pow(decimals) + 1e-6) / 10.0.pow(decimals)
    val shown = remember { mutableDoubleStateOf(if (animate && from != null) from else value) }
    LaunchedEffect(value, animate) {
        if (!animate) { shown.doubleValue = value; return@LaunchedEffect }
        val start = shown.doubleValue
        if (start == value) return@LaunchedEffect
        if (delayMs > 0 && from != null && start == from) {
            IntroGate.open.first { it }
            kotlinx.coroutines.delay(delayMs.toLong())
        }
        val a = Animatable(0f)
        a.animateTo(1f, tween(durationMs, easing = CubicBezierEasing(0.33f, 1f, 0.68f, 1f))) {
            shown.doubleValue = start + (value - start) * this.value
        }
        shown.doubleValue = value
    }
    // 자릿수 틀: 최종 값 기준
    val target = String.format(java.util.Locale.US, "%.${decimals}f", value.coerceAtLeast(0.0))
    val intLen = target.substringBefore('.').length
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val cell = remember(style, measurer) { measurer.measure("0", style) }
    // 자간(음수)까지 반영한 한 글자 진행 폭 = "00" 폭 - "0" 폭
    val advance = remember(style, measurer) { measurer.measure("00", style).size.width - cell.size.width }
    val cw = with(density) { advance.toDp() }
    val chPx = cell.size.height.toFloat()
    val ch = with(density) { cell.size.height.toDp() }
    val pow10 = 10.0.pow(decimals)
    val label = (if (grouping) java.text.DecimalFormat(if (decimals > 0) "#,##0." + "0".repeat(decimals) else "#,##0").format(value)
        else target) + if (unit.isNotEmpty()) " $unit" else ""
    Row(modifier.clearAndSetSemantics { contentDescription = label }, verticalAlignment = Alignment.CenterVertically) {
        val totalCells = intLen + decimals
        for (i in 0 until totalCells) {
            if (i == intLen && decimals > 0) Text(".", style = style, color = color)
            if (grouping && i < intLen && i > 0 && (intLen - i) % 3 == 0) Text(",", style = style, color = color)
            val pIndex = totalCells - 1 - i
            val isLast = i == totalCells - 1
            val leadable = i < intLen - 1
            Box(Modifier.size(cw, ch).clipToBounds(), contentAlignment = Alignment.TopCenter) {
                // 값 읽기는 레이아웃 단계에서만(offset 람다) → 숫자가 굴러도 다시 구성되지 않음
                val digitAt: () -> Pair<Int, Float> = { rollDigit(shown.doubleValue, pow10, pIndex, isLast) }
                val lead: () -> Boolean = { leadable && floor(shown.doubleValue.coerceAtLeast(0.0) * pow10 / 10.0.pow(pIndex)) == 0.0 }
                Box(Modifier.wrapContentWidth(unbounded = true).offset { IntOffset(0, (-digitAt().second * chPx).roundToInt()) }.graphicsLayer { alpha = if (lead()) 0.28f else 1f }) {
                    DigitText({ digitAt().first }, style, color)
                }
                Box(Modifier.wrapContentWidth(unbounded = true).offset { IntOffset(0, ((1f - digitAt().second) * chPx).roundToInt()) }.graphicsLayer { alpha = if (lead()) 0.28f else 1f }) {
                    DigitText({ (digitAt().first + 1) % 10 }, style, color)
                }
            }
        }
    }
}

/**
 * 계기판 한 칸의 (보이는 숫자, 다음 숫자로 넘어간 정도 0~1).
 * 윗자리는 아랫자리가 **전부 9**인 마지막 한 칸 구간에서만 굴러간다(실제 계기판 방식).
 * 예전 식은 아랫자리가 90%만 넘어도 굴러서 198,800 → 298,800 처럼 틀리게 보였다.
 */
internal fun rollDigit(shown: Double, pow10: Double, pIndex: Int, isLast: Boolean): Pair<Int, Float> {
    val base = shown.coerceAtLeast(0.0) * pow10 + 1e-6   // 부동소수 오차(1987999.9999…) 보정
    val p = 10.0.pow(pIndex)
    val q = base / p
    val d = (floor(q) % 10).toInt()
    val f = if (isLast) clamp01((q - floor(q)).toFloat())
        else clamp01(((base % p) - (p - 1.0)).toFloat())
    return d to (if (f < 1e-4f) 0f else f)
}

/** 숫자 한 글자. 글자 자체는 바뀌면 다시 그린다(10가지뿐) */
@Composable
private fun DigitText(d: () -> Int, style: TextStyle, color: Color) {
    Text(d().toString(), style = style, color = color, maxLines = 1, softWrap = false)
}
