package kr.jwstudio.chagok.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kr.jwstudio.chagok.data.Graph
import kr.jwstudio.chagok.data.Purpose
import kr.jwstudio.chagok.data.TripEntity
import kr.jwstudio.chagok.data.VehicleEntity
import kr.jwstudio.chagok.geo.Polyline as PolyCodec
import kr.jwstudio.chagok.tracking.TrackingService
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToInt

fun hasLocationPermission(ctx: Context) =
    ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

fun hasFineLocation(ctx: Context) =
    ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

fun locationEnabled(ctx: Context): Boolean {
    val lm = ctx.getSystemService(LocationManager::class.java) ?: return false
    return androidx.core.location.LocationManagerCompat.isLocationEnabled(lm)
}

/** 1초마다 바뀌는 현재 시각(기록 중 경과 시간 표시용) */
@Composable
private fun rememberNow(active: Boolean): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(active) { while (active) { now = System.currentTimeMillis(); delay(1_000) } }
    return now
}

private fun kmOf(m: Long): Double = Math.floorDiv(m, 100L) / 10.0

/** 저장된 경로(없으면 null) */
@Composable
fun rememberRoutePoints(t: TripEntity?): List<Pair<Double, Double>>? {
    val r = t?.route
    return remember(r) { r?.let { runCatching { PolyCodec.decode(it) }.getOrNull()?.takeIf { p -> p.size >= 2 } } }
}

@Composable
fun DriveScreen(vm: AppViewModel) {
    val ctx = LocalContext.current
    val session by vm.session.collectAsStateWithLifecycle()
    val vehicles by vm.vehicles.collectAsStateWithLifecycle()
    val trip by vm.activeTrip.collectAsStateWithLifecycle()
    val consent by vm.consent.collectAsStateWithLifecycle()
    val trips by vm.trips.collectAsStateWithLifecycle()
    val unsynced by vm.unsynced.collectAsStateWithLifecycle()
    val fix by TrackingService.lastFix.collectAsStateWithLifecycle()

    var permOk by remember { mutableStateOf(hasLocationPermission(ctx)) }
    var fineOk by remember { mutableStateOf(hasFineLocation(ctx)) }
    var gpsOn by remember { mutableStateOf(locationEnabled(ctx)) }
    LifecycleResumeEffect(Unit) {
        permOk = hasLocationPermission(ctx); fineOk = hasFineLocation(ctx); gpsOn = locationEnabled(ctx)
        onPauseOrDispose { }
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        permOk = hasLocationPermission(ctx); fineOk = hasFineLocation(ctx)
    }

    val vehicle = vehicles.firstOrNull { it.id == (trip?.vehicleId ?: session.selectedVehicleId) } ?: vehicles.firstOrNull()
    var pickVehicle by remember { mutableStateOf(false) }
    val still = reduceMotion()
    val buzz = rememberHaptic()

    // ---- '준비됐어요' (혼자 쓰기 설정 직후 첫 진입 1회) ----
    var ready by remember {
        mutableStateOf(IntroGate.justSetUp && !still).also { if (it.value) { IntroGate.justSetUp = false; IntroGate.open.value = false } }
    }
    val firstArrival = remember { ready }

    // ---- 기록 화면 펼침: 시작 버튼 자리에서 화면 전체로 ----
    var ctaRect by remember { mutableStateOf<Rect?>(null) }
    val expand = remember { Animatable(if (trip != null) 1f else 0f) }
    val lastTrip = remember { mutableStateOf<TripEntity?>(null) }
    if (trip != null) lastTrip.value = trip
    val recording = trip != null
    LaunchedEffect(recording) {
        if (recording) {
            if (still) expand.snapTo(1f)
            else {
                // 기록 화면을 처음 그리는 비용이 펼침 첫 프레임을 잡아먹지 않게 두 프레임 뒤에 시작
                androidx.compose.runtime.withFrameMillis { }; androidx.compose.runtime.withFrameMillis { }
                expand.animateTo(1f, tween(620, easing = androidx.compose.animation.core.CubicBezierEasing(0.32f, 0.72f, 0f, 1f)))
            }
        }
        else { if (still) expand.snapTo(0f) else expand.animateTo(0f, tween(420, easing = BrandEase)) }
    }

    val onStart: () -> Unit = {
        val v = vehicle
        if (v != null) when {
            consent.active == null -> vm.go(Route.Consent)
            !hasLocationPermission(ctx) -> permLauncher.launch(locationPermissions())
            else -> { buzz(HapticFeedbackType.Confirm); vm.launch { vm.repo.startTrip(v.id) } }
        }
    }

    Box(Modifier.fillMaxSize()) {
        DriveIdle(
            vm, vehicle, trips ?: emptyList(), unsynced, firstArrival,
            canPick = vehicles.size + (if (session.isLocal) 1 else 0) > 1,
            onPick = { pickVehicle = true }, onStart = onStart, onCta = { ctaRect = it },
            attention = {
                when {
                    consent.active == null -> AttentionBox("위치정보 동의가 필요합니다", "동의를 철회해서 지금은 운행을 기록할 수 없습니다.", "동의하기") { vm.go(Route.Consent) }
                    !permOk -> AttentionBox("위치 권한이 꺼져 있습니다", "운행 거리를 재려면 위치 권한이 필요합니다.", "권한 허용") { permLauncher.launch(locationPermissions()) }
                    !fineOk -> AttentionBox("정확한 위치가 꺼져 있습니다", "대략적인 위치로는 거리가 크게 틀릴 수 있습니다.", "켜기") { permLauncher.launch(locationPermissions()) }
                }
                if (permOk && !gpsOn) AttentionBox("휴대폰 위치(GPS)가 꺼져 있습니다", "빠른 설정에서 위치를 켜 주세요.", "점검") { vm.go(Route.Health) }
            },
        )
        val shownTrip = trip ?: lastTrip.value
        if (shownTrip != null && (recording || expand.value > 0.001f)) {
            RecordScreen(vm, shownTrip, vehicle, fix, expand = { expand.value }, from = ctaRect, live = recording)
        }
    }

    if (ready) ReadyCurtain(line = session.userName.takeIf { it.isNotBlank() }?.let { "$it 님, 준비됐어요" } ?: "준비됐어요", onDone = { ready = false })
    if (pickVehicle) VehiclePickerSheet(vm, onDismiss = { pickVehicle = false })
}

