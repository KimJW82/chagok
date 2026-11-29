package kr.jwstudio.chagok.ui

import android.graphics.Color as AColor
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import kr.jwstudio.chagok.data.Graph
import kr.jwstudio.chagok.data.Purpose
import kr.jwstudio.chagok.data.TripEntity
import kr.jwstudio.chagok.geo.Polyline as PolyCodec
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToInt

private enum class RecFilter { ALL, UNSET, FLAGGED }
private enum class Period { WEEK, MONTH }

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun RecordsScreen(vm: AppViewModel) {
    val trips by vm.trips.collectAsStateWithLifecycle()
    val vehicles by vm.vehicles.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf(RecFilter.ALL) }
    var period by rememberSaveable { mutableStateOf(Period.WEEK) }
    LaunchedEffect(vm.recordsUnsetRequest) {
        if (vm.recordsUnsetRequest) { filter = RecFilter.UNSET; vm.recordsUnsetRequest = false }
    }
    val all = trips ?: emptyList()
    val unsetN = all.count { it.endedAt != null && it.purposeEnum == Purpose.UNSET }
    val flaggedN = all.count { it.flagList.any { f -> f != "unset_purpose" } }
    val shown = when (filter) {
        RecFilter.ALL -> all
        RecFilter.UNSET -> all.filter { it.endedAt != null && it.purposeEnum == Purpose.UNSET }
        RecFilter.FLAGGED -> all.filter { it.flagList.any { f -> f != "unset_purpose" } }
    }
    val groups = shown.groupBy { dayKey(it.startedAt) }
    val plates = if (vehicles.size > 1) vehicles.associate { it.id to it.plate } else emptyMap()
    val play = remember { !IntroGate.recordsPlayed }
    LaunchedEffect(Unit) { IntroGate.recordsPlayed = true }
    val t = rememberTimeline(play, 2200)
    var openRow by remember { mutableStateOf<String?>(null) }
    val firstUnset = shown.firstOrNull { it.endedAt != null && it.purposeEnum == Purpose.UNSET }?.id
    val c = LocalChagok.current

    LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(bottom = 120.dp)) {
        item(key = "title") {
            Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 12.dp).rise(t, 0f, 500f, 8.dp), verticalAlignment = Alignment.CenterVertically) {
                ScreenTitle("기록", Modifier.weight(1f))
                Segmented(listOf("이번 주", "이번 달"), if (period == Period.WEEK) 0 else 1) { period = if (it == 0) Period.WEEK else Period.MONTH }
            }
        }
        item(key = "summary") { Summary(all, period, t, Modifier.padding(horizontal = 20.dp)) }
        item(key = "filters") {
            Row(Modifier.padding(horizontal = 20.dp, vertical = 14.dp).rise(t, 300f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterPill("전체 ${all.size}", filter == RecFilter.ALL) { filter = RecFilter.ALL }
                FilterPill("미선택 $unsetN", filter == RecFilter.UNSET, accent = unsetN > 0) { filter = RecFilter.UNSET }
                if (flaggedN > 0) FilterPill("확인 필요 $flaggedN", filter == RecFilter.FLAGGED) { filter = RecFilter.FLAGGED }
            }
        }
        if (trips != null && shown.isEmpty()) item(key = "empty") {
            Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 24.dp)) {
                Text(if (filter == RecFilter.ALL) "아직 운행 기록이 없어요" else "해당하는 운행이 없어요", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(if (filter == RecFilter.ALL) "운행 탭에서 '운행 시작'을 누르면 여기에 날짜별로 차곡차곡 쌓입니다." else "다른 필터를 눌러 보세요.",
                    style = MaterialTheme.typography.bodyMedium, color = c.sub)
            }
        }
        groups.forEach { (day, list) ->
            stickyHeader(key = "h$day") {
                Row(
                    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(start = 22.dp, end = 22.dp, top = 14.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(fmtDateLong(list.first().startedAt), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
                    Text("${list.size}건 · ${fmtKm(list.sumOf { it.distanceM })} km", style = MaterialTheme.typography.bodySmall.merge(Tnum), color = c.sub)
                }
            }
            items(list, key = { it.id }) { tr ->
                SwipeTripRow(
                    vm, tr, plates[tr.vehicleId], showSync = vm.session.value.isServer,
                    open = openRow == tr.id, onOpen = { o -> openRow = if (o) tr.id else if (openRow == tr.id) null else openRow },
                    hint = tr.id == firstUnset,
                    modifier = Modifier.padding(horizontal = 20.dp).rise(t, 500f),
                ) { vm.go(Route.Trip(tr.id)) }
            }
        }
    }
}

