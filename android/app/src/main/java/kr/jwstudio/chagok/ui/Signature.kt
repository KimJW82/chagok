package kr.jwstudio.chagok.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.floor
import kotlin.math.roundToInt

/** 짧은 촉각 피드백. 시스템 '터치 진동' 설정을 그대로 따른다(View 햅틱). */
@Composable
fun rememberHaptic(): (HapticFeedbackType) -> Unit {
    val h = LocalHapticFeedback.current
    return remember(h) { { t: HapticFeedbackType -> h.performHapticFeedback(t) } }
}

// =====================================================================
// 시그니처 1: 기계식 주행거리계 드럼
// =====================================================================

/**
 * 진짜 계기판처럼 자릿수마다 드럼이 돌아가는 주행거리계.
 * - 먹색 드럼 칸 + 흰 숫자, 마지막 소수 자리는 노랑 칸.
 * - 값이 오르면 칸이 위로 굴러 올라가고(스프링, damping 0.7), 내리면 아래로.
 * - 앞자리 0은 진짜 계기판처럼 보이되 흐리게.
 * - 숫자 크기는 칸에 묶여 있어 글꼴 크기 설정에 흔들리지 않는다(그림 취급). 읽기용 값은 contentDescription.
 *
 * @param value km
 * @param onWholeChange 정수(km) 자리가 넘어갈 때 한 번 (촉각 피드백용)
 */
@Composable
fun OdometerDrum(
    value: Double,
    modifier: Modifier = Modifier,
    intDigits: Int = 6,
    decimals: Int = 1,
    cellHeight: Dp = 56.dp,
    animate: Boolean = !reduceMotion(),
    dim: Boolean = false,
    onWholeChange: (() -> Unit)? = null,
) {
    val n = intDigits + decimals
    var pow = 1L; repeat(decimals) { pow *= 10 }
    var cap = 1L; repeat(n) { cap *= 10 }
    val scaled = (floor(value.coerceAtLeast(0.0) * pow + 1e-6)).toLong().coerceIn(0L, cap - 1)

    // 값이 오르는지 내리는지(드럼이 도는 방향)
    val prev = remember { mutableLongStateOf(scaled) }
    val direction = if (scaled >= prev.longValue) 1 else -1
    SideEffect { prev.longValue = scaled }

    val whole = scaled / pow
    val onWhole by rememberUpdatedState(onWholeChange)
    val firstWhole = remember { mutableLongStateOf(whole) }
    LaunchedEffect(whole) { if (whole != firstWhole.longValue) onWhole?.invoke() }

    val digits = IntArray(n).also { arr ->
        var x = scaled
        for (i in n - 1 downTo 0) { arr[i] = (x % 10).toInt(); x /= 10 }
    }
    // 앞자리 0 (정수부 마지막 칸 앞까지만)
    val firstSignificant = digits.indexOfFirst { it != 0 }.let { if (it == -1 || it > intDigits - 1) intDigits - 1 else it }

    val cellW = cellHeight * 0.68f
    val gap = (cellHeight.value / 22f).coerceIn(2f, 4f).dp
    val radius = (cellHeight.value / 9f).coerceIn(3f, 10f).dp
    val text = String.format(java.util.Locale.US, "%.${decimals}f", scaled.toDouble() / pow)
    val dimAlpha by animateFloatAsState(if (dim) 0.55f else 1f, if (animate) tween(220) else tween(0), label = "drumDim")

    Row(
        modifier
            .clearAndSetSemantics { contentDescription = "$text 킬로미터" }
            .graphicsLayer { alpha = dimAlpha }
            .clip(RoundedCornerShape(radius + gap))
            .background(Palette.DrumGap)
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(radius + gap))
            .padding(gap),
        horizontalArrangement = Arrangement.spacedBy(gap),
    ) {
        for (i in 0 until n) {
            if (i == intDigits && decimals > 0) {
                // 소수점: 정수 칸과 노랑 칸 사이 하우징 위의 작은 점
                Box(Modifier.size(width = cellHeight * 0.1f, height = cellHeight)) {
                    Box(Modifier.align(Alignment.BottomCenter).padding(bottom = cellHeight * 0.12f)
                        .size(cellHeight * 0.08f).clip(CircleShape).background(Color.White.copy(alpha = 0.85f)))
                }
            }
            val decimal = i >= intDigits
            DrumCell(
                digit = digits[i], direction = direction, animate = animate,
                width = cellW, height = cellHeight, radius = radius,
                face = if (decimal) Palette.Accent else Palette.Asphalt,
                ink = if (decimal) Palette.OnAccent else Color.White,
                faded = !decimal && i < firstSignificant,
            )
        }
    }
}

