package kr.jwstudio.chagok.ui

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin

/**
 * 시스템 스플래시(Theme.Chagok.Starting의 AVD)와 Compose 인트로를 한 시간축으로 잇는다.
 * MainActivity의 exit 리스너가 아이콘 위치와 애니메이션 시작 시각을 여기에 넣는다.
 */
object SplashSync {
    /** AVD가 시작된 SystemClock.uptimeMillis. -1이면 모름 → 인트로가 0부터 직접 그린다 */
    var startUptime: Long = -1L
    /** 아이콘(108 단위 뷰포트가 그려지는 칸)의 창 좌표(px) */
    var iconRect: Rect? = null
    val ready = MutableStateFlow(false)
}

// ---------------------------------------------------------------------
// 마크 기하(108 단위). res/drawable/splash_mark.xml · ic_launcher_foreground.xml 과 같은 값.
// 아래(흰, 44) → 가운데(흰, 34) → 위(주황, 22). 왼쪽 x=31 정렬, 높이 9, 간격 5.
// ---------------------------------------------------------------------
private const val BAR_X = 31f
private const val BAR_H = 9f
private val BAR_Y = floatArrayOf(63f, 49f, 35f)   // 위 가장자리: 아래, 가운데, 위
private val BAR_W = floatArrayOf(44f, 34f, 22f)
/** 줄마다 떨어지기 시작하는 시각(ms) — AVD의 startOffset과 같다 */
val DROP_START = floatArrayOf(0f, 120f, 240f)
const val DROP_DUR = 420f
private const val DROP_FROM = -46f

/**
 * 떨어지는 줄의 세로 위치(단위, 0=제자리). AVD 키프레임은 이 함수에서 뽑았다(scripts/gen_splash.py).
 * 앞 절반은 가속 낙하, 뒤 절반은 두 번 줄어드는 튕김.
 */
fun dropY(x: Float): Float {
    val c = clamp01(x)
    return if (c < 0.5f) DROP_FROM * (1f - (c / 0.5f) * (c / 0.5f))
    else { val u = (c - 0.5f) / 0.5f; -14f * exp(-3.5f * u) * abs(sin(2f * PI.toFloat() * u)) }
}
fun dropAlpha(x: Float) = clamp01(x / 0.25f)
/** 착지 순간(ms) */
fun landAt(i: Int) = DROP_START[i] + DROP_DUR * 0.5f

// 인트로 시간표(ms, 스플래시 시작 기준)
private const val T_WORD = 640f       // 워드마크 짧게
private const val T_PATH = 820f       // 주황 줄이 늘어나 경로선이 됨
private const val T_PATH_DUR = 900f
private const val T_ZOOM = 1100f      // 카메라가 달리는 머리를 따라 확대
private const val T_ZOOM_DUR = 620f
private const val T_DARK = 1560f      // 어둠 속으로
private const val T_SHRINK = 1720f    // 어둠이 히어로 카드 자리로 줄어듦
private const val T_SHRINK_DUR = 420f
const val INTRO_TOTAL = 2160f

/**
 * 콜드 스타트 인트로. 화면 전체를 덮고 있다가 끝나면 [onDone].
 * '기록 3줄이 쌓이고 → 맨 위 주황 줄이 늘어나 빛나는 경로선이 되어 화면을 가로지르고 →
 *  카메라가 달리는 머리를 따라 확대하다 어둠으로 → 어둠이 히어로 카드 자리로 줄어들어 메인 화면'.
 * 탭하면 바로 마지막(줄어드는) 단계로.
 */
