package kr.jwstudio.chagok.ui

import android.graphics.Color as AColor
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.font.FontWeight
import java.time.YearMonth
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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

private enum class RecFilter { ALL, UNSET, FLAGGED }

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun RecordsScreen(vm: AppViewModel) {
    val trips by vm.trips.collectAsStateWithLifecycle()
    val vehicles by vm.vehicles.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf(RecFilter.ALL) }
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
    val c = LocalChagok.current

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item(key = "title") {
                Text("기록", style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 8.dp).semantics { heading() })
            }
            item(key = "month") { MonthStrip(all) }
            item(key = "filters") {
                LazyRow(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(filter == RecFilter.ALL, { filter = RecFilter.ALL }, label = { Text("전체 ${all.size}") },
                            shape = CircleShape, modifier = Modifier.heightIn(min = 48.dp).padding(vertical = 4.dp))
                    }
                    item {
                        FilterChip(filter == RecFilter.UNSET, { filter = RecFilter.UNSET }, label = { Text("미선택 $unsetN") },
                            shape = CircleShape,
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = c.yellow, selectedLabelColor = Palette.OnYellow),
                            border = FilterChipDefaults.filterChipBorder(true, filter == RecFilter.UNSET,
                                borderColor = if (unsetN > 0) c.yellow else MaterialTheme.colorScheme.outline),
                            modifier = Modifier.heightIn(min = 48.dp).padding(vertical = 4.dp))
                    }
                    if (flaggedN > 0) item {
                        FilterChip(filter == RecFilter.FLAGGED, { filter = RecFilter.FLAGGED }, label = { Text("확인 필요 $flaggedN") },
                            shape = CircleShape, modifier = Modifier.heightIn(min = 48.dp).padding(vertical = 4.dp))
                    }
                }
            }
            if (trips != null && shown.isEmpty()) item(key = "empty") {
                Column(Modifier.fillMaxWidth().padding(24.dp)) {
                    Text(if (filter == RecFilter.ALL) "아직 운행 기록이 없어요" else "해당하는 운행이 없어요", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(if (filter == RecFilter.ALL) "운행 탭에서 '운행 시작'을 누르면 여기에 날짜별로 쌓입니다." else "다른 필터를 눌러 보세요.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            groups.forEach { (day, list) ->
                stickyHeader(key = "h$day") {
                    Row(
                        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)
                            .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(fmtDateLong(list.first().startedAt), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                            modifier = Modifier.weight(1f))
                        Text("${list.size}건  ${fmtKm(list.sumOf { it.distanceM })} km",
                            style = MaterialTheme.typography.bodySmall.merge(Tnum), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                items(list, key = { it.id }) { t ->
                    TripRow(vm, t, plates[t.vehicleId], showSync = vm.session.value.isServer) { vm.go(Route.Trip(t.id)) }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(start = 88.dp))
                }
            }
        }
    }
}

/** 이번 달 요약: 총 km, 목적별 비율 막대 하나, 업무사용비율 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MonthStrip(all: List<TripEntity>) {
    val month = YearMonth.now()
    val list = all.filter { it.endedAt != null && YearMonth.from(dayKey(it.startedAt)) == month }
    val total = list.sumOf { it.distanceM }
    val order = listOf(Purpose.BUSINESS, Purpose.COMMUTE, Purpose.PERSONAL, Purpose.UNSET)
    val by = order.associateWith { p -> list.filter { it.purposeEnum == p }.sumOf { it.distanceM } }
    val work = (by[Purpose.BUSINESS] ?: 0) + (by[Purpose.COMMUTE] ?: 0)
    val ratio = if (total > 0) Math.round(work * 100.0 / total).toInt() else null
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
            .padding(horizontal = 18.dp, vertical = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text("${month.monthValue}월 ${list.size}건", style = MaterialTheme.typography.titleSmall.merge(Tnum),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(fmtKm(total), style = MaterialTheme.typography.displayMedium.merge(Tnum), maxLines = 1)
                    Spacer(Modifier.width(4.dp))
                    Text("km", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 5.dp))
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("업무사용비율", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(ratio?.let { "$it%" } ?: "—", style = MaterialTheme.typography.headlineMedium.merge(Tnum),
                    color = MaterialTheme.colorScheme.primary)
            }
        }
        Spacer(Modifier.height(12.dp))
        // 목적별 가로 막대 하나
        Row(Modifier.fillMaxWidth().height(12.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
            horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            order.forEach { p ->
                val m = by[p] ?: 0
                if (m > 0) Box(Modifier.weight(m.toFloat()).fillMaxHeight().background(purposeDot(p)))
            }
        }
        if (total > 0) {
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                order.forEach { p ->
                    val m = by[p] ?: 0
                    if (m > 0) Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(purposeDot(p)))
                        Spacer(Modifier.width(6.dp))
                        Text("${p.label} ${Math.round(m * 100.0 / total)}%", style = MaterialTheme.typography.bodySmall.merge(Tnum),
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TripRow(vm: AppViewModel, t: TripEntity, plate: String?, showSync: Boolean, onClick: () -> Unit) {
    val c = LocalChagok.current
    val recording = t.endedAt == null
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 76.dp)
            .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        // 시간 열
        Column(Modifier.widthIn(min = 56.dp)) {
            Text(fmtTime(t.startedAt), style = MaterialTheme.typography.titleMedium.merge(Tnum), maxLines = 1)
            Text(if (recording) "기록 중" else fmtTime(t.endedAt!!), style = MaterialTheme.typography.bodySmall.merge(Tnum),
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(if (recording) "운행 중입니다" else Places.route(t.startAddr, t.endAddr) ?: "주소 없음",
                style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.Center) {
                when {
                    recording -> Box(Modifier.clip(CircleShape).background(c.yellow).padding(horizontal = 10.dp, vertical = 3.dp)) {
                        Text("기록 중", style = MaterialTheme.typography.labelSmall, color = Palette.OnYellow)
                    }
                    t.purposeEnum == Purpose.UNSET -> PickPurposeButton(vm, t)
                    else -> Box(Modifier.heightIn(min = 24.dp), contentAlignment = Alignment.CenterStart) { PurposeTag(t.purposeEnum) }
                }
                if (t.flagList.any { it != "unset_purpose" }) Row(Modifier.heightIn(min = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.WarningAmber, null, tint = c.yellow, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("확인 필요", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (showSync && !recording && !t.synced) Row(Modifier.heightIn(min = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CloudOff, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("미전송", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (plate != null) Box(Modifier.heightIn(min = 24.dp), contentAlignment = Alignment.CenterStart) {
                    Text(plate, style = MaterialTheme.typography.labelMedium.merge(Tnum), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(fmtKm(t.distanceM), style = MaterialTheme.typography.titleLarge.merge(Tnum).copy(fontWeight = FontWeight.ExtraBold), maxLines = 1)
            Text("km", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** 미선택 행 안의 작은 노랑 버튼 → 목적 4개 메뉴 한 번에 */
@Composable
private fun PickPurposeButton(vm: AppViewModel, t: TripEntity) {
    var open by remember { mutableStateOf(false) }
    val buzz = rememberHaptic()
    Box {
        Box(
            Modifier.heightIn(min = 48.dp).clip(CircleShape).clickable(role = Role.Button) { open = true },
            contentAlignment = Alignment.CenterStart,
        ) {
            Row(
                Modifier.clip(CircleShape).background(LocalChagok.current.yellow).padding(start = 12.dp, end = 8.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("목적 선택", style = MaterialTheme.typography.labelMedium, color = Palette.OnYellow)
                Icon(Icons.Rounded.ArrowDropDown, null, tint = Palette.OnYellow, modifier = Modifier.size(18.dp))
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, shape = RoundedCornerShape(16.dp)) {
            listOf(Purpose.BUSINESS, Purpose.COMMUTE, Purpose.PERSONAL, Purpose.UNSET).forEach { p ->
                DropdownMenuItem(
                    text = { Text(p.label, style = MaterialTheme.typography.bodyLarge) },
                    leadingIcon = { Icon(purposeIcon(p), null, tint = purposeDot(p)) },
                    trailingIcon = if (p == t.purposeEnum) ({ Icon(Icons.Rounded.Check, "지금 값") }) else null,
                    modifier = Modifier.heightIn(min = 48.dp),
                    onClick = {
                        open = false
                        if (p != t.purposeEnum) {
                            buzz(HapticFeedbackType.Confirm)
                            vm.launch { vm.repo.saveTripEdits(t.id, p, t.memo, t.odoStartKm, t.odoEndKm); vm.say("목적을 '${p.label}'(으)로 저장했어요") }
                        }
                    },
                )
            }
        }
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

@Composable
fun TripDetailScreen(vm: AppViewModel, id: String) {
    val tripFlow = remember(id) { Graph.db.trips().observe(id) }
    val trip by tripFlow.collectAsStateWithLifecycle(initialValue = null)
    val vehicles by vm.vehicles.collectAsStateWithLifecycle()
    val session by vm.session.collectAsStateWithLifecycle()
    val t = trip
    Column(Modifier.fillMaxSize().navigationBarsPadding()) {
        Box(Modifier.statusBarsPadding()) { SubTopBar(t?.let { fmtDateLong(it.startedAt) } ?: "운행", { vm.back() }) }
        if (t == null) return@Column
        LaunchedEffect(t.id) { runCatching { vm.repo.ensureRoute(t.id) } }
        // 경로: 종료된 운행은 저장된 polyline, 기록 중이면 DB 점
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
            RouteMap(route, Modifier.fillMaxWidth().height(260.dp))
            Spacer(Modifier.height(16.dp))
            Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.Bottom) {
                Text(fmtKm(t.distanceM), style = MaterialTheme.typography.displayMedium.merge(Tnum))
                Spacer(Modifier.width(4.dp))
                Text("km", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp))
                Spacer(Modifier.width(16.dp))
                Box(Modifier.padding(bottom = 10.dp)) { PurposeTag(t.purposeEnum) }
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
                    shape = RoundedCornerShape(14.dp),
                    placeholder = { Text("예: 거래처 방문(판교)") })
                SectionTitle("계기판")
                Box(Modifier.padding(horizontal = 20.dp)) { OdoConfirm(odoStart, { odoStart = it }, odoEnd, { odoEnd = it }, t.distanceM) }
                Spacer(Modifier.height(16.dp))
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

/** OSM 지도 + 경로. 다크 테마에서는 타일 색을 뒤집는다. */
@Composable
fun RouteMap(route: List<Pair<Double, Double>>, modifier: Modifier) {
    val ctx = LocalContext.current
    val dark = LocalChagok.current.dark
    val lineColor = MaterialTheme.colorScheme.primary.toArgb()
    val endColor = if (dark) Palette.DText.toArgb() else Palette.Asphalt.toArgb()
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
        map.overlayManager.tilesOverlay.setColorFilter(if (dark) DarkTiles else null)
        if (route.isNotEmpty()) {
            val pts = route.map { GeoPoint(it.first, it.second) }
            if (pts.size >= 2) {
                val line = Polyline(map).apply {
                    setPoints(pts)
                    outlinePaint.color = lineColor
                    outlinePaint.strokeWidth = 6f * ctx.resources.displayMetrics.density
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
            map.overlays.add(dot(pts.first(), lineColor, "출발"))
            if (pts.size >= 2) map.overlays.add(dot(pts.last(), endColor, "도착"))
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
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)), contentAlignment = Alignment.Center) {
                Text("경로가 없습니다", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        // OSM 저작자 표시(필수)
        Text(
            "© OpenStreetMap 기여자", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp)
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f), RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

/**
 * 다크 테마 지도: 밝기만 뒤집고(반전) 색상은 180° 돌려 원래 색 계열을 되살린 뒤, 채도·밝기를 낮춘다.
 * 단순 반전(INVERT_COLORS)은 초록이 자주색으로 바뀌어 거슬린다.
 */
private val DarkTiles: android.graphics.ColorMatrixColorFilter by lazy {
    val invert = android.graphics.ColorMatrix(floatArrayOf(
        -1f, 0f, 0f, 0f, 255f,
        0f, -1f, 0f, 0f, 255f,
        0f, 0f, -1f, 0f, 255f,
        0f, 0f, 0f, 1f, 0f,
    ))
    val c = -1f; val sn = 0f // cos/sin 180°
    val hue = android.graphics.ColorMatrix(floatArrayOf(
        0.213f + c * 0.787f - sn * 0.213f, 0.715f - c * 0.715f - sn * 0.715f, 0.072f - c * 0.072f + sn * 0.928f, 0f, 0f,
        0.213f - c * 0.213f + sn * 0.143f, 0.715f + c * 0.285f + sn * 0.140f, 0.072f - c * 0.072f - sn * 0.283f, 0f, 0f,
        0.213f - c * 0.213f - sn * 0.787f, 0.715f - c * 0.715f + sn * 0.715f, 0.072f + c * 0.928f + sn * 0.072f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    ))
    val sat = android.graphics.ColorMatrix().apply { setSaturation(0.55f) }
    val dim = android.graphics.ColorMatrix().apply { setScale(0.82f, 0.85f, 0.84f, 1f) }
    val m = android.graphics.ColorMatrix()
    m.postConcat(invert); m.postConcat(hue); m.postConcat(sat); m.postConcat(dim)
    android.graphics.ColorMatrixColorFilter(m)
}
