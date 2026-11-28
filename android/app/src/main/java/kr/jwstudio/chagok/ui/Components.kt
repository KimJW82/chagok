package kr.jwstudio.chagok.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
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
import kr.jwstudio.chagok.data.Purpose
import kotlin.math.floor
import kotlin.math.roundToInt

// =====================================================================
// 알약 버튼 (주 버튼: 차콜 / 보조: 외곽선) — 반경 30, 높이 60
// =====================================================================

/**
 * [dot] 글자 앞 주황 점(빛남). [gloss] 등장 시간축과 시작 시각을 주면 한 번 훑는 빛.
 * 누르면 0.97로 들어갔다 스프링으로 돌아온다.
 */
@Composable
fun MorphButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    container: Color = LocalChagok.current.pill, content: Color = LocalChagok.current.onPill,
    enabled: Boolean = true, icon: ImageVector? = null, rest: Dp = 30.dp, outlined: Boolean = false,
    height: Dp = 60.dp, haptic: HapticFeedbackType? = null, dot: Boolean = false, dotColor: Color = LocalChagok.current.accent,
    gloss: Pair<State<Float>, Float>? = null, glow: Color? = null,
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val still = reduceMotion()
    val buzz = rememberHaptic()
    val scale by animateFloatAsState(if (pressed && !still) 0.97f else 1f, spring(dampingRatio = 0.7f, stiffness = 600f), label = "press")
    val shape = RoundedCornerShape(rest)
    val ink = when {
        outlined -> MaterialTheme.colorScheme.onSurface
        else -> content
    }.let { if (enabled) it else it.copy(alpha = 0.45f) }
    val fill = if (outlined) Color.Transparent else if (enabled) container else container.copy(alpha = 0.35f)
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = height)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .then(
                if (!outlined && enabled) Modifier.shadow(
                    if (glow != null) 14.dp else 12.dp, shape,
                    ambientColor = (glow ?: Color.Black).copy(alpha = if (glow != null) 0.45f else 0.22f),
                    spotColor = (glow ?: Color.Black).copy(alpha = if (glow != null) 0.55f else 0.3f),
                ) else Modifier
            )
            .clip(shape)
            .background(fill)
            .then(if (outlined) Modifier.border(BorderStroke(1.5.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 0.22f else 0.1f)), shape) else Modifier)
            .then(if (!outlined) Modifier.drawBehind {
                // inset 0 1px 0 rgba(255,255,255,.18)
                drawRect(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.18f), (1.dp.toPx() / size.height) to Color.Transparent))
            } else Modifier)
            .then(if (gloss != null) Modifier.glossOnce(gloss.first, gloss.second) else Modifier)
            .clickable(interactionSource = src, indication = ripple(color = ink), enabled = enabled, role = Role.Button) {
                if (haptic != null) buzz(haptic); onClick()
            }
            .padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dot) {
            Canvas(Modifier.size(10.dp)) { glowDot(center, size.minDimension / 2, dotColor) }
            Spacer(Modifier.width(10.dp))
        }
        if (icon != null) { Icon(icon, null, Modifier.size(22.dp), tint = ink); Spacer(Modifier.width(8.dp)) }
        Text(text, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = ink,
            textAlign = TextAlign.Center, maxLines = 2)
    }
}

/** 큰 주 버튼 */
@Composable
fun BigButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    container: Color = LocalChagok.current.pill, content: Color = LocalChagok.current.onPill,
    enabled: Boolean = true, icon: ImageVector? = null,
) = MorphButton(text, onClick, modifier, container, content, enabled, icon)

// =====================================================================
// 목적 색·표시
// =====================================================================

/** 목적 색: 점·막대용 */
@Composable
fun purposeDot(p: Purpose): Color {
    val c = LocalChagok.current
    return when (p) {
        Purpose.BUSINESS -> c.business
        Purpose.COMMUTE -> c.commute
        Purpose.PERSONAL -> c.personal
        Purpose.UNSET -> c.tagInk
    }
}

/** 받침 따라 '로/으로' (ㄹ 받침은 '로') */
fun withRo(word: String): String {
    val c = word.lastOrNull() ?: return word
    if (c !in '가'..'힣') return "${word}로"
    val jong = (c - '가') % 28
    return if (jong == 0 || jong == 8) "${word}로" else "${word}으로"
}

