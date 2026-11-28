package kr.jwstudio.chagok.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kr.jwstudio.chagok.data.Purpose
import kr.jwstudio.chagok.data.Repository
import kr.jwstudio.chagok.data.TripEntity
import java.time.YearMonth
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private val TileOrder = listOf(Purpose.BUSINESS, Purpose.COMMUTE, Purpose.PERSONAL, Purpose.UNSET)
private fun tileTitle(p: Purpose) = if (p == Purpose.UNSET) "나중에" else p.short()
private fun tileHint(p: Purpose) = when (p) {
    Purpose.BUSINESS -> "거래처·현장"
    Purpose.COMMUTE -> "집 ↔ 회사"
    Purpose.PERSONAL -> "개인 용무"
    Purpose.UNSET -> "건너뛰기"
}

/**
 * 목적 2×2 타일(시안 A2): 누른 자리에서부터 차콜로 채워진다.
 * [onPick] 고른 목적. 같은 값을 다시 눌러도 불린다.
 */
@Composable
fun PurposeTiles(value: Purpose?, onPick: (Purpose) -> Unit, modifier: Modifier = Modifier, tileBg: Color = MaterialTheme.colorScheme.background) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TileOrder.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { p -> PurposeTile(p, value == p, tileBg, Modifier.weight(1f)) { onPick(p) } }
            }
        }
    }
}