@Composable
private fun DrumCell(
    digit: Int, direction: Int, animate: Boolean,
    width: Dp, height: Dp, radius: Dp, face: Color, ink: Color, faded: Boolean,
) {
    val pos = remember { Animatable(digit.toFloat()) }
    LaunchedEffect(digit, animate) {
        if (!animate) { pos.snapTo(digit.toFloat()); return@LaunchedEffect }
        val inFlight = pos.value - pos.targetValue
        val cur = ((pos.targetValue % 10f) + 10f) % 10f
        var target = digit.toFloat()
        if (direction >= 0 && target < cur - 0.01f) target += 10f
        if (direction < 0 && target > cur + 0.01f) target -= 10f
        pos.snapTo(cur + inFlight)
        pos.animateTo(target, spring(dampingRatio = 0.7f, stiffness = 260f))
        pos.snapTo(digit.toFloat())
    }
    val density = LocalDensity.current
    val hPx = with(density) { height.toPx() }
    // 칸 크기에 묶인 글자 크기(글꼴 배율을 되돌려 고정)
    val fs = TextUnit(height.value * 0.62f / density.fontScale, TextUnitType.Sp)
    val style = TextStyle(
        fontFamily = Pretendard, fontWeight = FontWeight.ExtraBold, fontSize = fs, lineHeight = fs,
        fontFeatureSettings = "tnum", color = ink.copy(alpha = if (faded) 0.42f else 1f), textAlign = TextAlign.Center,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
    )
    Box(
        Modifier
            .size(width, height)
            .clip(RoundedCornerShape(radius))
            .background(face),
        contentAlignment = Alignment.Center,
    ) {
        // 숫자 두 장: 지금 숫자와 다음 숫자. 위치 소수부만큼 위로 밀어 올린다.
        Box(Modifier.offset { IntOffset(0, (-(pos.value - floor(pos.value)) * hPx).roundToInt()) }) {
            Text(((floor(pos.value).toInt() % 10 + 10) % 10).toString(), style = style, maxLines = 1, softWrap = false)
        }
        Box(Modifier.offset { IntOffset(0, ((1f - (pos.value - floor(pos.value))) * hPx).roundToInt()) }) {
            Text((((floor(pos.value).toInt() + 1) % 10 + 10) % 10).toString(), style = style, maxLines = 1, softWrap = false)
        }
        // 드럼 곡면: 위·아래로 갈수록 어둡게, 가운데 살짝 밝게 (안쪽 그림자)
        Canvas(Modifier.matchParentSize()) {
            drawRect(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.55f), 0.22f to Color.Black.copy(alpha = 0.08f),
                    0.5f to Color.White.copy(alpha = 0.06f), 0.78f to Color.Black.copy(alpha = 0.08f),
                    1f to Color.Black.copy(alpha = 0.55f),
                )
            )
        }
    }
}

// =====================================================================
// 한국 번호판
// =====================================================================