/** 작은 두 칸 토글(이번 주 / 이번 달) */
@Composable
private fun Segmented(items: List<String>, sel: Int, onSel: (Int) -> Unit) {
    val c = LocalChagok.current
    Row(Modifier.clip(CircleShape).background(c.track).padding(3.dp)) {
        items.forEachIndexed { i, s ->
            val on = i == sel
            Box(
                Modifier.clip(CircleShape).background(if (on) c.card else Color.Transparent)
                    .clickable(role = Role.Tab) { onSel(i) }.semantics { selected = on }
                    .heightIn(min = 36.dp).padding(horizontal = 12.dp), contentAlignment = Alignment.Center,
            ) {
                Text(s, style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium),
                    color = if (on) MaterialTheme.colorScheme.onSurface else c.sub, maxLines = 1)
            }
        }
    }
}

@Composable
private fun FilterPill(text: String, selected: Boolean, accent: Boolean = false, onClick: () -> Unit) {
    val c = LocalChagok.current
    Box(
        Modifier.clip(CircleShape)
            .background(if (selected) c.pill else if (accent) c.tagBg else c.track)
            .clickable(role = Role.Tab, onClick = onClick).semantics { this.selected = selected }
            .heightIn(min = 40.dp).padding(horizontal = 14.dp), contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium.merge(Tnum).copy(fontSize = 13.sp),
            color = if (selected) c.onPill else if (accent) c.tagInk else MaterialTheme.colorScheme.onSurface, maxLines = 1)
    }
}

/**
 * 이번 주/달 요약 카드(시안 A3): 굴러가는 km + 지난 기간 대비 칩, 막대(업무 부분은 주황, 오늘은 주황),
 * 막대 누르면 말풍선, 목적 비율 막대 + 범례.
 */