/** 짧은 목적 이름(태그·버튼) */
fun Purpose.short(): String = when (this) {
    Purpose.BUSINESS -> "업무"
    Purpose.COMMUTE -> "출퇴근"
    Purpose.PERSONAL -> "비업무"
    Purpose.UNSET -> "미선택"
}

/** 작은 알약 태그: 미선택은 주황 옅은 면, 나머지는 트랙 면 */
@Composable
fun PurposeTag(p: Purpose, modifier: Modifier = Modifier) {
    val c = LocalChagok.current
    val unset = p == Purpose.UNSET
    Box(
        modifier.clip(CircleShape).background(if (unset) c.tagBg else c.track).padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(p.short(), style = MaterialTheme.typography.labelSmall, color = if (unset) c.tagInk else c.sub, maxLines = 1)
    }
}

// =====================================================================
// 공용 틀
// =====================================================================

@Composable
fun SubTopBar(title: String, onBack: () -> Unit, onTitleLongPress: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 4.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "뒤로") }
        Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).semantics { heading() }.then(
                if (onTitleLongPress != null) Modifier.pointerLongPress(onTitleLongPress) else Modifier))
        actions()
    }
}

/** 길게 누르기만 받는다(개발용 숨은 설정 열기) */
fun Modifier.pointerLongPress(onLong: () -> Unit): Modifier =
    this.then(Modifier.pointerInput(Unit) {
        detectTapGestures(onLongPress = { onLong() })
    })

/** 큰 화면 제목(음수 자간) */
@Composable
fun ScreenTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.headlineMedium, modifier = modifier.semantics { heading() })
}

/** 설정 목록 한 줄 */
@Composable
fun NavRow(icon: ImageVector, title: String, sub: String? = null, badge: String? = null, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(LocalChagok.current.track), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (sub != null) Text(sub, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (badge != null) {
            Spacer(Modifier.width(8.dp))
            Box(Modifier.clip(CircleShape).background(LocalChagok.current.tagBg).padding(horizontal = 8.dp, vertical = 2.dp)) {
                Text(badge, style = MaterialTheme.typography.labelSmall.merge(Tnum), color = LocalChagok.current.tagInk)
            }
        }
        Spacer(Modifier.width(6.dp))
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(start = 22.dp, end = 20.dp, top = 24.dp, bottom = 8.dp),
    )
}

/** 카드 면 묶음(테두리 없이 겹친 그림자) */
@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp).softCard(18.dp, elevation = 6.dp)) { content() }
}

@Composable
fun PanelDivider() = HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(start = 18.dp))

/** 라벨 – 값 한 줄 */
@Composable
fun InfoRow(label: String, value: String, valueColor: Color = Color.Unspecified, numeric: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.Top) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(96.dp))
        Spacer(Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.bodyLarge.let { if (numeric) it.merge(Tnum) else it },
            color = valueColor, modifier = Modifier.weight(1f))
    }
}

/** 상태 점(정상=차콜, 확인 필요=주황, 문제=빨강) */
@Composable
fun StatusDot(state: Int, size: Dp = 10.dp) {
    val c = when (state) {
        0 -> MaterialTheme.colorScheme.onSurface
        1 -> LocalChagok.current.accent
        else -> MaterialTheme.colorScheme.error
    }
    Box(Modifier.size(size).clip(CircleShape).background(c))
}

/** 확인 필요 안내 상자: 주황 옅은 면, 테두리 없음 */
@Composable
fun AttentionBox(title: String, body: String?, actionLabel: String? = null, modifier: Modifier = Modifier, onAction: (() -> Unit)? = null) {
    val c = LocalChagok.current
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.tagBg)
            .then(if (onAction != null) Modifier.clickable(role = Role.Button, onClick = onAction) else Modifier)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(c.accent))
            Spacer(Modifier.width(8.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
            if (actionLabel != null && onAction != null) {
                Text(actionLabel, style = MaterialTheme.typography.labelMedium, color = c.tagInk)
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = c.tagInk, modifier = Modifier.size(18.dp))
            }
        }
        if (body != null) Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp))
    }
}

// =====================================================================
// 번호판
// =====================================================================