@Composable
fun SplashIntro(onDone: () -> Unit) {
    val density = LocalDensity.current
    val buzz = rememberHaptic()
    // 시스템 스플래시가 걷히는 순간 같은 장면(쌓인 3줄)이 이미 그려져 있도록 700에서 시작
    var t by remember { mutableFloatStateOf(700f) }
    var skipTo by remember { mutableStateOf<Float?>(null) }
    val measurer = rememberTextMeasurer()
    val heroRect by IntroGate.heroRect.collectAsStateCompat()

    LaunchedEffect(Unit) {
        // 시스템 스플래시가 넘겨줄 때까지(최대 0.6초) 기다린다
        withTimeoutOrNull(600) { SplashSync.ready.first { it } }
        // AVD가 어디까지 진행됐는지(시간 기준이 기기마다 달라 둘 다 시험). 낙하 구간(0~700ms)만 이어받고,
        // 스플래시가 오래 떠 있었으면(느린 기기) 쌓임이 끝난 장면에서부터 인트로를 재생한다.
        val s0 = SplashSync.startUptime
        val up = SystemClock.uptimeMillis()
        val elapsed = when {
            s0 <= 0L -> if (SplashSync.ready.value) 700L else 0L
            up - s0 in 0L..60_000L -> up - s0
            System.currentTimeMillis() - s0 in 0L..60_000L -> System.currentTimeMillis() - s0
            else -> 700L
        }.coerceAtMost(700L)
        val origin = up - elapsed
        var tt = elapsed.toFloat()
        t = tt
        val landed = BooleanArray(3)
        var lastReal = (SystemClock.uptimeMillis() - origin).toFloat()
        // 이미 지난 착지는 촉각 없이 넘긴다
        for (i in 0..2) if (tt >= landAt(i)) landed[i] = true
        while (true) {
            withFrameMillis { }
            val real = (SystemClock.uptimeMillis() - origin).toFloat()
            // 프레임이 밀려도(첫 화면 그리기 등) 장면을 건너뛰지 않게 한 프레임에 최대 34ms만 진행
            tt += (real - lastReal).coerceIn(0f, 34f)
            skipTo?.let { s -> if (tt < s) tt = s; skipTo = null }
            t = tt
            for (i in 0..2) if (!landed[i] && t >= landAt(i)) { landed[i] = true; buzz(HapticFeedbackType.SegmentFrequentTick) }
            if (t >= T_SHRINK - 1f) IntroGate.open.value = true
            if (t >= INTRO_TOTAL) break
            lastReal = real
        }
        IntroGate.open.value = true
        onDone()
    }

    Box(
        Modifier.fillMaxSize().pointerInput(Unit) {
            detectTapGestures { if (t < T_SHRINK) skipTo = T_SHRINK }
        },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height
            // 시스템은 아이콘 뷰(192dp) 가운데에 108단위 그림을 288dp로 그린다(바탕 없는 아이콘). 실측: 1.5배
            val rect = SplashSync.iconRect?.let { r -> val s = r.width * 1.5f; Rect(Offset(r.center.x - s / 2, r.center.y - s / 2), Size(s, s)) }
                ?: run { val s = 288.dp.toPx(); Rect(Offset((w - s) / 2, (h - s) / 2), Size(s, s)) }
            val u = rect.width / 108f
            fun px(x: Float) = rect.left + x * u
            fun py(y: Float) = rect.top + y * u

            // ---- 바탕(어둠). 마지막엔 히어로 카드 자리로 줄어든다 ----
            val sh = BrandEase.transform(seg(t, T_SHRINK, T_SHRINK_DUR))
            val target = heroRect
            if (sh <= 0f) {
                drawRect(Palette.Night)
            } else if (target != null) {
                val l = target.left * sh; val tp = target.top * sh
                val r = w + (target.right - w) * sh; val b = h + (target.bottom - h) * sh
                val fade = 1f - seg(t, T_SHRINK + T_SHRINK_DUR - 140f, 140f)
                drawRoundRect(Palette.Night, Offset(l, tp), Size(r - l, b - tp), CornerRadius(22.dp.toPx() * sh), alpha = fade)
                return@Canvas
            } else {
                drawRect(Palette.Night, alpha = 1f - sh)
                return@Canvas
            }

            // ---- 경로선(맨 위 주황 줄이 늘어난 것) ----
            val barCy = py(BAR_Y[2] + BAR_H / 2)
            val path = Path().apply {
                moveTo(px(BAR_X + BAR_H / 2), barCy)
                lineTo(w * 0.80f, barCy)
                cubicTo(w * 1.02f, barCy + h * 0.02f, w * 0.98f, h * 0.60f, w * 0.72f, h * 0.68f)
                cubicTo(w * 0.50f, h * 0.76f, w * 0.26f, h * 0.80f, w * 0.20f, h * 0.62f)
                cubicTo(w * 0.12f, h * 0.40f, w * 0.40f, h * 0.22f, w * 0.62f, -h * 0.12f)
            }
            val pm = PathMeasure().apply { setPath(path, false) }
            val len = pm.length
            val barLen = (BAR_W[2] - BAR_H) * u
            val d = easeInOutCubic(seg(t, T_PATH, T_PATH_DUR))
            val headDist = barLen + (len - barLen) * d
            val head = pm.getPosition(headDist.coerceAtMost(len - 0.5f))

            // ---- 카메라: 머리를 따라 확대 ----
            val z = easeInCubic(seg(t, T_ZOOM, T_ZOOM_DUR))
            val scale = 1f + 6f * z
            val follow = easeOut3(seg(t, T_ZOOM - 120f, 420f))
            val cx = w / 2; val cy = h * 0.46f
            val anchorX = head.x + (cx - head.x) * follow
            val anchorY = head.y + (cy - head.y) * follow
            val dark = 1f - seg(t, T_DARK, T_SHRINK - T_DARK)

            withTransform({
                translate(anchorX - head.x * scale, anchorY - head.y * scale)
                scale(scale, scale, Offset.Zero)
            }) {
                // 흰 두 줄: 경로가 출발하면 아래로 가라앉으며 흐려짐
                val sink = easeOut3(seg(t, T_PATH + 60f, 300f))
                for (i in 0..1) drawBar(i, t, u, ::px, ::py, alpha = 1f - sink, extraY = sink * 6f, clip = rect)
                // 주황 줄 → 경로선
                if (t < T_PATH) {
                    drawBar(2, t, u, ::px, ::py, alpha = 1f, extraY = 0f, clip = rect,
                        glow = 1f - seg(t, landAt(2), 420f))
                } else {
                    val wStroke = (BAR_H * u) + (5.dp.toPx() - BAR_H * u) * easeOut3(seg(t, T_PATH, 260f))
                    val tailFrom = (headDist - len * 0.55f).coerceAtLeast(0f)
                    val seg1 = Path(); pm.getSegment(tailFrom, headDist, seg1, true)
                    val col = Palette.OrangeBright.copy(alpha = dark)
                    // 빛나는 경로(그래프 표식이므로 빛 허용)
                    glowPath(seg1, col, wStroke, glow = 7.dp.toPx(), strength = dark)
                    // 꼬리 쪽은 크림색으로 옅어짐
                    val tailCut = Path(); pm.getSegment(tailFrom, (tailFrom + (headDist - tailFrom) * 0.35f), tailCut, true)
                    drawPath(tailCut, Palette.Night.copy(alpha = 0.55f * dark), style = Stroke(wStroke + 1f, cap = StrokeCap.Round))
                    // 달리는 머리(흰 점)
                    // 머리는 경로가 출발할 때 작게 생겨나 커진다(주황 줄 끝에 흰 덩어리가 생기지 않게)
                    val hr = 5.dp.toPx() * easeOut3(seg(t, T_PATH + 60f, 240f))
                    if (hr > 0.5f) glowDot(head, hr, Color.White.copy(alpha = dark), glow = 6.dp.toPx(), strength = dark)
                }
            }

            // ---- 워드마크 '차곡': 쌓임 직후 짧게, 마크 아래에서 글줄 마스크로 올라옴 ----
            val wIn = easeOutExpo(seg(t, T_WORD, 380f))
            val wOut = 1f - seg(t, T_PATH + 120f, 220f)
            if (wIn > 0f && wOut > 0f) drawWordmark(measurer, rect, u, wIn, wOut, density.fontScale)
        }
    }
}