@Composable
private fun Summary(all: List<TripEntity>, period: Period, t: androidx.compose.runtime.State<Float>, modifier: Modifier) {
    val c = LocalChagok.current
    val today = LocalDate.now()
    val done = all.filter { it.endedAt != null }
    val days: List<LocalDate> = if (period == Period.WEEK) (6 downTo 0).map { today.minusDays(it.toLong()) }
        else (1..today.lengthOfMonth()).map { today.withDayOfMonth(it) }
    val byDay = done.groupBy { dayKey(it.startedAt) }
    val values = days.map { d -> byDay[d]?.sumOf { it.distanceM } ?: 0L }
    val biz = days.map { d -> byDay[d]?.filter { it.purposeEnum == Purpose.BUSINESS || it.purposeEnum == Purpose.COMMUTE }?.sumOf { it.distanceM } ?: 0L }
    val inPeriod = done.filter { dayKey(it.startedAt) in days.first()..days.last() }
    val total = inPeriod.sumOf { it.distanceM }
    val prevDays = if (period == Period.WEEK) days.first().minusDays(7)..days.first().minusDays(1)
        else YearMonth.from(today).minusMonths(1).let { it.atDay(1)..it.atEndOfMonth() }
    val prev = done.filter { dayKey(it.startedAt) in prevDays }.sumOf { it.distanceM }
    val by = Stats.byPurpose(inPeriod)
    var tip by remember(period) { mutableStateOf<Int?>(null) }
    val max = (values.maxOrNull() ?: 0L).coerceAtLeast(1L)
    val dark = c.dark
    val barBase = if (dark) Palette.DTrack else Color(0xFFDCD8CF)

    Column(modifier.fillMaxWidth().rise(t, 50f, 600f, 16.dp).softCard(18.dp).padding(18.dp)) {
        Text(if (period == Period.WEEK) "이번 주 주행" else "${today.monthValue}월 주행", style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = Palette.Muted)
        Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = 4.dp)) {
            RollingNumber(total / 1000.0, MaterialTheme.typography.displayLarge.copy(fontSize = 40.sp), MaterialTheme.colorScheme.onSurface,
                from = if (t.value < 1e6f) 0.0 else null, delayMs = 250, unit = "킬로미터")
            Text("km", style = MaterialTheme.typography.titleLarge, color = Palette.Muted, modifier = Modifier.padding(start = 4.dp, bottom = 6.dp))
            Spacer(Modifier.weight(1f))
            if (prev > 0) {
                val d = total - prev
                Box(Modifier.padding(bottom = 8.dp).graphicsLayer { val s = springy(seg(t.value, 1300f, 600f)); scaleX = s; scaleY = s }
                    .clip(CircleShape).background(if (d >= 0) c.tagBg else c.track).padding(horizontal = 8.dp, vertical = 3.dp)) {
                    Text("${if (d >= 0) "▲" else "▼"} ${fmtKm(kotlin.math.abs(d))}km", style = MaterialTheme.typography.labelSmall.merge(Tnum),
                        color = if (d >= 0) c.tagInk else c.sub)
                }
            }
        }
        // 막대
        Box(Modifier.fillMaxWidth().padding(top = 14.dp)) {
            Canvas(
                Modifier.fillMaxWidth().height(76.dp).pointerInput(days) {
                    detectTapGestures { pos ->
                        val n = days.size; val gap = if (n > 10) 3.dp.toPx() else 8.dp.toPx()
                        val bw = (size.width - gap * (n - 1)) / n
                        val i = (pos.x / (bw + gap)).toInt().coerceIn(0, n - 1)
                        tip = if (tip == i) null else i
                    }
                }.clearAndSetSemantics { contentDescription = "기간 막대 그래프, 총 ${fmtKm(total)}km" },
            ) {
                val n = days.size; val gap = if (n > 10) 3.dp.toPx() else 8.dp.toPx()
                val bw = (size.width - gap * (n - 1)) / n
                values.forEachIndexed { i, v ->
                    val p = springy(seg(t.value, 350f + i * (if (n > 10) 12f else 45f) * (1f - i / (n * 2f)), 900f), 6f, 10f + (v / 1000f).coerceAtMost(70f) / 12f)
                    val hFull = maxOf(3.dp.toPx(), v.toFloat() / max * size.height)
                    val h = hFull * p
                    val x = i * (bw + gap)
                    val r = minOf(6.dp.toPx(), bw / 2)
                    val isToday = days[i] == today
                    val col = if (tip == i) (if (dark) Color(0xFF4A4741) else Color(0xFFB9B4A9)) else barBase
                    if (isToday && v > 0) glowRoundRect(Offset(x, size.height - h), Size(bw, h), r, c.accent, glow = 5.dp.toPx())
                    else {
                        drawRoundRect(col, Offset(x, size.height - h), Size(bw, h), CornerRadius(r))
                        val bh = if (v > 0) h * (biz[i].toFloat() / v) * easeOut3(seg(t.value, 1400f + i * 30f, 500f)) else 0f
                        if (bh > 0.5f) drawRoundRect(c.accent.copy(alpha = 0.85f), Offset(x, size.height - bh), Size(bw, bh), CornerRadius(r))
                    }
                }
            }
            tip?.let { i ->
                val v = values[i]; val b = biz[i]
                Column(
                    Modifier.align(Alignment.TopCenter).clip(RoundedCornerShape(10.dp)).background(Palette.Ink).padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text("${days[i].monthValue}/${days[i].dayOfMonth} · ${fmtKm(v)}km", style = MaterialTheme.typography.labelSmall.merge(Tnum), color = Color.White)
                    if (v > 0) Text("업무 ${(b * 100.0 / v).roundToInt()}%", style = MaterialTheme.typography.labelSmall.merge(Tnum), color = Palette.OrangeBright)
                }
            }
        }
        if (period == Period.WEEK) Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            days.forEach { d ->
                Text(if (d == today) "오늘" else d.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.KOREAN),
                    Modifier.weight(1f), style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp), color = Palette.Muted, textAlign = TextAlign.Center)
            }
        }
        // 목적 비율 막대
        val order = listOf(Purpose.BUSINESS, Purpose.COMMUTE, Purpose.PERSONAL, Purpose.UNSET)
        Row(Modifier.padding(top = 16.dp).fillMaxWidth().height(10.dp).clip(CircleShape).background(c.track),
            horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            order.forEachIndexed { i, p ->
                val m = by[p] ?: 0
                if (m > 0) Box(Modifier.weight(m.toFloat()).fillMaxHeight().graphicsLayer {
                    scaleX = easeOutExpo(seg(t.value, 1000f + i * 80f, 600f)); transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                }.background(if (p == Purpose.UNSET) c.tagInk.copy(alpha = 0.45f) else purposeDot(p)))
            }
        }
        if (total > 0) FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            order.forEach { p ->
                val m = by[p] ?: 0
                if (m > 0) Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(RoundedCornerShape(3.dp)).background(if (p == Purpose.UNSET) c.tagInk.copy(alpha = 0.45f) else purposeDot(p)))
                    Spacer(Modifier.width(6.dp))
                    Text("${p.short()} ${Math.round(m * 100.0 / total)}%", style = MaterialTheme.typography.bodySmall.merge(Tnum), color = c.sub)
                }
            }
        } else Text("이 기간에는 운행이 없어요", style = MaterialTheme.typography.bodySmall, color = c.sub, modifier = Modifier.padding(top = 10.dp))
    }
}