@Composable
private fun PurposeTile(p: Purpose, selected: Boolean, bg: Color, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalChagok.current
    val buzz = rememberHaptic()
    val still = reduceMotion()
    var origin by remember { mutableStateOf(Offset.Unspecified) }
    val fill = remember { Animatable(if (selected) 1f else 0f) }
    LaunchedEffect(selected) {
        if (selected) { if (still) fill.snapTo(1f) else fill.animateTo(1f, tween(380, easing = BrandEase)) }
        else fill.animateTo(0f, tween(if (still) 0 else 180))
    }
    val dark = c.dark
    val ink = if (fill.value > 0.4f) c.onPill else MaterialTheme.colorScheme.onSurface
    val hint = if (fill.value > 0.4f) (if (dark) Palette.Sub else Color(0xFFC9C4BA)) else Palette.Muted
    Column(
        modifier
            .heightIn(min = 86.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .drawBehind {
                // inset 0 1px 0 #fff
                drawRoundRect(Brush.verticalGradient(0f to Color.White.copy(alpha = if (dark) 0.05f else 0.9f), (1.dp.toPx() / size.height) to Color.Transparent),
                    cornerRadius = CornerRadius(16.dp.toPx()))
                val f = fill.value
                if (f > 0f) {
                    val o = if (origin.isSpecified) origin else center
                    val far = maxOf(hypot(o.x, o.y), hypot(size.width - o.x, o.y), hypot(o.x, size.height - o.y), hypot(size.width - o.x, size.height - o.y))
                    drawCircle(c.pill, far * f, o)
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { pos -> origin = pos; buzz(HapticFeedbackType.SegmentTick); onClick() }
            }
            .semantics(mergeDescendants = true) {
                role = Role.RadioButton; this.selected = selected
                onClick { origin = Offset.Unspecified; onClick(); true }
            }
            .padding(14.dp),
    ) {
        Text(tileTitle(p), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 17.sp), color = ink, maxLines = 1)
        Text(tileHint(p), style = MaterialTheme.typography.bodySmall, color = hint, maxLines = 2, modifier = Modifier.padding(top = 4.dp))
    }
}

private val Offset.isSpecified get() = this != Offset.Unspecified

/** 운행 상세용: 고르기만(저장은 화면의 버튼) */
@Composable
fun PurposePicker(value: Purpose, onChange: (Purpose) -> Unit) = PurposeTiles(value, onChange, tileBg = LocalChagok.current.card)

// ---------------------------------------------------------------------
// 운행 종료 시트: 목적 고르기(누르면 바로 저장) → 요약 배지 3개
// ---------------------------------------------------------------------

/** 저장 직후 pendingReview 가 비어도 요약을 보여 줄 수 있게 시트가 운행을 붙잡아 둔다 */
@Composable
fun EndSheetHost(vm: AppViewModel, pending: TripEntity?, onMain: Boolean) {
    var held by remember { mutableStateOf<TripEntity?>(null) }
    var closed by remember { mutableStateOf(setOf<String>()) }
    if (pending != null && onMain && held?.id != pending.id && pending.id !in closed) held = pending
    held?.let { t -> EndTripSheet(vm, t, onClosed = { closed = closed + t.id; held = null }) }
}

private enum class SheetPhase { PICK, RECAP }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EndTripSheet(vm: AppViewModel, t: TripEntity, onClosed: () -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val c = LocalChagok.current
    var purpose by rememberSaveable(t.id) { mutableStateOf<Purpose?>(null) }
    var memo by rememberSaveable(t.id) { mutableStateOf(t.memo) }
    var odoStart by rememberSaveable(t.id) { mutableStateOf(t.odoStartKm?.let { fmtPlain(it) } ?: "") }
    var odoEnd by rememberSaveable(t.id) {
        mutableStateOf((t.odoEndKm ?: Repository.suggestOdoEnd(t.odoStartKm, t.distanceM))?.let { fmtPlain(it) } ?: "")
    }
    var more by rememberSaveable(t.id) { mutableStateOf(false) }
    var phase by rememberSaveable(t.id) { mutableStateOf(SheetPhase.PICK) }
    var saved by remember { mutableStateOf(false) }
    val trips by vm.trips.collectAsStateWithLifecycle()
    val buzz = rememberHaptic()
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val maxSheet = LocalConfiguration.current.screenHeightDp.dp - topInset - 56.dp

    fun close() { scope.launch { runCatching { state.hide() }; onClosed() } }
    fun save(p: Purpose) {
        if (saved) return
        saved = true
        buzz(HapticFeedbackType.Confirm)
        val ps = odoStart.toDoubleOrNull(); val pe = odoEnd.toDoubleOrNull(); val m = memo
        vm.launch(onError = { vm.say(it); saved = false }) { vm.repo.saveTripEdits(t.id, p, m, ps, pe) }
        phase = SheetPhase.RECAP
    }
    // 고른 뒤 채움이 끝나면 바로 저장(계기판·메모를 펼치지 않았을 때 — 시안 A2의 한 번 누르기)
    LaunchedEffect(purpose, more) {
        val p = purpose ?: return@LaunchedEffect
        if (!more) { delay(420); save(p) }
    }

    ModalBottomSheet(
        onDismissRequest = { if (!saved) vm.launch { vm.repo.dismissReview(t.id) }; onClosed() },
        sheetState = state,
        containerColor = c.card,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        contentWindowInsets = { WindowInsets(0) },
    ) {
        AnimatedContent(phase, transitionSpec = { fadeIn(tween(220, delayMillis = 80)) togetherWith fadeOut(tween(120)) }, label = "phase") { ph ->
            Column(
                Modifier.fillMaxWidth().heightIn(max = maxSheet).imePadding().navigationBarsPadding()
                    .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (ph == SheetPhase.PICK) {
                    Column {
                        Text("어떤 운행이었나요?", style = MaterialTheme.typography.headlineSmall)
                        Text("${fmtTime(t.startedAt)} ${Places.route(t.startAddr, t.endAddr) ?: "주소 없음"} · ${fmtKm(t.distanceM)}km",
                            style = MaterialTheme.typography.bodyMedium.merge(Tnum).copy(fontSize = 13.sp), color = Palette.Muted,
                            maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                    }
                    PurposeTiles(purpose, { purpose = it }, Modifier.padding(top = 4.dp))
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .pointerInput(Unit) { detectTapGestures { more = !more } }
                            .semantics { role = Role.Button; onClick { more = !more; true } }
                            .heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("계기판·메모 고치기", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                        Icon(if (more) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = c.sub)
                    }
                    AnimatedVisibility(more) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            OdoConfirm(odoStart, { odoStart = it }, odoEnd, { odoEnd = it }, t.distanceM)
                            OutlinedTextField(memo, { memo = it.take(200) }, label = { Text("방문처·메모 (선택)") },
                                modifier = Modifier.fillMaxWidth(), maxLines = 3, shape = RoundedCornerShape(14.dp))
                            MorphButton("저장", { save(purpose ?: Purpose.UNSET) })
                        }
                    }
                    TextButton(onClick = { vm.launch { vm.repo.dismissReview(t.id) }; saved = true; close() },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text("나중에 할게요", style = MaterialTheme.typography.labelLarge, color = c.sub)
                    }
                    Spacer(Modifier.height(4.dp))
                } else {
                    // 요약: 업무비율은 이번 달(이 운행 포함)
                    val p = purpose ?: Purpose.UNSET
                    val month = YearMonth.from(dayKey(t.startedAt))
                    val monthList = Stats.inMonth((trips ?: emptyList()).map { if (it.id == t.id) it.copy(purpose = p.code) else it }, month)
                    val ratio = Stats.businessRatio(monthList)
                    Recap(
                        title = if (p == Purpose.UNSET) "기록했어요" else "${withRo(p.short())} 저장했어요",
                        sub = Places.route(t.startAddr, t.endAddr) ?: "",
                        badges = listOf(
                            "거리" to "${fmtKm(t.distanceM)} km",
                            "시간" to fmtDuration((t.endedAt ?: t.startedAt) - t.startedAt - t.pausedMs),
                            "${month.monthValue}월 업무비율" to (ratio?.let { "$it%" } ?: "—"),
                        ),
                        onDone = { close() },
                    )
                }
            }
        }
    }
}