/** 작은 번호판 칩(A4): 흰 판 + 얇은 윤곽, 굵은 tabular 글자 */
@Composable
fun PlateChip(plate: String, modifier: Modifier = Modifier, onDark: Boolean = false) {
    Box(
        modifier.clip(RoundedCornerShape(6.dp))
            .background(if (onDark) Color.White.copy(alpha = 0.1f) else Color.White)
            .border(1.dp, if (onDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f), RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 2.dp),
    ) {
        Text(plate, style = MaterialTheme.typography.labelMedium.merge(Tnum).copy(fontWeight = FontWeight.Bold),
            color = if (onDark) Color.White else Palette.Ink, maxLines = 1)
    }
}

/** 실제 한국 번호판 모양(설정 마법사 미리보기): 흰 판(법인은 연두색 판), 검은 테두리 */
@Composable
fun LicensePlate(plate: String, corporate: Boolean = false, modifier: Modifier = Modifier, large: Boolean = false, placeholder: String? = null) {
    val fill = if (corporate) Palette.PlateCorp else Color.White
    val shown = plate.ifBlank { placeholder ?: "" }
    val ink = Palette.Ink.copy(alpha = if (plate.isBlank()) 0.28f else 1f)
    val corner = if (large) 12.dp else 6.dp
    val bolt = if (large) 7.dp else 4.dp
    Box(
        modifier
            .shadow(if (large) 8.dp else 0.dp, RoundedCornerShape(corner), ambientColor = Color(0x22281F14), spotColor = Color(0x33281F14))
            .clip(RoundedCornerShape(corner))
            .background(fill)
            .border(if (large) 3.dp else 1.5.dp, Palette.Ink, RoundedCornerShape(corner))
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
            Text(shown, style = MaterialTheme.typography.titleMedium.merge(Tnum).copy(fontWeight = FontWeight.ExtraBold),
                color = ink, maxLines = 1)
        }
        Box(Modifier.align(Alignment.CenterStart).offset(x = -(if (large) 20.dp else 9.dp)).size(bolt).clip(CircleShape)
            .background(Palette.Ink.copy(alpha = 0.22f)))
        Box(Modifier.align(Alignment.CenterEnd).offset(x = if (large) 20.dp else 9.dp).size(bolt).clip(CircleShape)
            .background(Palette.Ink.copy(alpha = 0.22f)))
    }
}

// =====================================================================
// 기계식 주행거리계 드럼(계기판 입력·확인용): 차콜 칸 + 흰 숫자, 마지막 소수 칸은 주황
// =====================================================================

@Composable
fun OdometerDrum(
    value: Double, modifier: Modifier = Modifier, intDigits: Int = 6, decimals: Int = 1, cellHeight: Dp = 56.dp,
    animate: Boolean = !reduceMotion(), dim: Boolean = false, onWholeChange: (() -> Unit)? = null,
) {
    val n = intDigits + decimals
    var pow = 1L; repeat(decimals) { pow *= 10 }
    var cap = 1L; repeat(n) { cap *= 10 }
    val scaled = (floor(value.coerceAtLeast(0.0) * pow + 1e-6)).toLong().coerceIn(0L, cap - 1)
    val prev = remember { mutableLongStateOf(scaled) }
    val direction = if (scaled >= prev.longValue) 1 else -1
    SideEffect { prev.longValue = scaled }
    val whole = scaled / pow
    val onWhole by rememberUpdatedState(onWholeChange)
    val firstWhole = remember { mutableLongStateOf(whole) }
    LaunchedEffect(whole) { if (whole != firstWhole.longValue) onWhole?.invoke() }
    val digits = IntArray(n).also { arr -> var x = scaled; for (i in n - 1 downTo 0) { arr[i] = (x % 10).toInt(); x /= 10 } }
    val firstSignificant = digits.indexOfFirst { it != 0 }.let { if (it == -1 || it > intDigits - 1) intDigits - 1 else it }
    val cellW = cellHeight * 0.66f
    val gap = (cellHeight.value / 22f).coerceIn(2f, 4f).dp
    val radius = (cellHeight.value / 8f).coerceIn(4f, 10f).dp
    val text = String.format(java.util.Locale.US, "%.${decimals}f", scaled.toDouble() / pow)
    val dimAlpha by animateFloatAsState(if (dim) 0.55f else 1f, if (animate) tween(220) else tween(0), label = "drumDim")
    Row(
        modifier
            .clearAndSetSemantics { contentDescription = "$text 킬로미터" }
            .graphicsLayer { alpha = dimAlpha }
            .shadow(8.dp, RoundedCornerShape(radius + gap), ambientColor = Color(0x33281F14), spotColor = Color(0x44281F14))
            .clip(RoundedCornerShape(radius + gap))
            .background(Palette.DrumGap)
            .padding(gap),
        horizontalArrangement = Arrangement.spacedBy(gap),
    ) {
        for (i in 0 until n) {
            if (i == intDigits && decimals > 0) {
                Box(Modifier.size(width = cellHeight * 0.1f, height = cellHeight)) {
                    Box(Modifier.align(Alignment.BottomCenter).padding(bottom = cellHeight * 0.12f)
                        .size(cellHeight * 0.08f).clip(CircleShape).background(Color.White.copy(alpha = 0.85f)))
                }
            }
            val decimal = i >= intDigits
            DrumCell(digits[i], direction, animate, cellW, cellHeight, radius,
                face = if (decimal) Palette.OrangeBright else Palette.Ink,
                ink = if (decimal) Palette.Night else Color.White,
                faded = !decimal && i < firstSignificant)
        }
    }
}