/**
 * 기록 행(시안 A3). 목적 미선택 행은 왼쪽으로 밀면 업무/출퇴근/비업무 버튼이 나온다.
 * '미선택' 태그를 눌러도 열린다. 고르면 바로 저장되고 닫힌다.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SwipeTripRow(
    vm: AppViewModel, t: TripEntity, plate: String?, showSync: Boolean, open: Boolean, onOpen: (Boolean) -> Unit, hint: Boolean,
    modifier: Modifier = Modifier, onClick: () -> Unit,
) {
    val c = LocalChagok.current
    val recording = t.endedAt == null
    val swipeable = !recording && t.purposeEnum == Purpose.UNSET
    val density = LocalDensity.current
    val actionW = with(density) { 232.dp.toPx() }
    val x = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val buzz = rememberHaptic()
    val still = reduceMotion()
    LaunchedEffect(open, swipeable) {
        val target = if (open && swipeable) -actionW else 0f
        if (still) x.snapTo(target) else x.animateTo(target, spring(dampingRatio = 0.72f, stiffness = 420f))
    }
    fun pick(p: Purpose) {
        buzz(HapticFeedbackType.SegmentTick)
        onOpen(false)
        vm.launch { vm.repo.saveTripEdits(t.id, p, t.memo, t.odoStartKm, t.odoEndKm); vm.say("${withRo(p.short())} 저장했어요") }
    }
    Column(modifier.sharedTrip(t.id, 0.dp)) {
        Box(Modifier.fillMaxWidth().clipToBounds()) {
            if (swipeable) Row(
                Modifier.matchParentSize().padding(vertical = 8.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf(Purpose.BUSINESS, Purpose.COMMUTE, Purpose.PERSONAL).forEach { p ->
                    Box(
                        Modifier.padding(start = 6.dp).width(70.dp).fillMaxHeight().clip(RoundedCornerShape(14.dp))
                            .background(if (p == Purpose.BUSINESS) c.pill else c.track)
                            .clickable(role = Role.Button) { pick(p) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(p.short(), style = MaterialTheme.typography.labelMedium, color = if (p == Purpose.BUSINESS) c.onPill else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth()
                    .offset { IntOffset(x.value.roundToInt(), 0) }
                    .background(MaterialTheme.colorScheme.background)
                    .then(if (swipeable) Modifier.pointerInput(t.id) {
                        detectHorizontalDragGestures(
                            onDragEnd = { onOpen(x.value < -actionW / 2); scope.launch { x.animateTo(if (x.value < -actionW / 2) -actionW else 0f, spring(dampingRatio = 0.72f, stiffness = 420f)) } },
                            onDragCancel = { scope.launch { x.animateTo(0f) } },
                        ) { _, dx ->
                            scope.launch {
                                val nx = x.value + dx
                                // 열린 자리 너머로는 고무줄처럼 덜 따라온다
                                x.snapTo(if (nx < -actionW) -actionW + (nx + actionW) * 0.3f else nx.coerceAtMost(0f))
                            }
                        }
                    } else Modifier)
                    .clickable(role = Role.Button) { if (open) onOpen(false) else onClick() }
                    .semantics {
                        if (swipeable) customActions = listOf(Purpose.BUSINESS, Purpose.COMMUTE, Purpose.PERSONAL).map { p ->
                            CustomAccessibilityAction("${withRo(p.short())} 저장") { pick(p); true }
                        }
                    }
                    .heightIn(min = 60.dp).padding(horizontal = 2.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.widthIn(min = 52.dp).padding(end = 8.dp)) {
                    Text(fmtTime(t.startedAt), style = MaterialTheme.typography.bodyMedium.merge(Tnum).copy(fontSize = 13.sp), color = Palette.Muted, maxLines = 1)
                    if (!recording) Text(fmtTime(t.endedAt!!), style = MaterialTheme.typography.bodySmall.merge(Tnum), color = Palette.Muted.copy(alpha = 0.7f), maxLines = 1)
                }
                Column(Modifier.weight(1f)) {
                    FlowRow(verticalArrangement = Arrangement.Center, itemVerticalAlignment = Alignment.CenterVertically) {
                        val a = Places.short(t.startAddr); val b = Places.short(t.endAddr)
                        Text(if (recording) "운행 중입니다" else Places.route(t.startAddr, t.endAddr) ?: "주소 없음",
                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.width(8.dp))
                        if (recording) Box(Modifier.clip(CircleShape).background(c.tagBg).padding(horizontal = 8.dp, vertical = 3.dp)) {
                            Text("기록 중", style = MaterialTheme.typography.labelSmall, color = c.tagInk)
                        } else PurposeTag(t.purposeEnum, Modifier.then(if (swipeable) Modifier.clip(CircleShape).clickable(role = Role.Button) { onOpen(!open) } else Modifier)
                            .padding(vertical = 2.dp))
                    }
                    val extras = buildList {
                        if (t.flagList.any { it != "unset_purpose" }) add("확인 필요")
                        if (showSync && !recording && !t.synced) add("미전송")
                        if (plate != null) add(plate)
                    }
                    if (extras.isNotEmpty()) Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        if ("확인 필요" in extras) Icon(Icons.Rounded.WarningAmber, null, tint = c.accent, modifier = Modifier.size(14.dp).padding(end = 2.dp))
                        Text(extras.joinToString(" · "), style = MaterialTheme.typography.bodySmall.merge(Tnum), color = c.sub)
                    }
                }
                Spacer(Modifier.width(8.dp))
                Text(fmtKm(t.distanceM), style = MaterialTheme.typography.titleMedium.merge(Tnum).copy(fontWeight = FontWeight.Bold), maxLines = 1)
            }
        }
        if (hint && !open) Text("← 밀어서 목적 고르기", style = MaterialTheme.typography.bodySmall, color = c.tagInk,
            modifier = Modifier.padding(start = 54.dp, bottom = 6.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** 서버 검증 flags → 운전자에게 보여 줄 문장 */
