package kr.jwstudio.chagok.ui

import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kr.jwstudio.chagok.data.Purpose

/** 시스템 '애니메이션 제거'를 따른다 */
@Composable
fun reduceMotion(): Boolean {
    val ctx = LocalContext.current
    return remember {
        Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

/**
 * 시그니처: 주행거리계. 자릿수마다 세로로 굴러 올라간다(120ms, 감속).
 */
@Composable
fun Odometer(text: String, unit: String = "km", modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurface) {
    val still = reduceMotion()
    val style = MaterialTheme.typography.displayLarge.copy(color = color)
    Row(
        modifier.semantics(mergeDescendants = true) { contentDescription = "$text $unit" },
        verticalAlignment = Alignment.Bottom,
    ) {
        text.forEachIndexed { i, ch ->
            // 오른쪽 끝에서부터 같은 자리끼리 비교되도록 key = 뒤에서의 위치
            val place = text.length - i
            if (ch.isDigit()) {
                androidx.compose.runtime.key(place) {
                    AnimatedContent(
                        targetState = ch,
                        transitionSpec = {
                            if (still) (slideInVertically(tween(0)) { 0 } togetherWith slideOutVertically(tween(0)) { 0 })
                            else (slideInVertically(tween(120, easing = FastOutSlowInEasing)) { h -> h } togetherWith
                                slideOutVertically(tween(120, easing = FastOutSlowInEasing)) { h -> -h })
                        },
                        modifier = Modifier.clip(RoundedCornerShape(0.dp)),
                        label = "digit",
                    ) { d -> Text(d.toString(), style = style, maxLines = 1) }
                }
            } else {
                Text(ch.toString(), style = style, maxLines = 1)
            }
        }
        Spacer(Modifier.width(6.dp))
        Text(
            unit, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 8.dp),
        )
    }
}

/** 번호판 모양 차량 칩: 흰 바탕, 굵은 숫자, 테두리 */
@Composable
fun PlateChip(plate: String, model: String?, onClick: (() -> Unit)?, trailing: @Composable (() -> Unit)? = null) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        Modifier
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .defaultMinSize(minHeight = 48.dp)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .background(Color.White, RoundedCornerShape(8.dp))
                .border(BorderStroke(2.dp, Palette.Asphalt), RoundedCornerShape(8.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(plate, style = MaterialTheme.typography.titleLarge.merge(Tnum).copy(fontWeight = FontWeight.ExtraBold),
                color = Palette.Asphalt, maxLines = 1)
        }
        if (!model.isNullOrBlank()) {
            Spacer(Modifier.width(10.dp))
            Text(model, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        }
        trailing?.invoke()
    }
}

/** 운행목적 칩(표시용). 미선택은 노랑 테두리 + 먹색 글자 */
@Composable
fun PurposeTag(p: Purpose) {
    val c = LocalChagok.current
    val (bg, fg, border) = when (p) {
        Purpose.BUSINESS -> Triple(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, null)
        Purpose.COMMUTE -> Triple(c.commute.copy(alpha = 0.14f), MaterialTheme.colorScheme.onSurface, null)
        Purpose.PERSONAL -> Triple(c.personal.copy(alpha = 0.16f), MaterialTheme.colorScheme.onSurface, null)
        Purpose.UNSET -> Triple(c.yellow.copy(alpha = 0.18f), MaterialTheme.colorScheme.onSurface, c.yellow)
    }
    Box(
        Modifier
            .clip(CircleShape)
            .background(bg)
            .then(if (border != null) Modifier.border(1.5.dp, border, CircleShape) else Modifier)
            .padding(horizontal = 10.dp, vertical = 3.dp)
    ) {
        Text(p.label, style = MaterialTheme.typography.labelSmall, color = fg, maxLines = 1)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubTopBar(title: String, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    TopAppBar(
        title = { Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "뒤로") }
        },
        actions = actions,
        windowInsets = androidx.compose.foundation.layout.WindowInsets(0),
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
    )
}

/** 설정 목록 한 줄 */
@Composable
fun NavRow(icon: ImageVector, title: String, sub: String? = null, badge: String? = null, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (sub != null) Text(sub, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (badge != null) {
            Spacer(Modifier.width(8.dp))
            Box(Modifier.clip(CircleShape).background(LocalChagok.current.yellow).padding(horizontal = 8.dp, vertical = 2.dp)) {
                Text(badge, style = MaterialTheme.typography.labelSmall.merge(Tnum), color = Palette.OnYellow)
            }
        }
        Spacer(Modifier.width(8.dp))
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 4.dp),
    )
}

/** 흰 면 묶음(그림자 없이 선으로 구분) */
@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) { Column { content() } }
}

@Composable
fun PanelDivider() = HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(start = 20.dp))

/** 라벨 – 값 한 줄. 글꼴이 커지면 값이 아래로 내려가도록 줄바꿈 허용 */
@Composable
fun InfoRow(label: String, value: String, valueColor: Color = Color.Unspecified, numeric: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.Top) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(96.dp))
        Spacer(Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.bodyLarge.let { if (numeric) it.merge(Tnum) else it },
            color = valueColor, modifier = Modifier.weight(1f))
    }
}

/** 상태 점(정상=초록, 확인 필요=노랑, 문제=빨강) */
@Composable
fun StatusDot(state: Int, size: Dp = 10.dp) {
    val c = when (state) {
        0 -> LocalChagok.current.good
        1 -> LocalChagok.current.yellow
        else -> MaterialTheme.colorScheme.error
    }
    Box(Modifier.size(size).clip(CircleShape).background(c))
}

/** 큰 주 버튼(전폭, 높이 64dp). 눌리면 살짝 들어갔다 스프링으로 복귀 */
@Composable
fun BigButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    container: Color = MaterialTheme.colorScheme.primary, content: Color = MaterialTheme.colorScheme.onPrimary,
    enabled: Boolean = true, icon: ImageVector? = null,
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val still = reduceMotion()
    val scale by animateFloatAsState(
        if (pressed && !still) 0.97f else 1f,
        spring(dampingRatio = 0.7f, stiffness = 600f), label = "press",
    )
    androidx.compose.material3.Button(
        onClick = onClick, enabled = enabled, interactionSource = src,
        modifier = modifier.fillMaxWidth().heightIn(min = 64.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale },
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = content),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    ) {
        if (icon != null) { Icon(icon, null, Modifier.size(24.dp)); Spacer(Modifier.width(10.dp)) }
        Text(text, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

/** 노랑 강조 안내 상자(확인 필요) — 한쪽 막대 없이 전체 테두리 */
@Composable
fun AttentionBox(title: String, body: String?, actionLabel: String? = null, modifier: Modifier = Modifier, onAction: (() -> Unit)? = null) {
    val c = LocalChagok.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = c.yellow.copy(alpha = if (c.dark) 0.14f else 0.16f),
        border = BorderStroke(1.5.dp, c.yellow),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (body != null) Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f))
            if (actionLabel != null && onAction != null) {
                androidx.compose.material3.TextButton(onClick = onAction, modifier = Modifier.heightIn(min = 48.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 0.dp)) {
                    Text(actionLabel, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