// ---------------------------------------------------------------------
// 운행 탭(대기) — 시안 A4
// ---------------------------------------------------------------------

@Composable
private fun DriveIdle(
    vm: AppViewModel, vehicle: VehicleEntity?, trips: List<TripEntity>, unsynced: Int, firstArrival: Boolean,
    canPick: Boolean, onPick: () -> Unit, onStart: () -> Unit, onCta: (Rect) -> Unit, attention: @Composable () -> Unit,
) {
    val session by vm.session.collectAsStateWithLifecycle()
    val c = LocalChagok.current
    val today = LocalDate.now()
    val month = YearMonth.now()
    val mine = trips.filter { it.endedAt != null && (vehicle == null || it.vehicleId == vehicle.id) }
    val monthList = Stats.inMonth(mine, month)
    val monthM = monthList.sumOf { it.distanceM }
    val ratio = Stats.businessRatio(monthList)
    val days = Stats.lastDays(mine, today)
    val labels = rememberWeekLabels(days.map { it.first }, today)
    val delta = Stats.monthToDateDelta(mine, today)
    val todayList = mine.filter { dayKey(it.startedAt) == today }.sortedBy { it.startedAt }
    val last = mine.maxByOrNull { it.startedAt }
    val noTrips = mine.isEmpty()

    // 등장 연출: 이 프로세스에서 처음 열 때만(자주 여는 화면은 두 번째부터 생략)
    val play = remember { !IntroGate.drivePlayed }
    val fromCurtain = remember { !IntroGate.open.value }
    LaunchedEffect(Unit) { IntroGate.drivePlayed = true }
    val t = rememberTimeline(play, 4800)
    val still = reduceMotion()
    val nav = WindowInsets.navigationBars

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 6.dp),
        ) {
            // ---- 헤더 ----
            Row(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 16.dp).rise(t, 0f, 500f, 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${month.monthValue}월 운행", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
                    if (vehicle != null) Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        PlateChip(vehicle.plate)
                        Spacer(Modifier.width(8.dp))
                        Text(listOf(vehicle.model, if (vehicle.ownership == "corporate") "법인" else "개인").filter { it.isNotBlank() }.joinToString(" · "),
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp), color = c.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (session.isServer && unsynced > 0) {
                    Icon(Icons.Rounded.CloudOff, null, tint = c.sub, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("미전송 $unsynced", style = MaterialTheme.typography.labelSmall.merge(Tnum), color = c.sub)
                    Spacer(Modifier.width(10.dp))
                }
                if (canPick) Box(
                    Modifier.size(48.dp).padding(3.dp).softCard(21.dp, elevation = 6.dp)
                        .clickable(role = Role.Button, onClick = onPick).semantics { contentDescription = "차량 바꾸기" },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.SwapHoriz, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp)) }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { attention() }

            // ---- 어두운 히어로 ----
            HeroSurface(
                Modifier.fillMaxWidth().padding(top = 0.dp)
                    .onGloballyPositioned { IntroGate.heroRect.value = it.boundsInWindow() }
                    .graphicsLayer {
                        if (!fromCurtain) {
                            val h = easeOutExpo(seg(t.value, 50f, 700f))
                            alpha = clamp01(h * 1.5f); translationY = (1f - h) * 24.dp.toPx()
                        }
                    }
                    .glossOnce(t, 1700f),
            ) {
                HeroFx(t, moving = !still, modifier = Modifier.matchParentSize())
                if (vehicle == null) {
                    Column(Modifier.padding(18.dp)) {
                        Kick("시작 전")
                        Spacer(Modifier.height(10.dp))
                        Text(if (session.isServer) "배정된 차량이 없습니다" else "차량을 먼저 등록해 주세요",
                            style = MaterialTheme.typography.headlineSmall, color = Color.White)
                        Text(if (session.isServer) "관리자에게 차량 배정을 요청해 주세요." else "설정 > 차량에서 추가합니다.",
                            style = MaterialTheme.typography.bodyMedium, color = Palette.HeroSub)
                        if (session.isLocal) TextButton(onClick = { vm.go(Route.Vehicles) }, modifier = Modifier.heightIn(min = 48.dp),
                            contentPadding = PaddingValues(0.dp)) { Text("차량 등록", color = Palette.OrangeCream, style = MaterialTheme.typography.labelLarge) }
                    }
                } else {
                    Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 16.dp)) {
                        Row(verticalAlignment = Alignment.Top) {
                            Column(Modifier.weight(1f)) {
                                Kick(if (noTrips) "계기판 누적" else "${month.monthValue}월 운행", modifier = Modifier.rise(t, 200f, 500f, 6.dp))
                                Spacer(Modifier.height(8.dp))
                                Row(verticalAlignment = Alignment.Bottom) {
                                    val big = MaterialTheme.typography.displayLarge.copy(color = Color.White, fontSize = (if (noTrips) 36 else 46).sp)
                                    // 계기판 누적 ↔ 이번 달 km 는 다른 숫자: 굴러서 바뀌지 않게 새로 그린다
                                    androidx.compose.runtime.key(noTrips) {
                                        RollingNumber(
                                            if (noTrips) vehicle.odometerKm else kmOf(monthM), big, Color.White,
                                            from = if (play || firstArrival) 0.0 else null, delayMs = if (play) 300 else 0, durationMs = if (firstArrival) 1500 else 1300,
                                            unit = "킬로미터",
                                        )
                                    }
                                    Spacer(Modifier.width(4.dp))
                                    Text("km", style = MaterialTheme.typography.titleLarge, color = Palette.HeroMuted, modifier = Modifier.padding(bottom = 6.dp))
                                }
                                Text(
                                    when {
                                        noTrips -> "첫 운행부터 여기 쌓여요"
                                        monthList.isEmpty() -> "이번 달 첫 운행을 기다리고 있어요"
                                        delta != null -> "${monthList.size}건 · 지난달보다 ${if (delta >= 0) "+" else "−"}${fmtKm(kotlin.math.abs(delta))}km"
                                        else -> "${monthList.size}건 · 오늘 ${todayList.size}건"
                                    },
                                    style = MaterialTheme.typography.bodyMedium.merge(Tnum).copy(fontSize = 13.sp), color = Palette.HeroSub,
                                    modifier = Modifier.padding(top = 4.dp).rise(t, 1300f, 500f, 6.dp),
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            val target = when {
                                noTrips -> 1f
                                ratio != null -> ratio / 100f
                                else -> 0f
                            }
                            val ringStart = if (firstArrival) 300f else 450f
                            HeroRing(
                                fill = { target * easeOut3(seg(t.value, ringStart, 1300f)) },
                                value = when {
                                    noTrips -> "완료"
                                    ratio != null -> "${(ratio * easeOut3(seg(t.value, ringStart, 1300f))).roundToInt()}%"
                                    else -> "—"
                                },
                                label = if (noTrips) "준비" else "업무비율",
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        WeekBars(days.map { it.second }, labels, todayIndex = days.lastIndex,
                            rise = { i -> springy(seg(t.value, 550f + i * 40f * (1f - i / 14f), 900f), 6f, 10f + (days[i].second / 1000f).coerceAtMost(70f) / 12f) })
                    }
                }
            }

            // ---- 마지막 운행 ----
            if (last != null) {
                val pts = rememberRoutePoints(last)
                Row(
                    Modifier.padding(top = 10.dp).fillMaxWidth().rise(t, 350f, 550f, 12.dp)
                        .sharedTrip(last.id).softCard(18.dp).glossOnce(t, 1850f)
                        .clickable(role = Role.Button) { vm.go(Route.Trip(last.id)) }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MiniRoute(pts, draw = { easeOut3(seg(t.value, 700f, 1600f)) }, pulse = { pulseTwice(t.value, 2300f) },
                        modifier = Modifier.size(width = 108.dp, height = 60.dp),
                        track = MaterialTheme.colorScheme.outlineVariant, line = c.accent, dotRing = c.card)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(if (dayKey(last.startedAt) == today) "오늘 마지막 운행" else "마지막 운행 · ${fmtRelDay(last.startedAt)}",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = Palette.Muted)
                        Text(Places.route(last.startAddr, last.endAddr) ?: "주소 없음", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                        Row(Modifier.padding(top = 2.dp)) {
                            Text("${fmtTime(last.startedAt)} · ${fmtKm(last.distanceM)}km", style = MaterialTheme.typography.bodySmall.merge(Tnum).copy(fontSize = 12.5.sp), color = Palette.Muted)
                            if (last.purposeEnum == Purpose.UNSET) Text(" · 목적 미선택", style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = c.tagInk)
                        }
                    }
                }
            }

            // ---- 오늘 ----
            Row(Modifier.fillMaxWidth().padding(start = 2.dp, end = 2.dp, top = 20.dp, bottom = 6.dp).rise(t, 450f, 500f, 10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("오늘", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).semantics { heading() })
                Text("전체 보기", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium, fontSize = 13.sp), color = Palette.Muted,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button) { vm.tab = Tab.RECORDS }
                        .heightIn(min = 40.dp).padding(horizontal = 4.dp, vertical = 10.dp))
            }
            if (todayList.isEmpty()) {
                Text(if (noTrips) "아직 기록이 없어요. 아래 '운행 시작'을 누르면 첫 기록이 쌓입니다." else "오늘은 아직 운행이 없어요.",
                    style = MaterialTheme.typography.bodyMedium, color = c.sub, modifier = Modifier.padding(horizontal = 2.dp, vertical = 10.dp).rise(t, 500f))
            }
            todayList.forEachIndexed { i, tr ->
                TripLine(tr, modifier = Modifier.rise(t, 500f + listOf(0f, 50f, 90f).getOrElse(i) { 110f }).let { m -> if (tr.id == last?.id) m else m.sharedTrip(tr.id, 0.dp) }) {
                    vm.go(Route.Trip(tr.id))
                }
            }
            Spacer(Modifier.height(190.dp))
        }

        // 목록이 버튼 뒤로 지나갈 때 글자가 겹쳐 보이지 않게 바탕색으로 흐려 준다
        val bg = MaterialTheme.colorScheme.background
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(230.dp)
            .background(androidx.compose.ui.graphics.Brush.verticalGradient(0f to bg.copy(alpha = 0f), 0.35f to bg.copy(alpha = 0.92f), 1f to bg)))
        // ---- 운행 시작(차콜 알약, 주황 점 빛 + 한 번 반짝) ----
        Box(
            Modifier.align(Alignment.BottomCenter).windowInsetsPadding(nav)
                .padding(start = 20.dp, end = 20.dp, bottom = 88.dp).rise(t, 550f, 600f, 20.dp)
                .onGloballyPositioned { onCta(it.boundsInWindow()) },
        ) {
            MorphButton("운행 시작", onStart, enabled = vehicle != null, dot = true, dotColor = Palette.Orange.let { if (c.dark) Palette.Orange else it },
                gloss = t to 2000f)
        }
    }
}