fun flagText(f: String): String? = when (f) {
    "zero_distance" -> "거리가 거의 0인데 5분 넘게 기록됐습니다."
    "odo_backwards" -> "계기판 시작값이 직전 운행의 종료값보다 작습니다."
    "odo_jump" -> "계기판 차이가 GPS 거리보다 훨씬 큽니다."
    "odo_gap" -> "직전 운행과 계기판 값이 이어지지 않습니다(빠진 운행이 있을 수 있음)."
    "overlap" -> "같은 차량의 다른 운행과 시간이 겹칩니다."
    "speed" -> "평균 속도가 비정상적으로 높습니다."
    "sync_rejected_vehicle_not_found" -> "서버가 받지 않았습니다: 회사에 등록되지 않은 차량입니다. 관리자에게 알려 주세요."
    "sync_rejected_forbidden" -> "서버가 받지 않았습니다: 이 운행을 보낼 권한이 없습니다."
    else -> if (f.startsWith("sync_rejected")) "서버가 이 운행을 받지 않았습니다. 관리자에게 알려 주세요." else null
}

/** 운행 상세. 행/카드에서 커지며 열리고(공유 요소), 닫으면 원래 자리로 줄어든다 */
@Composable
fun TripDetailScreen(vm: AppViewModel, id: String) {
    val tripFlow = remember(id) { Graph.db.trips().observe(id) }
    val trip by tripFlow.collectAsStateWithLifecycle(initialValue = null)
    val vehicles by vm.vehicles.collectAsStateWithLifecycle()
    val session by vm.session.collectAsStateWithLifecycle()
    val t = trip
    Column(Modifier.fillMaxSize().sharedTrip(id, 22.dp).background(MaterialTheme.colorScheme.background).navigationBarsPadding()) {
        Row(Modifier.statusBarsPadding().fillMaxWidth().heightIn(min = 56.dp).padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(t?.let { fmtDateLong(it.startedAt) } ?: "운행", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).semantics { heading() })
            IconButton(onClick = { vm.back() }) { Icon(Icons.Rounded.Close, contentDescription = "닫기") }
        }
        if (t == null) return@Column
        LaunchedEffect(t.id) { runCatching { vm.repo.ensureRoute(t.id) } }
        val route by produceState<List<Pair<Double, Double>>>(emptyList(), t.id, t.route, t.distanceM) {
            value = t.route?.let { PolyCodec.decode(it) } ?: Graph.db.points().forTrip(t.id).map { it.lat to it.lng }
        }
        var purpose by rememberSaveable(t.id) { mutableStateOf(t.purposeEnum) }
        var memo by rememberSaveable(t.id) { mutableStateOf(t.memo) }
        var odoStart by rememberSaveable(t.id) { mutableStateOf(t.odoStartKm?.let { fmtPlain(it) } ?: "") }
        var odoEnd by rememberSaveable(t.id) { mutableStateOf(t.odoEndKm?.let { fmtPlain(it) } ?: "") }
        val changed = purpose != t.purposeEnum || memo != t.memo ||
            odoStart.toDoubleOrNull() != t.odoStartKm || odoEnd.toDoubleOrNull() != t.odoEndKm

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            // 지도(무거운 View)는 커지는 전환이 끝난 뒤에 붙인다 — 첫 프레임이 막혀 전환이 끊기지 않게
            var mapReady by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { kotlinx.coroutines.delay(480); mapReady = true }
            if (mapReady) RouteMap(route, Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(240.dp).clip(RoundedCornerShape(18.dp)))
            else Box(Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(240.dp).clip(RoundedCornerShape(18.dp)).background(LocalChagok.current.track))
            Spacer(Modifier.height(16.dp))
            Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.Bottom) {
                Text(fmtKm(t.distanceM), style = MaterialTheme.typography.displayLarge.copy(fontSize = 40.sp))
                Spacer(Modifier.width(4.dp))
                Text("km", style = MaterialTheme.typography.titleLarge, color = Palette.Muted, modifier = Modifier.padding(bottom = 6.dp))
                Spacer(Modifier.width(12.dp))
                PurposeTag(t.purposeEnum, Modifier.padding(bottom = 10.dp))
            }
            Places.route(t.startAddr, t.endAddr)?.let {
                Text(it, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp))
            }
            Spacer(Modifier.height(12.dp))
            Panel {
                val end = t.endedAt
                InfoRow("시간", if (end == null) "${fmtTime(t.startedAt)} – 기록 중" else
                    "${fmtTime(t.startedAt)} – ${fmtTime(end)} (${fmtDuration(end - t.startedAt - t.pausedMs)})", numeric = true)
                PanelDivider()
                if (t.pausedMs > 0) { InfoRow("일시정지", fmtDuration(t.pausedMs), numeric = true); PanelDivider() }
                InfoRow("출발", t.startAddr.ifBlank { t.startLat?.let { "%.5f, %.5f".format(it, t.startLng) } ?: "—" })
                PanelDivider()
                InfoRow("도착", t.endAddr.ifBlank { t.endLat?.let { "%.5f, %.5f".format(it, t.endLng) } ?: "—" })
                PanelDivider()
                InfoRow("차량", vehicles.firstOrNull { it.id == t.vehicleId }?.let { "${it.plate} ${it.model}".trim() } ?: "—", numeric = true)
                PanelDivider()
                InfoRow("전송", when {
                    !session.isServer -> "이 폰에만 저장"
                    t.endedAt == null -> "운행이 끝나면 보냅니다"
                    t.synced -> "서버에 보냈어요"
                    else -> "아직 못 보냈어요. 연결되면 자동으로 보냅니다."
                })
            }
            val flags = t.flagList.mapNotNull { flagText(it) }
            if (flags.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                AttentionBox("확인 필요", flags.joinToString("\n"), modifier = Modifier.padding(horizontal = 16.dp))
            }
            if (t.endedAt != null) {
                SectionTitle("운행 목적")
                Box(Modifier.padding(horizontal = 20.dp)) { PurposePicker(purpose) { purpose = it } }
                SectionTitle("방문처·메모")
                OutlinedTextField(memo, { memo = it.take(200) }, modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp), maxLines = 3,
                    shape = RoundedCornerShape(14.dp), placeholder = { Text("예: 거래처 방문(판교)") })
                SectionTitle("계기판")
                Box(Modifier.padding(horizontal = 20.dp)) { OdoConfirm(odoStart, { odoStart = it }, odoEnd, { odoEnd = it }, t.distanceM) }
                Spacer(Modifier.height(16.dp))
                if (!session.isServer || !t.synced) {
                    var askDelete by remember { mutableStateOf(false) }
                    TextButton(onClick = { askDelete = true }, modifier = Modifier.padding(horizontal = 8.dp).heightIn(min = 48.dp)) {
                        Text("이 운행 삭제", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelLarge)
                    }
                    if (askDelete) androidx.compose.material3.AlertDialog(
                        onDismissRequest = { askDelete = false },
                        title = { Text("이 운행을 삭제할까요?") },
                        text = { Text("${fmtTime(t.startedAt)} ${Places.route(t.startAddr, t.endAddr) ?: ""} · ${fmtKm(t.distanceM)}km\n지운 운행은 되돌릴 수 없습니다.") },
                        confirmButton = {
                            TextButton(onClick = {
                                askDelete = false
                                vm.launch { if (vm.repo.deleteTrip(t.id)) { vm.back(); vm.say("운행을 삭제했어요") } }
                            }) { Text("삭제", color = MaterialTheme.colorScheme.error) }
                        },
                        dismissButton = { TextButton(onClick = { askDelete = false }) { Text("취소") } },
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
        }
        if (t.endedAt != null) {
            Box(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                BigButton("변경 저장", {
                    vm.launch {
                        vm.repo.saveTripEdits(t.id, purpose, memo, odoStart.toDoubleOrNull(), odoEnd.toDoubleOrNull())
                        vm.say("저장했어요")
                    }
                }, enabled = changed)
            }
        }
    }
}