/**
 * 요약 배지 3개가 하나씩 튀어나오고(살짝 넘치는 스프링, 75ms 간격) 작은 반짝 조각이 퍼진다.
 * 2.8초 뒤 저절로 닫힌다.
 */
@Composable
private fun Recap(title: String, sub: String, badges: List<Pair<String, String>>, onDone: () -> Unit) {
    val t = rememberTimeline(true, 1600, key = "recap", waitIntro = false)
    LaunchedEffect(Unit) { delay(2800); onDone() }
    val c = LocalChagok.current
    Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(bottom = 8.dp)) {
        Column(Modifier.rise(t, 0f, 450f, 10.dp)) {
            Text(title, style = MaterialTheme.typography.headlineSmall)
            if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.bodyMedium, color = Palette.Muted, modifier = Modifier.padding(top = 2.dp))
        }
        Box {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                badges.forEachIndexed { i, (label, value) ->
                    val start = 160f + i * 75f
                    Column(
                        Modifier.weight(1f)
                            .graphicsLayer {
                                val s = springy(seg(t.value, start, 560f), 6.5f, 13f)
                                val k = 0.55f + 0.45f * s
                                scaleX = k; scaleY = k; alpha = clamp01(seg(t.value, start, 120f))
                                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.9f)
                            }
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (i == 2) c.pill else MaterialTheme.colorScheme.background)
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                    ) {
                        Text(label, style = MaterialTheme.typography.labelSmall, color = if (i == 2) (if (c.dark) Palette.Sub else Color(0xFFC9C4BA)) else Palette.Muted, maxLines = 1)
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                            if (i == 2) { Canvas(Modifier.size(8.dp)) { glowDot(center, size.minDimension / 2, Palette.OrangeBright, glow = 4.dp.toPx()) }; Spacer(Modifier.width(6.dp)) }
                            Text(value, style = MaterialTheme.typography.titleLarge.merge(Tnum).copy(fontWeight = FontWeight.Bold),
                                color = if (i == 2) c.onPill else MaterialTheme.colorScheme.onSurface, maxLines = 1)
                        }
                    }
                }
            }
            // 반짝 조각: 배지가 튀어나올 때 주황·크림 작은 마름모가 바깥으로 퍼지며 사라진다
            Canvas(Modifier.matchParentSize()) {
                val n = badges.size
                for (i in 0 until n) {
                    val start = 200f + i * 75f
                    val p = easeOut3(seg(t.value, start, 520f))
                    if (p <= 0f || p >= 1f) continue
                    val cx = size.width * (i + 0.5f) / n; val cy = size.height * 0.35f
                    for (k in 0 until 4) {
                        val a = (-150f + k * 40f + i * 17f) * PI.toFloat() / 180f
                        val d = (18f + 22f * p) * density
                        val x = cx + cos(a) * d; val y = cy + sin(a) * d
                        val s = (3.5f * (1f - p) + 1f) * density
                        val col = if (k % 2 == 0) Palette.OrangeBright else Palette.OrangeCream
                        val path = Path().apply { moveTo(x, y - s); lineTo(x + s * 0.6f, y); lineTo(x, y + s); lineTo(x - s * 0.6f, y); close() }
                        drawPath(path, col.copy(alpha = 1f - p))
                    }
                }
            }
        }
        MorphButton("확인", onDone, modifier = Modifier.rise(t, 420f, 400f, 8.dp))
    }
}