private fun easeInOutCubic(x: Float): Float { val c = clamp01(x); return if (c < 0.5f) 4f * c * c * c else 1f - (-2f * c + 2f).let { it * it * it } / 2f }

private fun DrawScope.drawBar(
    i: Int, t: Float, u: Float, px: (Float) -> Float, py: (Float) -> Float, alpha: Float, extraY: Float, clip: Rect, glow: Float = 0f,
) {
    val x = seg(t, DROP_START[i], DROP_DUR)
    val y = dropY(x) + extraY
    val a = dropAlpha(x) * alpha
    if (a <= 0f) return
    val color = if (i == 2) Palette.OrangeBright else Color.White
    val tl = Offset(px(BAR_X), py(BAR_Y[i] + y)); val sz = Size(BAR_W[i] * u, BAR_H * u)
    val inDrop = t < DROP_START[2] + DROP_DUR
    val draw: DrawScope.() -> Unit = {
        if (glow > 0f) glowRoundRect(tl, sz, sz.height / 2, color.copy(alpha = a), glow = 8.dp.toPx(), strength = glow)
        else drawRoundRect(color, tl, sz, CornerRadius(sz.height / 2), alpha = a)
    }
    // 시스템 스플래시처럼 지름 72단위 원 안에서만 보인다(떨어지는 동안)
    if (inDrop) {
        val circle = Path().apply { addOval(Rect(Offset(clip.left + 18f * u, clip.top + 18f * u), Size(72f * u, 72f * u))) }
        clipPath(circle) { draw() }
    } else draw()
}