@Composable
private fun DrumCell(digit: Int, direction: Int, animate: Boolean, width: Dp, height: Dp, radius: Dp, face: Color, ink: Color, faded: Boolean) {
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
    val fs = TextUnit(height.value * 0.62f / density.fontScale, TextUnitType.Sp)
    val style = TextStyle(
        fontFamily = Pretendard, fontWeight = FontWeight.Bold, fontSize = fs, lineHeight = fs,
        fontFeatureSettings = "tnum", color = ink.copy(alpha = if (faded) 0.38f else 1f), textAlign = TextAlign.Center,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
    )
    Box(Modifier.size(width, height).clip(RoundedCornerShape(radius)).background(face), contentAlignment = Alignment.Center) {
        Box(Modifier.offset { IntOffset(0, (-(pos.value - floor(pos.value)) * hPx).roundToInt()) }) {
            Text(((floor(pos.value).toInt() % 10 + 10) % 10).toString(), style = style, maxLines = 1, softWrap = false)
        }
        Box(Modifier.offset { IntOffset(0, ((1f - (pos.value - floor(pos.value))) * hPx).roundToInt()) }) {
            Text((((floor(pos.value).toInt() + 1) % 10 + 10) % 10).toString(), style = style, maxLines = 1, softWrap = false)
        }
        Canvas(Modifier.matchParentSize()) {
            drawRect(Brush.verticalGradient(
                0f to Color.Black.copy(alpha = 0.5f), 0.22f to Color.Black.copy(alpha = 0.06f),
                0.5f to Color.White.copy(alpha = 0.05f), 0.78f to Color.Black.copy(alpha = 0.06f), 1f to Color.Black.copy(alpha = 0.5f)))
        }
    }
}

// =====================================================================
// 로고: 차곡차곡 쌓인 기록 3줄(아래 흰·가운데 흰·위 주황) + '차곡'
// =====================================================================

/** 쌓인 3줄 마크. 아래가 가장 길고 위로 갈수록 짧다(왼쪽 정렬). 맨 위 주황 줄이 최신 기록 */
@Composable
fun StackMark(modifier: Modifier = Modifier, unit: Dp = 6.dp, base: Color = MaterialTheme.colorScheme.onBackground, accent: Color = LocalChagok.current.accent) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(unit * 0.55f)) {
        Box(Modifier.size(width = unit * 2.45f, height = unit).clip(CircleShape).background(accent))
        Box(Modifier.size(width = unit * 3.8f, height = unit).clip(CircleShape).background(base))
        Box(Modifier.size(width = unit * 4.9f, height = unit).clip(CircleShape).background(base))
    }
}

@Composable
fun Wordmark(modifier: Modifier = Modifier, large: Boolean = false, color: Color = MaterialTheme.colorScheme.onBackground) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        StackMark(unit = if (large) 9.dp else 5.dp, base = color)
        Spacer(Modifier.width(if (large) 14.dp else 9.dp))
        Text(
            androidx.compose.ui.res.stringResource(kr.jwstudio.chagok.R.string.app_name),
            style = (if (large) MaterialTheme.typography.displayMedium else MaterialTheme.typography.headlineSmall)
                .copy(fontWeight = FontWeight.ExtraBold, letterSpacing = if (large) (-1.4).sp else (-0.6).sp),
            color = color,
        )
    }
}