/** 실제 한국 번호판 모양: 흰 판(법인은 연두색 판), 검은 테두리, 굵은 글자, 양쪽 볼트 자리. */
@Composable
fun LicensePlate(
    plate: String, corporate: Boolean = false, modifier: Modifier = Modifier,
    large: Boolean = false, placeholder: String? = null,
) {
    val fill = if (corporate) Palette.PlateCorp else Color.White
    val shown = plate.ifBlank { placeholder ?: "" }
    val ink = Palette.Asphalt.copy(alpha = if (plate.isBlank()) 0.28f else 1f)
    val corner = if (large) 10.dp else 6.dp
    val bolt = if (large) 7.dp else 4.dp
    Box(
        modifier
            .clip(RoundedCornerShape(corner))
            .background(fill)
            .border(if (large) 3.dp else 1.5.dp, Palette.Asphalt, RoundedCornerShape(corner))
            .padding(horizontal = if (large) 30.dp else 14.dp, vertical = if (large) 14.dp else 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (large) {
            BasicText(
                shown, maxLines = 1,
                style = TextStyle(fontFamily = Pretendard, fontWeight = FontWeight.ExtraBold, fontFeatureSettings = "tnum",
                    color = ink, textAlign = TextAlign.Center, letterSpacing = 0.5.sp),
                autoSize = TextAutoSize.StepBased(minFontSize = 18.sp, maxFontSize = 44.sp),
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            Text(shown, style = MaterialTheme.typography.titleMedium.merge(Tnum).copy(fontWeight = FontWeight.ExtraBold, letterSpacing = 0.3.sp),
                color = ink, maxLines = 1)
        }
        // 볼트 자리
        Box(Modifier.align(Alignment.CenterStart).offset(x = -(if (large) 20.dp else 9.dp)).size(bolt).clip(CircleShape)
            .background(Palette.Asphalt.copy(alpha = 0.22f)))
        Box(Modifier.align(Alignment.CenterEnd).offset(x = if (large) 20.dp else 9.dp).size(bolt).clip(CircleShape)
            .background(Palette.Asphalt.copy(alpha = 0.22f)))
    }
}

// =====================================================================
// 고속도로 방향표지 패널
// =====================================================================

/**
 * 한국 고속도로 방향표지: 초록 바탕 + 안쪽 얇은 흰 테두리 + 흰 글자.
 * filled=false 는 같은 모양의 '옅은' 표지(보조 선택지)용: 옅은 초록 바탕 + 초록 테두리·글자.
 */
@Composable
fun SignPanel(
    modifier: Modifier = Modifier, filled: Boolean = true, onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val outer = RoundedCornerShape(24.dp)
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val still = reduceMotion()
    val scale by animateFloatAsState(if (pressed && !still) 0.97f else 1f, spring(dampingRatio = 0.7f, stiffness = 600f), label = "signPress")
    Box(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(outer)
            .then(if (filled) Modifier.background(Palette.BrandBrush) else Modifier.background(MaterialTheme.colorScheme.primaryContainer))
            .then(if (filled) Modifier.border(BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)), outer) else Modifier)
            .then(if (onClick != null) Modifier.clickable(interactionSource = src, indication = androidx.compose.material3.ripple(), role = Role.Button, onClick = onClick) else Modifier)
            .padding(contentPadding),
    ) {
        Column(content = content)
    }
}

/** 표지판 한 줄: 왼쪽 이름, 오른쪽 거리(이정표처럼) */
@Composable
fun SignLine(name: String, value: String, unit: String, color: Color = Color.White) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.Bottom) {
        Text(name, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold), color = color,
            modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, style = MaterialTheme.typography.headlineMedium.merge(Tnum), color = color, maxLines = 1)
        Spacer(Modifier.width(4.dp))
        Text(unit, style = MaterialTheme.typography.titleMedium, color = color, maxLines = 1, modifier = Modifier.padding(bottom = 3.dp))
    }
}

// =====================================================================
// 주행 모드의 차선
// =====================================================================

/** 화면 양쪽 가장자리의 노랑 차선 점선. moving=false(일시정지·모션 제거)면 멈춘다. */
@Composable
fun LaneMarkings(moving: Boolean, modifier: Modifier = Modifier) {
    val phase = if (moving) {
        val t = rememberInfiniteTransition(label = "lane")
        t.animateFloat(0f, 1f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart), label = "lanePhase").value
    } else 0.35f
    Canvas(modifier) {
        val dash = 34.dp.toPx(); val space = 26.dp.toPx(); val period = dash + space
        val w = 4.dp.toPx(); val inset = 10.dp.toPx()
        val c = Palette.Accent.copy(alpha = 0.85f)
        var y = -period + phase * period
        while (y < size.height) {
            for (x in floatArrayOf(inset, size.width - inset)) {
                drawLine(c, Offset(x, y), Offset(x, y + dash), strokeWidth = w, cap = StrokeCap.Round)
            }
            y += period
        }
    }
}