private fun DrawScope.drawWordmark(measurer: TextMeasurer, rect: Rect, u: Float, p: Float, out: Float, fontScale: Float) {
    val style = TextStyle(fontFamily = Pretendard, fontWeight = FontWeight.ExtraBold, fontSize = (30f / fontScale).sp,
        letterSpacing = (-1).sp, color = Color.White)
    val layout = measurer.measure("차곡", style)
    val x = rect.center.x - layout.size.width / 2f
    val top = rect.top + 80f * u
    val hgt = layout.size.height.toFloat()
    clipRectCompat(x - 4f, top, x + layout.size.width + 4f, top + hgt) {
        drawText(layout, topLeft = Offset(x, top + (1f - p) * hgt * 1.05f), alpha = out)
    }
}

private fun DrawScope.clipRectCompat(l: Float, t: Float, r: Float, b: Float, block: DrawScope.() -> Unit) {
    clipRect(l, t, r, b) { block() }
}

@Composable
private fun <T> MutableStateFlow<T>.collectAsStateCompat() = this.collectAsState()

// =====================================================================
// '준비됐어요' — 혼자 쓰기 설정을 막 끝내고 운행 탭에 처음 들어올 때 1회 (runmo-loader 방식)
// 어둠 위에 한 줄 → 어둠이 히어로 카드 자리로 줄어들고, 히어로 숫자·원호가 0에서 차오른다.
// =====================================================================

@Composable
fun ReadyCurtain(line: String, onDone: () -> Unit) {
    var t by remember { mutableFloatStateOf(0f) }
    val heroRect by IntroGate.heroRect.collectAsStateCompat()
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    LaunchedEffect(Unit) {
        val start = withFrameMillis { it }
        while (true) {
            val now = withFrameMillis { it }
            t = (now - start).toFloat()
            if (t >= 1150f) IntroGate.open.value = true
            if (t >= 1600f) break
        }
        IntroGate.open.value = true
        onDone()
    }
    Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height
            val sh = BrandEase.transform(seg(t, 1150f, 420f))
            val target = heroRect
            if (target != null && sh > 0f) {
                val l = target.left * sh; val tp = target.top * sh
                val r = w + (target.right - w) * sh; val b = h + (target.bottom - h) * sh
                drawRoundRect(Palette.Night, Offset(l, tp), Size(r - l, b - tp), CornerRadius(22.dp.toPx() * sh),
                    alpha = 1f - seg(t, 1430f, 140f))
            } else drawRect(Palette.Night, alpha = 1f - sh)
            // 한 줄: 글줄 마스크로 올라왔다가 줄어들기 전에 위로 빠짐
            val pin = easeOutExpo(seg(t, 80f, 500f)); val pout = easeInCubic(seg(t, 900f, 260f))
            if (pout < 1f) {
                val style = TextStyle(fontFamily = Pretendard, fontWeight = FontWeight.Bold, fontSize = (24f / density.fontScale).sp,
                    letterSpacing = (-0.7).sp, color = Color.White)
                val layout = measurer.measure(line, style, constraints = androidx.compose.ui.unit.Constraints(maxWidth = (w * 0.86f).toInt()))
                val x = (w - layout.size.width) / 2f; val y = h * 0.44f; val lh = layout.size.height.toFloat()
                clipRectCompat(0f, y, w, y + lh) {
                    drawText(layout, topLeft = Offset(x, y + (1f - pin) * lh - pout * lh))
                }
                // 주황 점 하나(빛)
                glowDot(Offset(w / 2, y + lh + 22.dp.toPx()), 4.dp.toPx(), Palette.OrangeBright.copy(alpha = pin * (1f - pout)))
            }
        }
    }
}