/** OSM 지도 + 경로(주황). 다크 테마에서는 타일 색을 뒤집는다. */
@Composable
fun RouteMap(route: List<Pair<Double, Double>>, modifier: Modifier) {
    val ctx = LocalContext.current
    val dark = LocalChagok.current.dark
    val lineColor = LocalChagok.current.accent.toArgb()
    val endColor = if (dark) Palette.DText.toArgb() else Palette.Ink.toArgb()
    val map = remember {
        MapView(ctx).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            isTilesScaledToDpi = true
            minZoomLevel = 4.0
            controller.setZoom(15.0)
            controller.setCenter(GeoPoint(37.5663, 126.9779))
        }
    }
    DisposableEffect(Unit) {
        map.onResume()
        onDispose { map.onPause(); map.onDetach() }
    }
    LaunchedEffect(route, dark) {
        map.overlays.clear()
        map.overlayManager.tilesOverlay.setColorFilter(if (dark) DarkTiles else WarmTiles)
        if (route.isNotEmpty()) {
            val pts = route.map { GeoPoint(it.first, it.second) }
            if (pts.size >= 2) {
                val line = Polyline(map).apply {
                    setPoints(pts)
                    outlinePaint.color = lineColor
                    outlinePaint.strokeWidth = 5f * ctx.resources.displayMetrics.density
                    outlinePaint.strokeCap = Paint.Cap.ROUND
                    outlinePaint.strokeJoin = Paint.Join.ROUND
                }
                map.overlays.add(line)
            }
            fun dot(p: GeoPoint, color: Int, title: String) = Marker(map).apply {
                position = p
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                icon = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    val s = (16 * ctx.resources.displayMetrics.density).toInt()
                    setSize(s, s); setColor(color); setStroke((3 * ctx.resources.displayMetrics.density).toInt(), AColor.WHITE)
                }
                this.title = title
                setInfoWindow(null)
            }
            map.overlays.add(dot(pts.first(), endColor, "출발"))
            if (pts.size >= 2) map.overlays.add(dot(pts.last(), lineColor, "도착"))
            map.post {
                if (pts.size >= 2) {
                    val box = BoundingBox.fromGeoPoints(pts)
                    map.zoomToBoundingBox(box.increaseByScale(1.3f), false, (32 * ctx.resources.displayMetrics.density).toInt())
                    if (map.zoomLevelDouble > 17.0) map.controller.setZoom(17.0)
                } else {
                    map.controller.setZoom(16.0); map.controller.setCenter(pts.first())
                }
            }
        }
        map.invalidate()
    }
    Box(modifier.clipToBounds()) {
        AndroidView({ map }, Modifier.fillMaxSize().clipToBounds())
        if (route.isEmpty()) {
            Box(Modifier.fillMaxSize().background(LocalChagok.current.track), contentAlignment = Alignment.Center) {
                Text("경로가 없습니다", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text(
            "© OpenStreetMap 기여자", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp)
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f), RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

/** 라이트: 지도 채도를 낮춰 따뜻한 무채색 화면에 맞춘다 */
private val WarmTiles: android.graphics.ColorMatrixColorFilter by lazy {
    android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix().apply { setSaturation(0.35f) })
}

/** 다크 테마 지도: 반전 + 색상 180° 회전 + 채도·밝기 낮춤 */
private val DarkTiles: android.graphics.ColorMatrixColorFilter by lazy {
    val invert = android.graphics.ColorMatrix(floatArrayOf(
        -1f, 0f, 0f, 0f, 255f,
        0f, -1f, 0f, 0f, 255f,
        0f, 0f, -1f, 0f, 255f,
        0f, 0f, 0f, 1f, 0f,
    ))
    val c = -1f; val sn = 0f
    val hue = android.graphics.ColorMatrix(floatArrayOf(
        0.213f + c * 0.787f - sn * 0.213f, 0.715f - c * 0.715f - sn * 0.715f, 0.072f - c * 0.072f + sn * 0.928f, 0f, 0f,
        0.213f - c * 0.213f + sn * 0.143f, 0.715f + c * 0.285f + sn * 0.140f, 0.072f - c * 0.072f - sn * 0.283f, 0f, 0f,
        0.213f - c * 0.213f - sn * 0.787f, 0.715f - c * 0.715f + sn * 0.715f, 0.072f + c * 0.928f + sn * 0.072f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    ))
    val sat = android.graphics.ColorMatrix().apply { setSaturation(0.3f) }
    val dim = android.graphics.ColorMatrix().apply { setScale(0.8f, 0.8f, 0.78f, 1f) }
    val m = android.graphics.ColorMatrix()
    m.postConcat(invert); m.postConcat(hue); m.postConcat(sat); m.postConcat(dim)
    android.graphics.ColorMatrixColorFilter(m)
}
