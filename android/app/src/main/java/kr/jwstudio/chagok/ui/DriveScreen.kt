package kr.jwstudio.chagok.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BusinessCenter
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Commute
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kr.jwstudio.chagok.data.Purpose
import kr.jwstudio.chagok.data.Repository
import kr.jwstudio.chagok.data.TripEntity
import kr.jwstudio.chagok.data.VehicleEntity
import kr.jwstudio.chagok.tracking.TrackingService
import java.time.LocalDate
import java.time.YearMonth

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
    LaunchedEffect(active) {
        while (active) { now = System.currentTimeMillis(); delay(1_000) }
    }
    return now
}

/** 미터 → km (0.1 km 단위 내림, 계기판처럼) */
private fun kmFloor(m: Long): Double = Math.floorDiv(m, 100L) / 10.0

/** 공유 요소 전환에 필요한 두 범위. 모션 제거면 null → 그냥 바뀜 */
@OptIn(ExperimentalSharedTransitionApi::class)
private class SharedScopes(val st: SharedTransitionScope?, val av: AnimatedVisibilityScope?)

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun Modifier.shared(s: SharedScopes, key: String, element: Boolean = false): Modifier {
    val st = s.st ?: return this
    val av = s.av ?: return this
    return with(st) {
        if (element) this@shared.sharedElement(rememberSharedContentState(key), av)
        else this@shared.sharedBounds(
            rememberSharedContentState(key), av,
            resizeMode = SharedTransitionScope.ResizeMode.ScaleToBounds(),
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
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

    val recording = trip != null
    // 종료 직후 사라지는 주행 모드 화면이 빈 값으로 깜빡이지 않도록 마지막 운행을 잡아 둔다
    val lastTrip = remember { mutableStateOf<TripEntity?>(null) }
    if (trip != null) lastTrip.value = trip
    val vehicle = vehicles.firstOrNull { it.id == (trip?.vehicleId ?: session.selectedVehicleId) } ?: vehicles.firstOrNull()
    var pickVehicle by remember { mutableStateOf(false) }
    val still = reduceMotion()
    val buzz = rememberHaptic()

    val onStart: () -> Unit = {
        val v = vehicle
        if (v != null) when {
            consent.active == null -> vm.go(Route.Consent)
            !hasLocationPermission(ctx) -> permLauncher.launch(locationPermissions())
            else -> { buzz(HapticFeedbackType.Confirm); vm.launch { vm.repo.startTrip(v.id) } }
        }
    }

    SharedTransitionLayout(Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = recording,
            transitionSpec = {
                if (still) EnterTransition.None togetherWith ExitTransition.None
                else fadeIn(tween(240)) togetherWith fadeOut(tween(160))
            },
            label = "driveMode",
        ) { rec ->
            val scopes = SharedScopes(if (still) null else this@SharedTransitionLayout, if (still) null else this@AnimatedContent)
            val t = trip ?: lastTrip.value
            if (rec && t != null) {
                DriveMode(vm, t, vehicle, fix, scopes)
            } else {
                DriveIdle(
                    vm, vehicle, trips ?: emptyList(), unsynced, scopes,
                    canPick = vehicles.size + (if (session.isLocal) 1 else 0) > 1,
                    onPick = { pickVehicle = true }, onStart = onStart,
                    attention = {
                        when {
                            consent.active == null -> AttentionBox("위치정보 동의가 필요합니다", "동의를 철회해서 지금은 운행을 기록할 수 없습니다.",
                                "동의하기") { vm.go(Route.Consent) }
                            !permOk -> AttentionBox("위치 권한이 꺼져 있습니다", "운행 거리를 재려면 위치 권한이 필요합니다.",
                                "권한 허용") { permLauncher.launch(locationPermissions()) }
                            !fineOk -> AttentionBox("정확한 위치가 꺼져 있습니다", "대략적인 위치로는 거리가 크게 틀릴 수 있습니다.",
                                "정확한 위치 켜기") { permLauncher.launch(locationPermissions()) }
                        }
                        if (permOk && !gpsOn) AttentionBox("휴대폰 위치(GPS)가 꺼져 있습니다", "빠른 설정에서 위치를 켜 주세요.", "앱 상태 점검") { vm.go(Route.Health) }
                    },
                )
            }
        }
    }

    if (pickVehicle) VehiclePickerSheet(vm, onDismiss = { pickVehicle = false })
}

// ---------------------------------------------------------------------
// 대기: 방향표지 + 주행거리계 히어로
// ---------------------------------------------------------------------

@Composable
private fun DriveIdle(
    vm: AppViewModel, vehicle: VehicleEntity?, trips: List<TripEntity>, unsynced: Int, scopes: SharedScopes,
    canPick: Boolean, onPick: () -> Unit, onStart: () -> Unit, attention: @Composable () -> Unit,
) {
    val session by vm.session.collectAsStateWithLifecycle()
    val c = LocalChagok.current
    val buzz = rememberHaptic()
    val today = LocalDate.now()
    val month = YearMonth.now()
    val mine = trips.filter { it.endedAt != null && (vehicle == null || it.vehicleId == vehicle.id) }
    val todayN = mine.count { dayKey(it.startedAt) == today }
    val monthM = mine.filter { YearMonth.from(dayKey(it.startedAt)) == month }.sumOf { it.distanceM }
    val unset = trips.count { it.endedAt != null && it.purposeEnum == Purpose.UNSET }
    val last = mine.maxByOrNull { it.startedAt }

    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).statusBarsPadding().padding(horizontal = 20.dp),
        ) {
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                Wordmark(Modifier.weight(1f).semantics { heading() })
                if (session.isServer && unsynced > 0) {
                    Icon(Icons.Rounded.CloudOff, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("미전송 ${unsynced}건", style = MaterialTheme.typography.bodyMedium.merge(Tnum),
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(8.dp))

            // ---- 방향표지: 차량 + 오늘·이번 달 (이정표처럼 이름 왼쪽, 거리 오른쪽) ----
            SignPanel(Modifier.fillMaxWidth(), onClick = if (canPick) onPick else null) {
                if (vehicle != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LicensePlate(vehicle.plate, vehicle.ownership == "corporate", Modifier.shared(scopes, "plate", element = true))
                        Spacer(Modifier.width(12.dp))
                        Text(vehicle.model, style = MaterialTheme.typography.titleMedium, color = Color.White,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        if (canPick) Icon(Icons.Rounded.ExpandMore, "차량 바꾸기", tint = Color.White)
                    }
                    Spacer(Modifier.height(14.dp))
                    SignLine("오늘", todayN.toString(), "건")
                    SignLine("이번 달", fmtKm(monthM), "km")
                } else {
                    Text(if (session.isServer) "배정된 차량이 없습니다" else "차량을 먼저 등록해 주세요",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold), color = Color.White)
                    Spacer(Modifier.height(4.dp))
                    Text(if (session.isServer) "관리자에게 차량 배정을 요청해 주세요." else "설정 > 차량에서 추가합니다.",
                        style = MaterialTheme.typography.bodyMedium, color = Color.White)
                    if (session.isLocal) TextButton(onClick = { vm.go(Route.Vehicles) }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("차량 등록", color = Color.White, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            // ---- 히어로: 차량 계기판 ----
            if (vehicle != null) {
                Spacer(Modifier.height(32.dp))
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    OdometerDrum(vehicle.odometerKm, Modifier.shared(scopes, "odo"), intDigits = 6, decimals = 1, cellHeight = 64.dp)
                    Spacer(Modifier.height(10.dp))
                    Text("계기판 누적 km", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Spacer(Modifier.height(28.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                attention()
                if (unset > 0) {
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.yellow)
                            .clickable(role = Role.Button) { buzz(HapticFeedbackType.SegmentTick); vm.showUnsetRecords() }
                            .heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.EditNote, null, tint = Palette.OnYellow)
                        Spacer(Modifier.width(12.dp))
                        Text("목적을 안 고른 운행 ${unset}건", style = MaterialTheme.typography.titleMedium.merge(Tnum),
                            color = Palette.OnYellow, modifier = Modifier.weight(1f))
                        Text("고르기", style = MaterialTheme.typography.labelLarge, color = Palette.OnYellow)
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Palette.OnYellow)
                    }
                }
                if (last != null) {
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button) { vm.go(Route.Trip(last.id)) }
                            .heightIn(min = 56.dp).padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.History, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(Places.route(last.startAddr, last.endAddr) ?: "마지막 운행", style = MaterialTheme.typography.titleSmall,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("마지막 운행, ${fmtRelDay(last.startedAt)} ${fmtTime(last.startedAt)}", style = MaterialTheme.typography.bodySmall.merge(Tnum),
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.width(8.dp))
                        Text("${fmtKm(last.distanceM)} km", style = MaterialTheme.typography.titleMedium.merge(Tnum))
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        Box(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            MorphButton(
                "운행 시작", onStart, Modifier.shared(scopes, "primary"),
                enabled = vehicle != null, icon = Icons.Rounded.PlayArrow, rest = 32.dp,
            )
        }
    }
}

// ---------------------------------------------------------------------
// 기록 중: 주행 모드 (테마와 관계없이 아스팔트)
// ---------------------------------------------------------------------

@Composable
private fun DriveMode(vm: AppViewModel, t: TripEntity, vehicle: VehicleEntity?, fix: kr.jwstudio.chagok.geo.GeoPoint?, scopes: SharedScopes) {
    val paused = t.isPaused
    val now = rememberNow(true)
    val elapsed = (if (paused) (t.pausedAt ?: now) else now) - t.startedAt - t.pausedMs
    val still = reduceMotion()
    val buzz = rememberHaptic()

    Box(Modifier.fillMaxSize().background(Palette.Road)) {
        LaneMarkings(moving = !paused && !still, modifier = Modifier.fillMaxSize())
        Column(
            Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth().heightIn(min = 64.dp), verticalAlignment = Alignment.CenterVertically) {
                if (vehicle != null) LicensePlate(vehicle.plate, vehicle.ownership == "corporate", Modifier.shared(scopes, "plate", element = true))
                Spacer(Modifier.weight(1f))
                val pill by animateColorAsState(if (paused) Palette.Road2 else Palette.LaneYellow, label = "pill")
                Box(Modifier.clip(CircleShape).background(pill).padding(horizontal = 14.dp, vertical = 8.dp)) {
                    Text(
                        if (paused) "일시정지" else "기록 중",
                        style = MaterialTheme.typography.labelLarge, color = if (paused) Color.White else Palette.OnYellow, maxLines = 1,
                    )
                }
            }

            Spacer(Modifier.weight(1f))
            OdometerDrum(
                kmFloor(t.distanceM), Modifier.shared(scopes, "odo"), intDigits = 3, decimals = 1, cellHeight = 108.dp,
                dim = paused, onWholeChange = { buzz(HapticFeedbackType.SegmentTick) },
            )
            Spacer(Modifier.height(12.dp))
            Text("이번 운행 km", style = MaterialTheme.typography.titleMedium, color = Palette.DSub)
            Spacer(Modifier.height(28.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                DriveStat(if (elapsed < 60_000) "방금" else fmtDuration(elapsed), "경과")
                DriveStat(fmtTime(t.startedAt), "출발")
                DriveStat(gpsLabel(paused, fix, now), "GPS")
            }
            AnimatedVisibility(paused, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                Text("일시정지 — 위치를 모으지 않습니다", style = MaterialTheme.typography.titleMedium, color = Palette.DYellow,
                    textAlign = TextAlign.Center, modifier = Modifier.padding(top = 20.dp))
            }
            Spacer(Modifier.weight(1f))

            // 글꼴이 크면(130%) 두 버튼을 위아래로: 한 줄에 두면 '일시정지'가 두 줄로 깨진다
            val stacked = androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.15f
            val pauseBtn: @Composable (Modifier) -> Unit = { m ->
                MorphButton(
                    if (paused) "다시 시작" else "일시정지",
                    { if (paused) vm.repo.resumeTrip() else vm.repo.pauseTrip() },
                    m, content = Color.White, outlined = true, height = if (stacked) 56.dp else 64.dp,
                    icon = if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, haptic = HapticFeedbackType.ToggleOn,
                )
            }
            val stopBtn: @Composable (Modifier) -> Unit = { m ->
                MorphButton(
                    "운행 종료", { vm.repo.stopTrip() }, m.shared(scopes, "primary"),
                    container = Palette.LaneYellow, content = Palette.OnYellow, icon = Icons.Rounded.Stop, rest = 20.dp,
                    haptic = HapticFeedbackType.Confirm,
                )
            }
            if (stacked) {
                Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    stopBtn(Modifier)
                    pauseBtn(Modifier)
                }
            } else {
                Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    pauseBtn(Modifier.weight(0.42f))
                    stopBtn(Modifier.weight(0.58f))
                }
            }
        }
    }
}

@Composable
private fun DriveStat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 4.dp)) {
        Text(value, style = MaterialTheme.typography.titleLarge.merge(Tnum).copy(fontWeight = FontWeight.ExtraBold), color = Color.White, maxLines = 1)
        Text(label, style = MaterialTheme.typography.bodySmall, color = Palette.DSub)
    }
}