/** 운행 한 줄(시간 · 출발→도착 + 태그 · km) */
@Composable
fun TripLine(t: TripEntity, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = LocalChagok.current
    Column(modifier.background(MaterialTheme.colorScheme.background).clickable(role = Role.Button, onClick = onClick)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 2.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(fmtTime(t.startedAt), style = MaterialTheme.typography.bodyMedium.merge(Tnum).copy(fontSize = 13.sp), color = Palette.Muted,
                modifier = Modifier.widthIn(min = 52.dp).padding(end = 8.dp))
            RouteText(t, Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            Text(fmtKm(t.distanceM), style = MaterialTheme.typography.titleMedium.merge(Tnum).copy(fontWeight = FontWeight.Bold), maxLines = 1)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** 풍덕천동 → 역삼동 [업무] */
@Composable
fun RouteText(t: TripEntity, modifier: Modifier = Modifier) {
    val a = Places.short(t.startAddr); val b = Places.short(t.endAddr)
    androidx.compose.foundation.layout.FlowRow(modifier, verticalArrangement = Arrangement.Center, itemVerticalAlignment = Alignment.CenterVertically) {
        Text(
            when {
                t.endedAt == null -> "운행 중"
                a != null && b != null && a != b -> "$a → $b"
                a != null && b != null -> "$a 안에서"
                a != null -> "$a 출발"
                b != null -> "$b 도착"
                else -> "주소 없음"
            },
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp), maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.width(8.dp))
        if (t.endedAt != null) PurposeTag(t.purposeEnum, Modifier.padding(vertical = 2.dp))
    }
}

// ---------------------------------------------------------------------
// 기록 중 — 차콜 화면(시안 A1/A4). 시작 버튼 자리에서 펼쳐진다.
// ---------------------------------------------------------------------

@Composable
private fun RecordScreen(vm: AppViewModel, t: TripEntity, vehicle: VehicleEntity?, fix: kr.jwstudio.chagok.geo.GeoPoint?,
                         expand: () -> Float, from: Rect?, live: Boolean) {
    val paused = t.isPaused
    val now = rememberNow(live)
    val elapsed = (if (paused) (t.pausedAt ?: now) else now) - t.startedAt - t.pausedMs
    val still = reduceMotion()
    val density = LocalDensity.current
    val inner = remember { Animatable(if (expand() >= 1f) 1f else 0f) }
    LaunchedEffect(live) {
        if (live) { if (inner.value < 1f) { if (!still) delay(260); inner.animateTo(1f, if (still) tween(0) else tween(420, easing = BrandEase)) } }
        else inner.animateTo(0f, tween(if (still) 0 else 160))
    }
    val km = kmOf(t.distanceM)

    Box(
        Modifier.fillMaxSize()
            .graphicsLayer {
                val m = expand()
                val r = from
                if (r != null && m < 1f) {
                    // 버튼 사각형 → 화면 전체 (모서리 30 → 0)
                    val l = r.left * (1 - m); val tp = r.top * (1 - m)
                    val rr = size.width + (r.right - size.width) * (1 - m); val b = size.height + (r.bottom - size.height) * (1 - m)
                    clip = true
                    shape = object : androidx.compose.ui.graphics.Shape {
                        override fun createOutline(size: Size, layoutDirection: androidx.compose.ui.unit.LayoutDirection, density: androidx.compose.ui.unit.Density) =
                            androidx.compose.ui.graphics.Outline.Rounded(androidx.compose.ui.geometry.RoundRect(l, tp, rr, b, CornerRadius(30.dp.toPx() * (1 - m))))
                    }
                } else if (r == null) alpha = m
            }
            .background(Palette.Night)
            .clickable(enabled = false) { },
    ) {
        Canvas(Modifier.fillMaxSize()) { drawRect(Palette.heroBrush(size.width, size.height * 0.7f)) }
        val tl = rememberTimeline(true, 1, key = "rec", waitIntro = false)
        HeroFx(tl, moving = !paused && !still, modifier = Modifier.fillMaxSize(), flowCount = 3, cometCount = 0)
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp)
                .graphicsLayer { alpha = inner.value; translationY = (1f - inner.value) * 20.dp.toPx() },
        ) {
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                RecDot(paused = paused, moving = !still)
                Spacer(Modifier.width(10.dp))
                val start = Places.short(t.startAddr)
                Text(
                    if (paused) "일시정지 · 위치를 모으지 않아요" else "기록 중" + (start?.let { " · ${it}에서 출발" } ?: ""),
                    style = MaterialTheme.typography.bodyMedium, color = Color(0xFFC9C4BA), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                )
                if (vehicle != null) PlateChip(vehicle.plate, onDark = true)
            }
            Spacer(Modifier.height(18.dp))
            val dim by animateFloatAsState(if (paused) 0.55f else 1f, tween(if (still) 0 else 220), label = "dim")
            Row(Modifier.graphicsLayer { alpha = dim }, verticalAlignment = Alignment.Bottom) {
                val scale = minOf(1f, 1.15f / density.fontScale)
                RollingNumber(km, MaterialTheme.typography.displayLarge.copy(fontSize = (84 * scale).sp, letterSpacing = (-4).sp, lineHeight = (90 * scale).sp),
                    Color.White, durationMs = 700, unit = "킬로미터")
                Spacer(Modifier.width(6.dp))
                Text("km", style = MaterialTheme.typography.headlineMedium, color = Palette.Muted, modifier = Modifier.padding(bottom = 12.dp))
            }
            Row(Modifier.padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(26.dp)) {
                RecMeta("경과", fmtClock(elapsed))
                RecMeta("속도", if (paused || fix == null || now - fix.timeMs > 20_000) "—" else "${((fix.speedMps ?: 0f) * 3.6f).roundToInt()}")
                RecMeta("GPS", gpsLabel(paused, fix, now))
            }
            // 진행 표시선: 10 km마다 한 바퀴 채워지는 주황 선(실제 경로 모양 아님)
            val prog by animateFloatAsState(((km % 10.0) / 10.0).toFloat(), tween(if (still) 0 else 700, easing = BrandEase), label = "trail")
            Canvas(Modifier.fillMaxWidth().height(200.dp).padding(top = 28.dp)) {
                val w = size.width; val h = size.height
                val path = Path().apply {
                    moveTo(w * 0.03f, h * 0.81f)
                    cubicTo(w * 0.17f, h * 0.81f, w * 0.2f, h * 0.25f, w * 0.37f, h * 0.34f)
                    cubicTo(w * 0.54f, h * 0.43f, w * 0.6f, h * 0.88f, w * 0.71f, h * 0.56f)
                    cubicTo(w * 0.8f, h * 0.3f, w * 0.91f, h * 0.13f, w * 0.97f, h * 0.15f)
                }
                drawPath(path, Color(0xFF33312C), style = Stroke(4.dp.toPx(), cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 10.dp.toPx()))))
                val pm = PathMeasure().apply { setPath(path, false) }
                val p = (prog * inner.value).coerceIn(0.002f, 1f)
                val seg = Path(); pm.getSegment(0f, pm.length * p, seg, true)
                val col = if (paused) Palette.HeroMuted else Palette.OrangeBright
                glowPath(seg, col, 4.dp.toPx(), glow = 7.dp.toPx(), strength = if (paused) 0.3f else 1f)
                val head = pm.getPosition(pm.length * p)
                drawCircle(Palette.Night, 9.dp.toPx(), head)
                drawCircle(col, 6.dp.toPx(), head)
            }
            // 운행기록부에 그대로 들어가는 값: 출발 시각·출발 계기판 → 지금 계기판(예상)
            val odoStart = t.odoStartKm ?: vehicle?.odometerKm
            Column(
                Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(18.dp))
                    .background(Color.White.copy(alpha = 0.05f)).padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                @Composable fun line(label: String, value: String, strong: Boolean = false) = Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(label, style = MaterialTheme.typography.bodyMedium, color = Palette.HeroMuted, modifier = Modifier.weight(1f))
                    Text(value, style = MaterialTheme.typography.titleMedium.merge(Tnum), color = if (strong) Color.White else Color(0xFFC9C4BA))
                }
                line("출발", fmtTime(t.startedAt))
                if (odoStart != null) {
                    line("출발 계기판", "${fmtKmPlain(odoStart)} km")
                    line("지금 계기판 (예상)", "${fmtKmPlain(odoStart + km)} km", strong = true)
                }
            }
            Spacer(Modifier.weight(1f))

            val stacked = density.fontScale > 1.15f
            val pauseBtn: @Composable (Modifier) -> Unit = { m ->
                Row(
                    m.heightIn(min = 60.dp).clip(RoundedCornerShape(30.dp)).border(BorderStroke(1.5.dp, Color.White.copy(alpha = 0.28f)), RoundedCornerShape(30.dp))
                        .clickable(role = Role.Button, enabled = live) { if (paused) vm.repo.resumeTrip() else vm.repo.pauseTrip() }
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, null, tint = Color.White, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (paused) "다시 시작" else "일시정지", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = Color.White, maxLines = 1)
                }
            }
            val stopBtn: @Composable (Modifier) -> Unit = { m ->
                Box(m) {
                    MorphButton("운행 종료", { if (live) vm.repo.stopTrip() }, container = Palette.OrangeBright, content = Palette.Night,
                        haptic = HapticFeedbackType.Confirm, glow = Palette.OrangeBright)
                }
            }
            if (stacked) {
                Column(Modifier.fillMaxWidth().padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    stopBtn(Modifier.fillMaxWidth()); pauseBtn(Modifier.fillMaxWidth())
                }
            } else {
                Row(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 24.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    pauseBtn(Modifier.weight(0.42f)); stopBtn(Modifier.weight(0.58f))
                }
            }
        }
    }
}

