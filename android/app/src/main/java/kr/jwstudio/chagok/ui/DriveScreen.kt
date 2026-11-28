package kr.jwstudio.chagok.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kr.jwstudio.chagok.R
import kr.jwstudio.chagok.data.Purpose
import kr.jwstudio.chagok.data.Repository
import kr.jwstudio.chagok.data.TripEntity
import kr.jwstudio.chagok.tracking.TrackingService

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

@OptIn(ExperimentalMaterial3Api::class)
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
    val paused = trip?.isPaused == true
    val now = rememberNow(recording)
    val vehicle = vehicles.firstOrNull { it.id == (trip?.vehicleId ?: session.selectedVehicleId) } ?: vehicles.firstOrNull()
    var pickVehicle by remember { mutableStateOf(false) }
    val unset = trips?.count { it.endedAt != null && it.purposeEnum == Purpose.UNSET } ?: 0
    val c = LocalChagok.current

    Column(Modifier.fillMaxSize()) {
        // ---- 윗단: 기록 중이면 차선 노랑 띠 ----
        if (recording) {
            val t = trip!!
            val elapsed = (if (paused) (t.pausedAt ?: now) else now) - t.startedAt - t.pausedMs
            Column(Modifier.fillMaxWidth().background(c.yellow)) {
                Spacer(Modifier.windowInsetsTopHeight(WindowInsets.statusBars))
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(if (paused) Palette.OnYellow.copy(alpha = 0.4f) else Palette.OnYellow))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        when {
                            paused -> "일시정지 중 · ${fmtDuration(elapsed)}"
                            elapsed < 60_000 -> "기록 중 · 방금 시작"
                            else -> "기록 중 ${fmtDuration(elapsed)}"
                        },
                        style = MaterialTheme.typography.titleMedium, color = Palette.OnYellow, modifier = Modifier.weight(1f),
                    )
                    Text(gpsLabel(paused, fix, now), style = MaterialTheme.typography.bodyMedium, color = Palette.OnYellow,
                        textAlign = TextAlign.End)
                }
            }
        } else {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().heightIn(min = 56.dp).padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f).semantics { heading() })
                if (session.isServer && unsynced > 0) {
                    Icon(Icons.Rounded.CloudOff, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("미전송 ${unsynced}건", style = MaterialTheme.typography.bodyMedium.merge(Tnum),
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // ---- 가운데: 차량 + 주행거리계 ----
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(16.dp))
            Text("차량", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            if (vehicle != null) {
                PlateChip(vehicle.plate, vehicle.model, onClick = if (!recording && vehicles.size + (if (session.isLocal) 1 else 0) > 1) ({ pickVehicle = true }) else null,
                    trailing = if (!recording && vehicles.size + (if (session.isLocal) 1 else 0) > 1) ({
                        Icon(Icons.Rounded.ExpandMore, "차량 바꾸기", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
                    }) else null)
            } else {
                Text(if (session.isServer) "운전할 수 있는 차량이 없습니다. 관리자에게 차량 배정을 요청해 주세요." else "차량을 먼저 등록해 주세요.",
                    style = MaterialTheme.typography.bodyLarge)
                if (session.isLocal) TextButton(onClick = { vm.go(Route.Vehicles) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("차량 등록") }
            }

            Spacer(Modifier.height(40.dp))
            Text(if (recording) "이번 운행" else "운행 거리", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Odometer(fmtKm(trip?.distanceM ?: 0L), color = if (paused) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(4.dp))
            val caption = when {
                trip == null -> "운행 시작을 누르면 거리가 한 칸씩 쌓입니다."
                paused -> "일시정지 중에는 위치를 모으지 않습니다."
                else -> "${fmtTime(trip!!.startedAt)} 출발" + (trip!!.odoStartKm?.let { " · 계기판 ${fmtOdo(it)} km부터" } ?: "")
            }
            Text(caption, style = MaterialTheme.typography.bodyMedium.merge(Tnum), color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!recording && vehicle != null) {
                Spacer(Modifier.height(4.dp))
                Text("계기판 ${fmtOdo(vehicle.odometerKm)} km", style = MaterialTheme.typography.bodyMedium.merge(Tnum),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Spacer(Modifier.height(24.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    consent.active == null -> AttentionBox("위치정보 동의가 필요합니다", "동의를 철회해서 지금은 운행을 기록할 수 없습니다.",
                        "동의하기") { vm.go(Route.Consent) }
                    !permOk -> AttentionBox("위치 권한이 꺼져 있습니다", "운행 거리를 재려면 위치 권한이 필요합니다.",
                        "권한 허용") { permLauncher.launch(locationPermissions()) }
                    !fineOk -> AttentionBox("정확한 위치가 꺼져 있습니다", "대략적인 위치로는 거리가 크게 틀릴 수 있습니다.",
                        "정확한 위치 켜기") { permLauncher.launch(locationPermissions()) }
                }
                if (permOk && !gpsOn) AttentionBox("휴대폰 위치(GPS)가 꺼져 있습니다", "빠른 설정에서 위치를 켜 주세요.", "앱 상태 점검") { vm.go(Route.Health) }
                if (!recording && unset > 0) AttentionBox("목적을 고르지 않은 운행 ${unset}건", "운전이 끝난 뒤 기록 탭에서 골라 주세요.",
                    "기록 보기") { vm.tab = Tab.RECORDS }
            }
            Spacer(Modifier.height(16.dp))
        }

        // ---- 아래: 큰 버튼 ----
        Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (!recording) {
                BigButton(
                    "운행 시작", {
                        val v = vehicle ?: return@BigButton
                        when {
                            consent.active == null -> vm.go(Route.Consent)
                            !hasLocationPermission(ctx) -> permLauncher.launch(locationPermissions())
                            else -> vm.launch { vm.repo.startTrip(v.id) }
                        }
                    },
                    enabled = vehicle != null, icon = Icons.Rounded.PlayArrow,
                )
            } else {
                BigButton("운행 종료", { vm.repo.stopTrip() }, container = c.stopFill, content = c.onStopFill, icon = Icons.Rounded.Stop)
                TextButton(
                    onClick = { if (paused) vm.repo.resumeTrip() else vm.repo.pauseTrip() },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) {
                    Icon(if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (paused) "다시 시작" else "일시정지", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }

    if (pickVehicle) VehiclePickerSheet(vm, onDismiss = { pickVehicle = false })
}

private fun gpsLabel(paused: Boolean, fix: kr.jwstudio.chagok.geo.GeoPoint?, now: Long): String = when {
    paused -> "수집 멈춤"
    fix == null || now - fix.timeMs > 20_000 -> "GPS 찾는 중"
    fix.accuracyM <= 20f -> "GPS 좋음"
    fix.accuracyM <= 50f -> "GPS 보통"
    else -> "GPS 약함"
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
                    Box(Modifier.weight(1f)) { PlateChip(v.plate, v.model, onClick = null) }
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

/** 목적 고르기 칩 4개 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PurposePicker(value: Purpose, onChange: (Purpose) -> Unit) {
    val c = LocalChagok.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(Purpose.BUSINESS, Purpose.COMMUTE, Purpose.PERSONAL, Purpose.UNSET).forEach { p ->
            val sel = value == p
            FilterChip(
                selected = sel, onClick = { onChange(p) },
                label = { Text(p.label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(vertical = 10.dp)) },
                leadingIcon = if (sel) ({ Icon(Icons.Rounded.Check, null, Modifier.size(18.dp)) }) else null,
                shape = CircleShape,
                colors = if (p == Purpose.UNSET) FilterChipDefaults.filterChipColors(
                    selectedContainerColor = c.yellow, selectedLabelColor = Palette.OnYellow, selectedLeadingIconColor = Palette.OnYellow,
                ) else FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary, selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true, selected = sel,
                    borderColor = if (p == Purpose.UNSET) c.yellow else MaterialTheme.colorScheme.outline,
                ),
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
    }
}

/** 계기판 전/후 입력 */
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
            Modifier.fillMaxWidth().imePadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("운행을 마쳤어요", style = MaterialTheme.typography.headlineSmall)
            Row(verticalAlignment = Alignment.Bottom) {
                Text("${fmtKm(t.distanceM)} km", style = MaterialTheme.typography.headlineLarge.merge(Tnum))
                Spacer(Modifier.width(12.dp))
                Text("${fmtTime(t.startedAt)}–${fmtTime(t.endedAt ?: t.startedAt)} · ${fmtDuration((t.endedAt ?: t.startedAt) - t.startedAt - t.pausedMs)}",
                    style = MaterialTheme.typography.bodyMedium.merge(Tnum), color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp))
            }
            Text(routeLine(t), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3, overflow = TextOverflow.Ellipsis)
            Text("운행 목적", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
            PurposePicker(purpose) { purpose = it }
            OutlinedTextField(memo, { memo = it.take(200) }, label = { Text("방문처·메모 (선택)") },
                modifier = Modifier.fillMaxWidth(), maxLines = 3)
            Text("계기판 확인", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
            OdoFields(odoStart, { odoStart = it }, odoEnd, { odoEnd = it }, t.distanceM)
            BigButton("저장", {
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
