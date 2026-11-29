package kr.jwstudio.chagok.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kr.jwstudio.chagok.BuildConfig
import kr.jwstudio.chagok.R
import kr.jwstudio.chagok.data.Graph
import kr.jwstudio.chagok.data.NoticeItem
import kr.jwstudio.chagok.data.Repository
import kr.jwstudio.chagok.data.VehicleEntity

/** 하위 화면 공통 틀 */
@Composable
private fun SubPage(title: String, vm: AppViewModel, bottom: (@Composable () -> Unit)? = null, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        SubTopBar(title, { vm.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            content()
            Spacer(Modifier.height(24.dp))
        }
        if (bottom != null) Box(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) { bottom() }
    }
}

// ---------- 앱 상태 점검 ----------
data class Health(val fine: Boolean, val coarse: Boolean, val gps: Boolean, val notif: Boolean, val battery: Boolean) {
    val problems get() = listOf(fine, gps, notif, battery).count { !it }
}

fun readHealth(ctx: Context): Health {
    val pm = ctx.getSystemService(PowerManager::class.java)
    return Health(
        fine = hasFineLocation(ctx), coarse = hasLocationPermission(ctx), gps = locationEnabled(ctx),
        notif = NotificationManagerCompat.from(ctx).areNotificationsEnabled(),
        battery = pm?.isIgnoringBatteryOptimizations(ctx.packageName) == true,
    )
}

@Composable
fun SettingsScreen(vm: AppViewModel) {
    val ctx = LocalContext.current
    val session by vm.session.collectAsStateWithLifecycle()
    val consent by vm.consent.collectAsStateWithLifecycle()
    val vehicles by vm.vehicles.collectAsStateWithLifecycle()
    var health by remember { mutableStateOf(readHealth(ctx)) }
    LifecycleResumeEffect(Unit) { health = readHealth(ctx); onPauseOrDispose { } }
    var confirmReset by remember { mutableStateOf(false) }
    var devOpen by rememberSaveable { mutableStateOf(false) }
    val active by vm.activeTrip.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())) {
        ScreenTitle("설정", Modifier.padding(horizontal = 20.dp, vertical = 12.dp))

        SectionTitle("내 정보")
        Panel {
            InfoRow("이름", session.userName.ifBlank { "—" })
            PanelDivider()
            if (session.isServer) {
                InfoRow("이메일", session.userEmail.ifBlank { "—" })
                PanelDivider()
                InfoRow("회사", listOf(session.companyName, session.department).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "—" })
            } else {
                InfoRow("사용 방식", "혼자 쓰기 · 이 폰에만 저장")
            }
        }

        SectionTitle("내 위치정보")
        Panel {
            NavRow(Icons.Rounded.Visibility, "관리자가 볼 수 있는 것",
                if (session.isServer) "무엇이 보이고 무엇이 안 보이는지" else "혼자 쓰기: 관리자 없음") { vm.go(Route.Transparency) }
            PanelDivider()
            NavRow(Icons.Rounded.Shield, "위치정보 동의 내역",
                consent.active?.let { "동의함 · ${fmtDateLong(it.agreedAt)}" } ?: "동의 안 함 (기록할 수 없음)",
                badge = if (consent.active == null) "!" else null) { vm.go(Route.Consents) }
            if (session.isServer) {
                PanelDivider()
                NavRow(Icons.Rounded.NotificationsActive, "관리자 열람 알림", "관리자가 내 운행 경로를 열어 본 기록") { vm.go(Route.Notices) }
            }
        }

        SectionTitle("차량과 기록")
        Panel {
            NavRow(Icons.Rounded.DirectionsCar, "차량", "${vehicles.size}대" + if (session.isServer) " · 관리자가 배정" else "") { vm.go(Route.Vehicles) }
            PanelDivider()
            NavRow(Icons.Rounded.HealthAndSafety, "앱 상태 점검",
                if (health.problems == 0) "기록에 필요한 설정이 모두 켜져 있습니다" else "확인할 것 ${health.problems}개",
                badge = if (health.problems > 0) health.problems.toString() else null) { vm.go(Route.Health) }
        }

        // 개발용(서버 주소)은 숨김: 버전 줄을 길게 누르면 열린다. 이미 개발 서버를 쓰는 회사 모드면 보인다.
        if (devOpen || (session.isServer && session.serverUrl.contains("10.0.2.2"))) {
            SectionTitle("개발용")
            Panel {
                NavRow(Icons.Rounded.Dns, "서버 주소", session.serverUrl) { vm.go(Route.Server) }
            }
        }

        // '정보' 제목을 길게 누르면 개발용 항목이 열린다
        Box(Modifier.pointerLongPress { devOpen = !devOpen }) { SectionTitle("정보") }
        Panel {
            NavRow(Icons.Rounded.Description, "오픈소스 라이선스", "${stringResource(R.string.app_name)} ${BuildConfig.VERSION_NAME}") { vm.go(Route.Licenses) }
        }

        Spacer(Modifier.height(24.dp))
        TextButton(
            onClick = { confirmReset = true }, enabled = active == null,
            modifier = Modifier.padding(horizontal = 12.dp).heightIn(min = 48.dp),
        ) {
            Text(if (session.isServer) "로그아웃하고 이 폰의 기록 지우기" else "처음부터 다시 (이 폰의 기록 모두 지우기)",
                color = if (active == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelLarge)
        }
        if (active != null) Text("운행 중에는 할 수 없습니다.", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 24.dp))
        Spacer(Modifier.height(120.dp)) // 떠 있는 내비 자리
    }

    if (confirmReset) AlertDialog(
        onDismissRequest = { confirmReset = false },
        title = { Text("이 폰의 기록을 지울까요?") },
        text = {
            Text(if (session.isServer) "서버에 보내지 못한 운행은 사라집니다. 이미 보낸 기록은 회사 서버에 남습니다."
                 else "이 폰에만 있던 운행 기록과 차량이 모두 지워지고 되돌릴 수 없습니다.")
        },
        confirmButton = {
            TextButton(onClick = {
                confirmReset = false
                vm.launch { vm.repo.logoutAndClear(); vm.resetNavigation() }
            }) {
                Text("지우기", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("취소") } },
    )
}