/** 기록 중 점: 주황 빛 + 퍼지는 고리(무한 — 예외적으로 허용). 일시정지면 회색으로 멈춘다 */
@Composable
private fun RecDot(paused: Boolean, moving: Boolean) {
    val p = if (moving && !paused) {
        val inf = rememberInfiniteTransition(label = "rec")
        inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Restart), label = "pulse").value
    } else 0f
    Canvas(Modifier.size(22.dp)) {
        val col = if (paused) Palette.HeroMuted else Palette.OrangeBright
        if (!paused && moving) drawCircle(col.copy(alpha = 1f - p), 5.dp.toPx() + 6.dp.toPx() * (1f + p * 0.6f) * 0.9f, center, style = Stroke(2.dp.toPx()))
        if (paused) drawCircle(col, 5.dp.toPx(), center) else glowDot(center, 5.dp.toPx(), col)
    }
}

@Composable
private fun RecMeta(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = Palette.Muted)
        Text(value, style = MaterialTheme.typography.headlineSmall.merge(Tnum), color = Color.White, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
    }
}

private fun gpsLabel(paused: Boolean, fix: kr.jwstudio.chagok.geo.GeoPoint?, now: Long): String = when {
    paused -> "멈춤"
    fix == null || now - fix.timeMs > 20_000 -> "찾는 중"
    fix.accuracyM <= 20f -> "양호"
    fix.accuracyM <= 50f -> "보통"
    else -> "약함"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VehiclePickerSheet(vm: AppViewModel, onDismiss: () -> Unit) {
    val vehicles by vm.vehicles.collectAsStateWithLifecycle()
    val session by vm.session.collectAsStateWithLifecycle()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = LocalChagok.current.card) {
        Column(Modifier.navigationBarsPadding().padding(bottom = 16.dp)) {
            Text("차량 고르기", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
            vehicles.forEach { v ->
                Row(
                    Modifier.fillMaxWidth().clickable(role = Role.RadioButton) { vm.repo.selectVehicle(v.id); onDismiss() }
                        .heightIn(min = 60.dp).padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = v.id == session.selectedVehicleId, onClick = null)
                    Spacer(Modifier.width(12.dp))
                    PlateChip(v.plate)
                    Spacer(Modifier.width(10.dp))
                    Text(v.model, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (session.isLocal) {
                TextButton(onClick = { onDismiss(); vm.go(Route.Vehicles) }, modifier = Modifier.padding(horizontal = 16.dp).heightIn(min = 48.dp)) {
                    Icon(Icons.Rounded.Add, null); Spacer(Modifier.width(8.dp)); Text("차량 추가")
                }
            }
        }
    }
}

// ---------------------------------------------------------------------
// 계기판 확인
// ---------------------------------------------------------------------

/** 계기판 전/후 입력 (직접 입력) */
@Composable
fun OdoFields(start: String, onStart: (String) -> Unit, end: String, onEnd: (String) -> Unit, gpsM: Long) {
    fun clean(s: String) = s.filter { it.isDigit() || it == '.' }.take(9)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(start, { onStart(clean(it)) }, label = { Text("주행 전 계기판 (km)") }, singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.merge(Tnum), modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
        val s = start.toDoubleOrNull(); val e = end.toDoubleOrNull()
        val warn = s != null && e != null && e < s
        OutlinedTextField(end, { onEnd(clean(it)) }, label = { Text("주행 후 계기판 (km)") }, singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.merge(Tnum), modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp),
            isError = warn,
            supportingText = {
                Text(when {
                    warn -> "주행 후 값이 주행 전보다 작습니다."
                    s != null && e != null -> "계기판 차이 ${fmtOdo(e - s)} km · GPS ${fmtKm(gpsM)} km"
                    else -> "GPS 거리로 채운 제안값입니다. 계기판을 보고 고쳐 주세요."
                })
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
    }
}

/** 종료 계기판을 드럼 숫자로 보여 주고 ±0.1 / ±1 로 맞춘다. 직접 입력도 열 수 있다 */
@Composable
fun OdoConfirm(start: String, onStart: (String) -> Unit, end: String, onEnd: (String) -> Unit, gpsM: Long) {
    val s = start.toDoubleOrNull(); val e = end.toDoubleOrNull()
    var manual by rememberSaveable { mutableStateOf(s == null && e == null) }
    val buzz = rememberHaptic()
    fun step(d: Double) {
        val base = e ?: s ?: 0.0
        val v = (Math.round((base + d) * 10.0) / 10.0).coerceAtLeast(0.0)
        buzz(HapticFeedbackType.SegmentTick)
        onEnd(fmtPlain(v))
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!manual) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                OdometerDrum(e ?: s ?: 0.0, intDigits = 6, decimals = 1, cellHeight = 46.dp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(-1.0 to "−1", -0.1 to "−0.1", 0.1 to "+0.1", 1.0 to "+1").forEach { (d, label) ->
                    OutlinedButton(
                        onClick = { step(d) }, modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                        shape = RoundedCornerShape(26.dp), contentPadding = PaddingValues(horizontal = 4.dp),
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f)),
                    ) { Text(label, style = MaterialTheme.typography.titleMedium.merge(Tnum), maxLines = 1, color = MaterialTheme.colorScheme.onSurface) }
                }
            }
            val warn = s != null && e != null && e < s
            Text(
                when {
                    warn -> "도착 값이 출발(${fmtOdo(s)} km)보다 작습니다."
                    s != null && e != null -> "출발 ${fmtOdo(s)} km에서 ${fmtOdo(e - s)} km 달림 · GPS ${fmtKm(gpsM)} km"
                    else -> "GPS 거리로 채운 제안값입니다. 계기판을 보고 맞춰 주세요."
                },
                style = MaterialTheme.typography.bodyMedium.merge(Tnum),
                color = if (warn) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        AnimatedVisibility(manual) { OdoFields(start, onStart, end, onEnd, gpsM) }
        TextButton(onClick = { manual = !manual }, modifier = Modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 0.dp)) {
            Text(if (manual) "드럼으로 맞추기" else "출발·도착 직접 입력", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

fun routeLine(t: TripEntity): String {
    val a = t.startAddr.ifBlank { null }
    val b = t.endAddr.ifBlank { null }
    return when {
        a != null && b != null -> "$a → $b"
        a != null -> "$a 출발"
        b != null -> "$b 도착"
        t.startLat != null -> "주소를 찾지 못했어요 (좌표는 저장됨)"
        else -> "위치 기록이 없습니다"
    }
}

/** 입력칸용: 천 단위 구분 없이 소수 1자리 */
fun fmtPlain(v: Double): String = String.format(java.util.Locale.US, "%.1f", v)
private fun fmtKmPlain(v: Double): String = java.text.DecimalFormat("#,##0.0").format(kotlin.math.floor(v * 10 + 1e-6) / 10)