private fun gpsLabel(paused: Boolean, fix: kr.jwstudio.chagok.geo.GeoPoint?, now: Long): String = when {
    paused -> "멈춤"
    fix == null || now - fix.timeMs > 20_000 -> "찾는 중"
    fix.accuracyM <= 20f -> "좋음"
    fix.accuracyM <= 50f -> "보통"
    else -> "약함"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VehiclePickerSheet(vm: AppViewModel, onDismiss: () -> Unit) {
    val vehicles by vm.vehicles.collectAsStateWithLifecycle()
    val session by vm.session.collectAsStateWithLifecycle()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.navigationBarsPadding().padding(bottom = 16.dp)) {
            Text("차량 고르기", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
            vehicles.forEach { v ->
                Row(
                    Modifier.fillMaxWidth().clickable(role = Role.RadioButton) { vm.repo.selectVehicle(v.id); onDismiss() }
                        .heightIn(min = 64.dp).padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = v.id == session.selectedVehicleId, onClick = null)
                    Spacer(Modifier.width(12.dp))
                    Box(Modifier.weight(1f)) { PlateChip(v.plate, v.model, onClick = null, corporate = v.ownership == "corporate") }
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
// 목적 고르기: 2×2 큰 타일
// ---------------------------------------------------------------------

fun purposeIcon(p: Purpose): ImageVector = when (p) {
    Purpose.BUSINESS -> Icons.Rounded.BusinessCenter
    Purpose.COMMUTE -> Icons.Rounded.Commute
    Purpose.PERSONAL -> Icons.Rounded.ShoppingBag
    Purpose.UNSET -> Icons.Rounded.Schedule
}

private fun purposeHint(p: Purpose): String = when (p) {
    Purpose.BUSINESS -> "거래처·현장 방문"
    Purpose.COMMUTE -> "집과 회사 사이"
    Purpose.PERSONAL -> "개인 용무"
    Purpose.UNSET -> "나중에 고르기"
}

/** 목적 4개를 2×2 큰 타일로. 고르면 목적 색으로 채워지고 모서리가 둥글어진다 */
@Composable
fun PurposePicker(value: Purpose, onChange: (Purpose) -> Unit) {
    val rows = listOf(listOf(Purpose.BUSINESS, Purpose.COMMUTE), listOf(Purpose.PERSONAL, Purpose.UNSET))
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { p -> PurposeTile(p, value == p, Modifier.weight(1f)) { onChange(p) } }
            }
        }
    }
}

@Composable
private fun PurposeTile(p: Purpose, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val buzz = rememberHaptic()
    val (fill, ink) = purposeFill(p)
    val bg by animateColorAsState(if (selected) fill else MaterialTheme.colorScheme.surfaceContainerLow, spring(stiffness = 700f), label = "tileBg")
    val fg by animateColorAsState(if (selected) ink else MaterialTheme.colorScheme.onSurface, spring(stiffness = 700f), label = "tileFg")
    val corner by animateDpAsState(if (selected) 24.dp else 14.dp, spring(dampingRatio = 0.7f, stiffness = 500f), label = "tileCorner")
    val shape = RoundedCornerShape(corner)
    Column(
        modifier
            .clip(shape)
            .background(bg)
            .border(if (selected) BorderStroke(0.dp, Color.Transparent) else BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant), shape)
            .clickable(role = Role.RadioButton) { buzz(HapticFeedbackType.SegmentTick); onClick() }
            .heightIn(min = 96.dp)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(purposeIcon(p), null, tint = if (selected) fg else purposeDot(p), modifier = Modifier.size(26.dp))
            Spacer(Modifier.weight(1f))
            if (selected) Icon(Icons.Rounded.CheckCircle, "선택됨", tint = fg, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(p.label, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), color = fg, maxLines = 1)
        Text(purposeHint(p), style = MaterialTheme.typography.bodySmall, color = fg.copy(alpha = if (selected) 1f else 0.75f), maxLines = 2)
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
            textStyle = MaterialTheme.typography.bodyLarge.merge(Tnum), modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
        val s = start.toDoubleOrNull(); val e = end.toDoubleOrNull()
        val warn = s != null && e != null && e < s
        OutlinedTextField(end, { onEnd(clean(it)) }, label = { Text("주행 후 계기판 (km)") }, singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.merge(Tnum), modifier = Modifier.fillMaxWidth(),
            isError = warn,
            supportingText = {
                Text(
                    when {
                        warn -> "주행 후 값이 주행 전보다 작습니다."
                        s != null && e != null -> "계기판 차이 ${fmtOdo(e - s)} km · GPS ${fmtKm(gpsM)} km"
                        else -> "GPS 거리로 채운 제안값입니다. 계기판을 보고 고쳐 주세요."
                    }
                )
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
                OdometerDrum(e ?: s ?: 0.0, intDigits = 6, decimals = 1, cellHeight = 48.dp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(-1.0 to "−1", -0.1 to "−0.1", 0.1 to "+0.1", 1.0 to "+1").forEach { (d, label) ->
                    OutlinedButton(
                        onClick = { step(d) }, modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                        shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(horizontal = 4.dp),
                    ) { Text(label, style = MaterialTheme.typography.titleMedium.merge(Tnum), maxLines = 1) }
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
        TextButton(onClick = { manual = !manual }, modifier = Modifier.heightIn(min = 48.dp),
            contentPadding = PaddingValues(horizontal = 0.dp)) {
            Text(if (manual) "드럼으로 맞추기" else "출발·도착 직접 입력", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EndTripSheet(vm: AppViewModel, t: TripEntity) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var purpose by rememberSaveable(t.id) { mutableStateOf(t.purposeEnum) }
    var memo by rememberSaveable(t.id) { mutableStateOf(t.memo) }
    var odoStart by rememberSaveable(t.id) { mutableStateOf(t.odoStartKm?.let { fmtPlain(it) } ?: "") }
    var odoEnd by rememberSaveable(t.id) {
        mutableStateOf((t.odoEndKm ?: Repository.suggestOdoEnd(t.odoStartKm, t.distanceM))?.let { fmtPlain(it) } ?: "")
    }
    val buzz = rememberHaptic()
    // 시트가 길어도 상태 표시줄을 덮지 않게: 화면 높이 - 상태 표시줄 - 손잡이 자리
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val maxSheet = LocalConfiguration.current.screenHeightDp.dp - topInset - 56.dp
    fun close(after: suspend () -> Unit) {
        // 저장은 ViewModel 범위에서(시트가 닫히며 사라져도 끝까지)
        vm.launch { after() }
        scope.launch { runCatching { state.hide() } }
    }
    ModalBottomSheet(
        onDismissRequest = { vm.launch { vm.repo.dismissReview(t.id) } },
        sheetState = state,
        contentWindowInsets = { WindowInsets(0) },
    ) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = maxSheet).imePadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("운행을 마쳤어요", style = MaterialTheme.typography.headlineSmall)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(fmtKm(t.distanceM), style = MaterialTheme.typography.displayMedium.merge(Tnum))
                Spacer(Modifier.width(4.dp))
                Text("km", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp))
                Spacer(Modifier.weight(1f))
                Text("${fmtTime(t.startedAt)}–${fmtTime(t.endedAt ?: t.startedAt)}\n${fmtDuration((t.endedAt ?: t.startedAt) - t.startedAt - t.pausedMs)}",
                    style = MaterialTheme.typography.bodyMedium.merge(Tnum), color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End, modifier = Modifier.padding(bottom = 6.dp))
            }
            Text(Places.route(t.startAddr, t.endAddr) ?: routeLine(t), style = MaterialTheme.typography.titleMedium,
                maxLines = 2, overflow = TextOverflow.Ellipsis)

            Text("어떤 운행이었나요?", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
            PurposePicker(purpose) { purpose = it }

            Text("계기판 확인", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
            OdoConfirm(odoStart, { odoStart = it }, odoEnd, { odoEnd = it }, t.distanceM)

            OutlinedTextField(memo, { memo = it.take(200) }, label = { Text("방문처·메모 (선택)") },
                modifier = Modifier.fillMaxWidth(), maxLines = 3, shape = RoundedCornerShape(14.dp))
            Spacer(Modifier.height(4.dp))
            BigButton("저장", {
                buzz(HapticFeedbackType.Confirm)
                close { vm.repo.saveTripEdits(t.id, purpose, memo, odoStart.toDoubleOrNull(), odoEnd.toDoubleOrNull()); vm.say("저장했어요") }
            })
            TextButton(onClick = { close { vm.repo.dismissReview(t.id) } }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text("나중에 할게요", style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(8.dp))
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