// ---------- 관리자가 볼 수 있는 것 ----------
@Composable
private fun SeeRow(ok: Boolean, title: String, body: String? = null) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
        Box(
            Modifier.size(24.dp).clip(CircleShape)
                .background(if (ok) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(if (ok) Icons.Rounded.Check else Icons.Rounded.Close, null, Modifier.size(16.dp),
                tint = if (ok) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (body != null) Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun TransparencyScreen(vm: AppViewModel) {
    val session by vm.session.collectAsStateWithLifecycle()
    SubPage("관리자가 볼 수 있는 것", vm) {
        if (!session.isServer) {
            Text("혼자 쓰기 모드에는 관리자가 없습니다. 기록은 이 폰에만 있고 어디로도 보내지 않습니다.",
                style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(20.dp))
        } else {
            Text("${session.companyName.ifBlank { "회사" }} 관리자 화면에 무엇이 나오는지 그대로 적었습니다.",
                style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
        }
        SectionTitle(if (session.isServer) "관리자에게 보이는 것" else "앱이 저장하는 것")
        Panel {
            SeeRow(true, "운행 날짜와 시작·종료 시각")
            PanelDivider()
            SeeRow(true, "운행 거리와 계기판 값")
            PanelDivider()
            SeeRow(true, "출발·도착 주소")
            PanelDivider()
            SeeRow(true, "운행 목적과 메모", "고른 목적(일반 업무·출퇴근·비업무)과 직접 쓴 메모")
            PanelDivider()
            SeeRow(true, "운행 경로 지도", if (session.isServer) "관리자가 경로를 열 때마다 '관리자 열람 알림'에 남고 나에게 알려집니다." else null)
        }
        SectionTitle("보이지 않는 것")
        Panel {
            SeeRow(false, "운행 전·후의 위치", "'운행 시작' 전과 '운행 종료' 뒤에는 위치를 모으지 않습니다.")
            PanelDivider()
            SeeRow(false, "일시정지 중의 위치", "일시정지하면 위치를 아예 모으지 않습니다.")
            PanelDivider()
            SeeRow(false, "지금 어디 있는지(실시간 위치)", "관리자용 실시간 위치 화면은 없습니다.")
            PanelDivider()
            SeeRow(false, "폰의 다른 정보", "연락처·사진·통화·다른 앱 사용 기록은 읽지 않습니다.")
        }
    }
}

// ---------- 동의 내역 / 철회 ----------
@Composable
fun ConsentsScreen(vm: AppViewModel) {
    val consent by vm.consent.collectAsStateWithLifecycle()
    val session by vm.session.collectAsStateWithLifecycle()
    val active by vm.activeTrip.collectAsStateWithLifecycle()
    var confirm by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    SubPage("위치정보 동의 내역", vm, bottom = {
        if (consent.active != null) {
            OutlinedButton(
                onClick = { confirm = true }, enabled = active == null && !busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = RoundedCornerShape(30.dp),
            ) { Text(if (busy) "처리하는 중…" else "동의 철회", color = if (active == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant) }
        } else {
            BigButton("다시 동의하기", { vm.go(Route.Consent) })
        }
    }) {
        if (active != null) Text("운행 중에는 철회할 수 없습니다. 먼저 운행을 종료해 주세요.", style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
        if (consent.all.isEmpty()) Text("동의 기록이 없습니다.", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(20.dp))
        consent.all.forEach { c ->
            Spacer(Modifier.height(12.dp))
            Panel {
                InfoRow("항목", if (session.isServer) "위치정보 수집·이용 및 회사 제공" else "위치정보 수집·이용")
                PanelDivider()
                InfoRow("약관 버전", c.termsVersion, numeric = true)
                PanelDivider()
                InfoRow("동의 일시", fmtDateTime(c.agreedAt), numeric = true)
                PanelDivider()
                InfoRow("상태", c.withdrawnAt?.let { "철회함 · ${fmtDateTime(it)}" } ?: "유효",
                    valueColor = if (c.withdrawnAt == null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                if (session.isServer) {
                    PanelDivider()
                    InfoRow("서버 기록", if (c.serverRecorded) "완료" else "대기 (연결되면 보냅니다)")
                }
            }
        }
        Text("철회하면 그때부터 위치를 모으지도 보내지도 않습니다. 이미 만든 운행기록부 자료의 보관은 회사의 보관 기준을 따릅니다.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp))
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("위치정보 동의를 철회할까요?") },
        text = { Text("철회하면 운행을 기록할 수 없습니다. 언제든 다시 동의할 수 있습니다.") },
        confirmButton = {
            TextButton(onClick = {
                confirm = false; busy = true
                vm.launch(onError = { vm.say(it); busy = false }) {
                    vm.repo.withdrawLocation(); busy = false; vm.say("동의를 철회했어요")
                }
            }) { Text("철회", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("취소") } },
    )
}

// ---------- 관리자 열람 알림 ----------
@Composable
fun NoticesScreen(vm: AppViewModel) {
    var items by remember { mutableStateOf<List<NoticeItem>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    LaunchedEffect(reload) {
        error = null
        try {
            val list = vm.repo.notifications()
            items = list
            runCatching { vm.repo.markRead(list.filter { it.readAt == null }.map { it.id }) }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            error = vm.errorText(e)
        }
    }
    SubPage("관리자 열람 알림", vm) {
        Text("관리자가 내 운행 경로를 열어 보면 여기에 남습니다(위치정보법에 따른 제공 사실 통보).",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
        when {
            error != null -> Column(Modifier.padding(20.dp)) {
                Text(error!!, style = MaterialTheme.typography.bodyLarge)
                TextButton(onClick = { reload++ }, modifier = Modifier.heightIn(min = 48.dp)) { Text("다시 불러오기") }
            }
            items == null -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            items!!.isEmpty() -> Text("아직 관리자가 경로를 열어 본 기록이 없습니다.", style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(20.dp))
            else -> Panel {
                items!!.forEachIndexed { i, n ->
                    if (i > 0) PanelDivider()
                    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
                        Box(Modifier.padding(top = 7.dp).size(8.dp).clip(CircleShape)
                            .background(if (n.readAt == null) LocalChagok.current.accent else MaterialTheme.colorScheme.outlineVariant))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(n.message, style = MaterialTheme.typography.bodyLarge)
                            n.createdAt?.let { Text(fmtDateTime(it), style = MaterialTheme.typography.bodySmall.merge(Tnum),
                                color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    }
                }
            }
        }
    }
}

// ---------- 앱 상태 점검 ----------
@Composable
private fun HealthRow(ok: Boolean, warnOnly: Boolean = false, title: String, okText: String, badText: String, action: String?, onAction: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.Top) {
        Box(Modifier.padding(top = 2.dp)) {
            Icon(
                if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                contentDescription = if (ok) "정상" else if (warnOnly) "확인 권장" else "문제",
                tint = if (ok) MaterialTheme.colorScheme.onSurface else if (warnOnly) Palette.Orange else MaterialTheme.colorScheme.error,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(if (ok) okText else badText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!ok && action != null) {
                TextButton(onClick = onAction, modifier = Modifier.heightIn(min = 48.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 0.dp)) {
                    Text(action, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

private fun openAppSettings(ctx: Context) {
    ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

@Composable
fun HealthScreen(vm: AppViewModel) {
    val ctx = LocalContext.current
    val session by vm.session.collectAsStateWithLifecycle()
    val unsynced by vm.unsynced.collectAsStateWithLifecycle()
    var h by remember { mutableStateOf(readHealth(ctx)) }
    LifecycleResumeEffect(Unit) { h = readHealth(ctx); onPauseOrDispose { } }
    var asked by remember { mutableStateOf(false) }
    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { h = readHealth(ctx); asked = true }
    val notif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { h = readHealth(ctx) }

    SubPage("앱 상태 점검", vm) {
        Text(if (h.problems == 0) "기록에 필요한 설정이 모두 켜져 있어요." else "기록이 빠지지 않으려면 아래 항목에 모두 체크(✓)가 떠야 해요. 느낌표가 있는 항목을 눌러 켜 주세요.",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
        Panel {
            HealthRow(h.fine, title = "정확한 위치 권한", okText = "허용됨 (앱 사용 중에만)",
                badText = if (h.coarse) "대략적인 위치만 허용돼 거리가 틀릴 수 있습니다." else "허용되지 않아 운행을 기록할 수 없습니다.",
                action = if (asked) "앱 설정 열기" else "권한 허용") {
                if (asked) openAppSettings(ctx) else perm.launch(locationPermissions())
            }
            PanelDivider()
            HealthRow(h.gps, title = "휴대폰 위치(GPS)", okText = "켜져 있음", badText = "꺼져 있습니다.", action = "위치 설정 열기") {
                ctx.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            PanelDivider()
            HealthRow(h.notif, warnOnly = true, title = "알림", okText = "기록 중 알림이 보입니다",
                badText = "꺼져 있으면 기록 중인지 알림창에서 볼 수 없습니다.", action = "알림 켜기") {
                if (Build.VERSION.SDK_INT >= 33 && !asked) { asked = true; notif.launch(android.Manifest.permission.POST_NOTIFICATIONS) }
                else ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            PanelDivider()
            HealthRow(h.battery, warnOnly = true, title = "배터리 최적화 제외", okText = "제외됨 · 화면이 꺼져도 기록이 덜 끊깁니다",
                badText = "최적화 대상이면 화면이 꺼진 뒤 기록이 끊길 수 있습니다. 목록에서 이 앱을 '제한 없음'으로 바꿔 주세요. 삼성 폰은 '절전 예외 앱'에도 넣어 주세요.",
                action = "배터리 설정 열기") {
                runCatching {
                    ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }.onFailure { openAppSettings(ctx) }
            }
            if (session.isServer) {
                PanelDivider()
                HealthRow(unsynced == 0, warnOnly = true, title = "서버 전송", okText = "모두 보냈습니다",
                    badText = "보내지 못한 운행 ${unsynced}건. 인터넷이 연결되면 자동으로 보냅니다.", action = "지금 보내기") {
                    vm.repo.enqueueSync(); vm.say("전송을 시작했어요")
                }
            }
        }
    }
}

// ---------- 서버 주소 ----------
@Composable
fun ServerScreen(vm: AppViewModel) {
    val session by vm.session.collectAsStateWithLifecycle()
    var url by remember { mutableStateOf(session.serverUrl) }
    var result by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    SubPage("서버 주소", vm, bottom = {
        BigButton("저장", {
            Graph.prefs.update { copy(serverUrl = Repository.normalizeUrl(url)) }
            vm.say("서버 주소를 바꿨어요"); vm.back()
        }, enabled = url.isNotBlank() && Repository.normalizeUrl(url) != session.serverUrl)
    }) {
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("개발·시험용 설정입니다. 에뮬레이터에서 PC의 개발 서버는 http://10.0.2.2:8787 입니다.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(url, { url = it.trim(); result = null }, label = { Text("서버 주소") }, singleLine = true,
                modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    busy = true; result = null
                    scope.launch {
                        result = ping(Repository.normalizeUrl(url)); busy = false
                    }
                }, enabled = !busy && url.isNotBlank(), modifier = Modifier.heightIn(min = 48.dp), shape = RoundedCornerShape(24.dp)) {
                    Text(if (busy) "확인 중…" else "연결 확인")
                }
                TextButton(onClick = { url = BuildConfig.DEFAULT_SERVER; result = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text("기본값") }
            }
            result?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
        }
    }
}

/** /api/me 에 토큰 없이 요청: 401이 오면 서버가 살아 있다는 뜻 */
private suspend fun ping(base: String): String = withContext(Dispatchers.IO) {
    try {
        val c = java.net.URL("$base/api/me").openConnection() as java.net.HttpURLConnection
        c.connectTimeout = 6_000; c.readTimeout = 6_000
        val code = c.responseCode
        c.disconnect()
        if (code in 200..499) "연결됨 (응답 $code)" else "서버가 응답했지만 오류입니다 ($code)"
    } catch (e: Exception) {
        "연결 안 됨: ${e.javaClass.simpleName}"
    }
}

// ---------- 차량 ----------
@Composable
fun VehiclesScreen(vm: AppViewModel) {
    val session by vm.session.collectAsStateWithLifecycle()
    val vehicles by vm.vehicles.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<VehicleEntity?>(null) }
    var adding by remember { mutableStateOf(false) }
    SubPage("차량", vm, bottom = if (session.isLocal) ({
        BigButton("차량 추가", { adding = true }, icon = Icons.Rounded.Add)
    }) else null) {
        if (session.isServer) Text("차량은 회사 관리자가 등록하고 배정합니다. 계기판 값은 운행을 저장할 때 이어집니다.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
        if (vehicles.isEmpty()) Text("등록된 차량이 없습니다.", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(20.dp))
        if (vehicles.isNotEmpty()) Panel {
            vehicles.forEachIndexed { i, v ->
                if (i > 0) PanelDivider()
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 40.dp)) {
                            PlateChip(v.plate)
                            Spacer(Modifier.width(10.dp))
                            Text(v.model, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                        }
                        Text("${if (v.ownership == "personal") "개인" else "법인"} 차량 · 계기판 ${fmtOdo(v.odometerKm)} km",
                            style = MaterialTheme.typography.bodyMedium.merge(Tnum), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (session.isLocal) IconButton(onClick = { editing = v }) { Icon(Icons.Rounded.Edit, "${v.plate} 고치기") }
                }
            }
        }
    }
    if (adding || editing != null) VehicleDialog(editing, onDismiss = { adding = false; editing = null }) { plate, model, own, odo ->
        val e = editing
        vm.launch {
            if (e == null) {
                val nv = vm.repo.addVehicle(plate, model, own, odo)
                if (vm.session.value.selectedVehicleId == null) vm.repo.selectVehicle(nv.id)
            } else vm.repo.updateVehicle(e.copy(plate = plate.trim(), model = model.trim(), ownership = own, odometerKm = odo))
        }
        adding = false; editing = null
    }
}

@Composable
private fun VehicleDialog(v: VehicleEntity?, onDismiss: () -> Unit, onSave: (String, String, String, Double) -> Unit) {
    var plate by remember { mutableStateOf(v?.plate ?: "") }
    var model by remember { mutableStateOf(v?.model ?: "") }
    var own by remember { mutableStateOf(v?.ownership ?: "personal") }
    var odo by remember { mutableStateOf(v?.odometerKm?.let { fmtPlain(it) } ?: "") }
    val ok = plate.isNotBlank() && odo.toDoubleOrNull() != null
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (v == null) "차량 추가" else "차량 고치기") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                VehicleFields(plate, { plate = it }, model, { model = it }, own, { own = it }, odo, { odo = it })
            }
        },
        confirmButton = { TextButton(onClick = { onSave(plate, model, own, odo.toDouble()) }, enabled = ok) { Text("저장") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소") } },
    )
}

// ---------- 라이선스 ----------
@Composable
fun LicensesScreen(vm: AppViewModel) {
    val ctx = LocalContext.current
    val ofl = remember { runCatching { ctx.assets.open("licenses/Pretendard-OFL.txt").bufferedReader().readText() }.getOrDefault("") }
    SubPage("오픈소스 라이선스", vm) {
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            LicenseBlock("지도 데이터", "© OpenStreetMap 기여자. Open Database License(ODbL)로 제공됩니다. openstreetmap.org/copyright")
            LicenseBlock("osmdroid", "Apache License 2.0")
            LicenseBlock("AndroidX, Jetpack Compose, Material 3, Room, WorkManager", "Apache License 2.0")
            LicenseBlock("Google Play services Location", "Android Software Development Kit License")
            LicenseBlock("Pretendard 글꼴", "SIL Open Font License 1.1 · Copyright (c) 2021, Kil Hyung-jin")
            if (ofl.isNotBlank()) Text(ofl, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun LicenseBlock(title: String, body: String) {
    Column {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