// =====================================================================
// 모양이 바뀌는 큰 버튼 (Material 3 Expressive 감성)
// =====================================================================

/**
 * 전폭 64dp 큰 버튼. 쉴 때는 알약 모양, 누르면 모서리가 각지며 살짝 들어갔다가 스프링으로 돌아온다.
 * [rest] 쉬는 모서리 반경, 누를 때는 그 절반 이하로.
 */
@Composable
fun MorphButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    container: Color = MaterialTheme.colorScheme.primary, content: Color = MaterialTheme.colorScheme.onPrimary,
    enabled: Boolean = true, icon: ImageVector? = null, rest: Dp = 32.dp, outlined: Boolean = false,
    height: Dp = 64.dp, haptic: HapticFeedbackType? = null,
    gradient: Boolean = container == MaterialTheme.colorScheme.primary && !LocalChagok.current.dark,
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val still = reduceMotion()
    val buzz = rememberHaptic()
    val corner by animateDpAsState(if (pressed && !still) 14.dp else rest, spring(dampingRatio = 0.7f, stiffness = 500f), label = "corner")
    val scale by animateFloatAsState(if (pressed && !still) 0.97f else 1f, spring(dampingRatio = 0.7f, stiffness = 600f), label = "press")
    val shape = RoundedCornerShape(corner)
    val click = { if (haptic != null) buzz(haptic); onClick() }
    val mod = modifier.fillMaxWidth().heightIn(min = height).graphicsLayer { scaleX = scale; scaleY = scale }
    val inner: @Composable RowScope.() -> Unit = {
        if (icon != null) { Icon(icon, null, Modifier.size(24.dp)); Spacer(Modifier.width(10.dp)) }
        Text(text, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold), textAlign = TextAlign.Center,
            maxLines = 2)
    }
    if (outlined) {
        androidx.compose.material3.OutlinedButton(
            onClick = click, enabled = enabled, interactionSource = src, modifier = mod, shape = shape,
            border = BorderStroke(2.dp, content.copy(alpha = if (enabled) 0.7f else 0.3f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = content),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp), content = inner,
        )
    } else {
        androidx.compose.material3.Button(
            onClick = click, enabled = enabled, interactionSource = src,
            modifier = if (gradient && enabled) mod.clip(shape).background(Palette.BrandBrush) else mod, shape = shape,
            colors = if (gradient && enabled) ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = content)
                     else ButtonDefaults.buttonColors(containerColor = container, contentColor = content),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp), content = inner,
        )
    }
}

// =====================================================================
// 로고타입
// =====================================================================

/** 차곡 로고타입: 쌓인 기록 세 줄(초록·초록·노랑) + 굵은 '차곡' */
@Composable
fun Wordmark(modifier: Modifier = Modifier, large: Boolean = false) {
    val c = LocalChagok.current
    val bar = if (large) 12.dp else 6.dp
    val gap = if (large) 6.dp else 3.dp
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            Box(Modifier.width(if (large) 44.dp else 22.dp).size(height = bar, width = if (large) 44.dp else 22.dp).clip(RoundedCornerShape(bar / 3)).background(Palette.BrandBrush))
            Box(Modifier.size(height = bar, width = if (large) 33.dp else 17.dp).clip(RoundedCornerShape(bar / 3)).background(Palette.BrandBrush))
            Box(Modifier.size(height = bar, width = if (large) 20.dp else 10.dp).clip(RoundedCornerShape(bar / 3)).background(c.yellow))
        }
        Spacer(Modifier.width(if (large) 16.dp else 10.dp))
        Text(
            androidx.compose.ui.res.stringResource(kr.jwstudio.chagok.R.string.app_name),
            style = (if (large) MaterialTheme.typography.displayLarge else MaterialTheme.typography.headlineMedium)
                .copy(fontWeight = FontWeight.ExtraBold, letterSpacing = if (large) (-1.5).sp else (-0.5).sp),
            color = MaterialTheme.colorScheme.primary,
        )
    }
}
