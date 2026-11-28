package kr.jwstudio.chagok.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.North
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.TurnRight
import androidx.compose.material3.IconButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kr.jwstudio.chagok.BuildConfig
import kr.jwstudio.chagok.R
import kr.jwstudio.chagok.data.Repository

private enum class StartStep { WELCOME, JOIN, LOGIN, LOCAL }

@Composable
fun StartFlow(vm: AppViewModel) {
    var step by rememberSaveable { mutableStateOf(StartStep.WELCOME) }
    BackHandler(enabled = step != StartStep.WELCOME) { step = StartStep.WELCOME }
    when (step) {
        StartStep.WELCOME -> WelcomeScreen(vm, onJoin = { step = StartStep.JOIN }, onLogin = { step = StartStep.LOGIN }, onLocal = { step = StartStep.LOCAL })
        StartStep.JOIN -> AuthScreen(vm, join = true, onBack = { step = StartStep.WELCOME })
        StartStep.LOGIN -> AuthScreen(vm, join = false, onBack = { step = StartStep.WELCOME })
        StartStep.LOCAL -> LocalSetupScreen(vm, onBack = { step = StartStep.WELCOME })
    }
}

@Composable
private fun WelcomeScreen(vm: AppViewModel, onJoin: () -> Unit, onLogin: () -> Unit, onLocal: () -> Unit) {
    val session by vm.session.collectAsStateWithLifecycle()
    var editUrl by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        // 선택지는 엄지가 닿는 아래쪽에. 글꼴이 커져 넘치면 스크롤
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f)) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight).padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(48.dp))
            Wordmark(large = true)
            Spacer(Modifier.height(14.dp))
            Text("업무용 차량 운행을 버튼 한 번으로 기록하고, 국세청 운행기록부로 남깁니다.",
                style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(36.dp))
            Spacer(Modifier.weight(1f))
            Text("어디로 갈까요?", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SignChoice(true, Icons.Rounded.North, "초대 코드로 가입", "회사에서 받은 6자리 코드", onJoin)
                SignChoice(false, Icons.Rounded.NorthEast, "이미 가입했어요", "이메일로 로그인", onLogin)
                SignChoice(false, Icons.Rounded.TurnRight, "서버 없이 혼자 쓰기", "개인사업자 · 이 폰에만 저장", onLocal)
            }
            Spacer(Modifier.height(16.dp))
        }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp).clip(RoundedCornerShape(10.dp))
                .clickable(role = Role.Button) { editUrl = true }.heightIn(min = 48.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
        ) {
            Text("서버 ${session.serverUrl} · 바꾸기", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
        }
    }
    if (editUrl) ServerUrlDialog(session.serverUrl, onDismiss = { editUrl = false }) { url ->
        kr.jwstudio.chagok.data.Graph.prefs.update { copy(serverUrl = Repository.normalizeUrl(url)) }
        editUrl = false
    }
}

/** 방향표지 모양 선택지: 이름 왼쪽, 큰 방향 화살표 오른쪽 */
@Composable
private fun SignChoice(filled: Boolean, arrow: ImageVector, title: String, sub: String, onClick: () -> Unit) {
    val ink = if (filled) androidx.compose.ui.graphics.Color.White else MaterialTheme.colorScheme.primary
    SignPanel(Modifier.fillMaxWidth(), filled = filled, onClick = onClick,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold), color = ink)
                Text(sub, style = MaterialTheme.typography.bodyMedium, color = if (filled) ink else MaterialTheme.colorScheme.onSurface)
            }
            Spacer(Modifier.width(12.dp))
            Icon(arrow, null, tint = ink, modifier = Modifier.size(40.dp))
        }
    }
}

@Composable
fun ServerUrlDialog(current: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var url by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("서버 주소 (개발용)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("에뮬레이터에서 PC의 개발 서버는 http://10.0.2.2:8787 입니다.", style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(url, { url = it.trim() }, singleLine = true, label = { Text("주소") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { TextButton(onClick = { onSave(url) }, enabled = url.isNotBlank()) { Text("저장") } },
        dismissButton = {
            Row {
                TextButton(onClick = { url = BuildConfig.DEFAULT_SERVER }) { Text("기본값") }
                TextButton(onClick = onDismiss) { Text("취소") }
            }
        },
    )
}

@Composable
private fun FormScaffold(title: String, onBack: () -> Unit, bottom: @Composable () -> Unit, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        SubTopBar(title, onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) { content(); Spacer(Modifier.height(8.dp)) }
        Box(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) { bottom() }
    }
}

@Composable
private fun ErrorLine(text: String?) {
    if (text != null) Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
}

@Composable
private fun AuthScreen(vm: AppViewModel, join: Boolean, onBack: () -> Unit) {
    val session by vm.session.collectAsStateWithLifecycle()
    var code by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var pw by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    var editUrl by remember { mutableStateOf(false) }
    val valid = if (join) code.length == 6 && name.isNotBlank() && email.contains('@') && pw.length >= 8
                else email.contains('@') && pw.isNotEmpty()

    fun submit() {
        if (!valid || busy) return
        busy = true; err = null
        vm.launch(onError = { err = it; busy = false }) {
            if (join) vm.repo.join(session.serverUrl, code, name, email, pw)
            else vm.repo.deviceLogin(session.serverUrl, email, pw)
        }
    }

    FormScaffold(
        title = if (join) "초대 코드로 가입" else "로그인",
        onBack = onBack,
        bottom = {
            BigButton(if (busy) "확인하는 중…" else if (join) "가입하기" else "로그인", { submit() }, enabled = valid && !busy)
        },
    ) {
        if (join) {
            OutlinedTextField(code, { code = it.uppercase().filter { c -> c.isLetterOrDigit() }.take(6) },
                label = { Text("초대 코드 6자리") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                textStyle = MaterialTheme.typography.titleLarge.merge(Tnum),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Next))
            OutlinedTextField(name, { name = it }, label = { Text("이름") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next))
        }
        OutlinedTextField(email, { email = it.trim() }, label = { Text("이메일") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next))
        OutlinedTextField(pw, { pw = it }, label = { Text(if (join) "비밀번호 (8자 이상)" else "비밀번호") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done))
        ErrorLine(err)
        Text(
            if (join) "가입하면 이 폰에 계정이 묶입니다. 폰을 바꾸면 새 폰에서 로그인하면 됩니다."
            else "다른 폰에서 쓰던 계정이면, 여기서 로그인할 때 이전 폰의 로그인은 끊깁니다.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button) { editUrl = true }.heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("서버 ${session.serverUrl} · 바꾸기", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (busy) CircularProgressIndicator(Modifier.size(24.dp))
    }
    if (editUrl) ServerUrlDialog(session.serverUrl, onDismiss = { editUrl = false }) { url ->
        kr.jwstudio.chagok.data.Graph.prefs.update { copy(serverUrl = Repository.normalizeUrl(url)) }
        editUrl = false
    }
}

@Composable
fun OwnershipPicker(value: String, onChange: (String) -> Unit) {
    val opts = listOf("corporate" to "법인 차량", "personal" to "개인 차량")
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        opts.forEachIndexed { i, (code, label) ->
            SegmentedButton(
                selected = value == code, onClick = { onChange(code) },
                shape = SegmentedButtonDefaults.itemShape(i, opts.size),
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(label, maxLines = 1) }
        }
    }
}

/** 차량 번호 + 차종 + 소유 + 계기판 입력 묶음 (혼자 쓰기 시작, 차량 추가에서 같이 씀) */
@Composable
fun VehicleFields(
    plate: String, onPlate: (String) -> Unit,
    model: String, onModel: (String) -> Unit,
    ownership: String, onOwnership: (String) -> Unit,
    odo: String, onOdo: (String) -> Unit,
) {
    OutlinedTextField(plate, onPlate, label = { Text("차량 번호 (예: 12가 3456)") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
        textStyle = MaterialTheme.typography.bodyLarge.merge(Tnum))
    OutlinedTextField(model, onModel, label = { Text("차종 (예: 쏘나타)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    OwnershipPicker(ownership, onOwnership)
    OutlinedTextField(odo, { s -> onOdo(s.filter { it.isDigit() || it == '.' }.take(9)) },
        label = { Text("지금 계기판 누적 거리 (km)") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
        textStyle = MaterialTheme.typography.bodyLarge.merge(Tnum),
        supportingText = { Text("운행기록부의 '주행 전 계기판 거리'가 여기서 이어집니다.") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
}

/** 혼자 쓰기 설정: 한 화면에 하나씩 묻는다 (이름 → 차량 → 계기판 → 완료) */
@Composable
private fun LocalSetupScreen(vm: AppViewModel, onBack: () -> Unit) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    var forward by remember { mutableStateOf(true) }
    var name by rememberSaveable { mutableStateOf("") }
    var plate by rememberSaveable { mutableStateOf("") }
    var model by rememberSaveable { mutableStateOf("") }
    var own by rememberSaveable { mutableStateOf("personal") }
    var odo by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    val still = reduceMotion()
    val total = 4
    fun go(to: Int) { forward = to > step; if (to == 2 || to == 3) keyboard?.hide(); step = to }
    BackHandler(enabled = step > 0) { go(step - 1) }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(end = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (step == 0) onBack() else go(step - 1) }) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "뒤로")
            }
            StepProgress(step, total, Modifier.weight(1f))
            Spacer(Modifier.width(12.dp))
            Text("${step + 1}/$total", style = MaterialTheme.typography.labelLarge.merge(Tnum), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        AnimatedContent(
            targetState = step,
            transitionSpec = {
                if (still) fadeIn(tween(120)) togetherWith fadeOut(tween(90))
                else {
                    val dir = if (forward) 1 else -1
                    (slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { it / 5 * dir } + fadeIn(tween(200))) togetherWith
                        (slideOutHorizontally(tween(200, easing = FastOutSlowInEasing)) { -it / 6 * dir } + fadeOut(tween(140)))
                }
            },
            modifier = Modifier.weight(1f), label = "setupStep",
        ) { s ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
                Spacer(Modifier.height(16.dp))
                when (s) {
                    0 -> {
                        StepTitle("운행기록부에 들어갈\n이름을 알려 주세요", "국세청 서식의 '사용자' 칸에 들어갑니다. 나중에 바꿀 수 있어요.")
                        val fr = remember { FocusRequester() }
                        OutlinedTextField(name, { name = it.take(30) }, singleLine = true, placeholder = { Text("예: 박서준") },
                            textStyle = MaterialTheme.typography.headlineSmall, shape = RoundedCornerShape(14.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onNext = { go(1) }),
                            modifier = Modifier.fillMaxWidth().focusRequester(fr))
                        LaunchedEffect(Unit) { runCatching { fr.requestFocus() } }
                    }
                    1 -> {
                        StepTitle("어떤 차를 운행하나요?", "번호판에 적힌 그대로 넣어 주세요.")
                        LicensePlate(plate, own == "corporate", Modifier.fillMaxWidth(), large = true, placeholder = "12가 3456")
                        Spacer(Modifier.height(20.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedTextField(plate, { plate = it.take(12) }, label = { Text("차량 번호") }, singleLine = true,
                                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp),
                                textStyle = MaterialTheme.typography.titleLarge.merge(Tnum),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next))
                            OutlinedTextField(model, { model = it.take(30) }, label = { Text("차종 (예: 쏘나타)") }, singleLine = true,
                                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { keyboard?.hide() }))
                            OwnershipPicker(own) { own = it }
                        }
                    }
                    2 -> {
                        StepTitle("지금 계기판\n누적거리는요?", "운행기록부의 '주행 전 계기판 거리'가 여기서 이어집니다.")
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            OdometerDrum(odo.toDoubleOrNull() ?: 0.0, intDigits = 6, decimals = 1, cellHeight = 60.dp)
                            Spacer(Modifier.height(8.dp))
                            Text(if (odo.isBlank()) "아래 숫자를 눌러 넣어 주세요" else "$odo km",
                                style = MaterialTheme.typography.bodyMedium.merge(Tnum), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.height(20.dp))
                        OdoKeypad(odo) { odo = it }
                    }
                    else -> {
                        StepTitle("준비됐어요", "기록은 이 폰에만 저장되고 어디에도 보내지 않습니다. 앱을 지우면 기록도 지워집니다.")
                        SignPanel(Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                LicensePlate(plate, own == "corporate")
                                Spacer(Modifier.width(12.dp))
                                Text(model.ifBlank { if (own == "corporate") "법인 차량" else "개인 차량" }, style = MaterialTheme.typography.titleMedium,
                                    color = androidx.compose.ui.graphics.Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Spacer(Modifier.height(12.dp))
                            SignLine("운전자", name.ifBlank { "—" }, "")
                            SignLine("계기판", fmtOdo(odo.toDoubleOrNull()), "km")
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
        Box(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            when (step) {
                0 -> MorphButton(if (name.isBlank()) "건너뛰기" else "다음", { go(1) })
                1 -> MorphButton("다음", { go(2) }, enabled = plate.isNotBlank())
                2 -> MorphButton("다음", { go(3) }, enabled = odo.toDoubleOrNull() != null)
                else -> MorphButton(if (busy) "준비하는 중…" else "시작하기", {
                    busy = true
                    vm.launch(onError = { vm.say(it); busy = false }) { vm.repo.startLocal(name, plate, model, own, odo.toDouble()) }
                }, enabled = !busy && plate.isNotBlank() && odo.toDoubleOrNull() != null,
                    haptic = androidx.compose.ui.hapticfeedback.HapticFeedbackType.Confirm)
            }
        }
    }
}

@Composable
private fun StepTitle(title: String, sub: String) {
    Text(title, style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
    Spacer(Modifier.height(8.dp))
    Text(sub, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(24.dp))
}

/** 단계 진행 표시: 칸 n개, 지난 칸·지금 칸은 초록 */
@Composable
private fun StepProgress(step: Int, total: Int, modifier: Modifier = Modifier) {
    Row(modifier.semantics(mergeDescendants = true) { contentDescription = "${total}단계 중 ${step + 1}단계" },
        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(total) { i ->
            val col by androidx.compose.animation.animateColorAsState(
                if (i <= step) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant, tween(220), label = "seg")
            Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(col))
        }
    }
}

/** 계기판 입력용 숫자 키패드 (정수 6자리 + 소수 1자리) */
@Composable
private fun OdoKeypad(value: String, onChange: (String) -> Unit) {
    val buzz = rememberHaptic()
    fun press(k: String) {
        buzz(androidx.compose.ui.hapticfeedback.HapticFeedbackType.SegmentFrequentTick)
        val v = when (k) {
            "del" -> value.dropLast(1)
            "." -> if (value.contains('.')) value else (value.ifEmpty { "0" } + ".")
            else -> {
                val dot = value.indexOf('.')
                when {
                    dot >= 0 && value.length - dot > 1 -> value            // 소수 1자리까지
                    dot < 0 && value.length >= 6 -> value                 // 정수 6자리까지
                    value == "0" -> k
                    else -> value + k
                }
            }
        }
        onChange(v)
    }
    val keys = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf(".", "0", "del"))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        keys.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { k ->
                    val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    val pressed by src.collectIsPressedAsState()
                    val bg by androidx.compose.animation.animateColorAsState(
                        if (pressed) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                        tween(if (pressed) 60 else 180), label = "key")
                    Box(
                        Modifier.weight(1f).heightIn(min = 56.dp).clip(RoundedCornerShape(16.dp)).background(bg)
                            .clickable(interactionSource = src, indication = null, role = Role.Button) { press(k) }
                            .semantics { contentDescription = when (k) { "del" -> "지우기"; "." -> "소수점"; else -> k } },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (k == "del") Icon(Icons.AutoMirrored.Rounded.Backspace, null)
                        else Text(k, style = MaterialTheme.typography.headlineSmall.merge(Tnum))
                    }
                }
            }
        }
    }
}

// ---------------- 위치정보 공개·동의 ----------------

@Composable
private fun DisclosureItem(icon: ImageVector, title: String, body: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(2.dp))
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun ConsentScreen(vm: AppViewModel, onDone: () -> Unit, onBack: (() -> Unit)? = null) {
    val session by vm.session.collectAsStateWithLifecycle()
    var agreed by rememberSaveable { mutableStateOf(false) }
    var showTerms by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val server = session.isServer
    val company = session.companyName.ifBlank { "소속 회사" }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        if (onBack != null) SubTopBar("위치정보 동의", onBack) else Spacer(Modifier.height(24.dp))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
            Text("위치정보를 이렇게 씁니다", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(8.dp))
            Text("권한을 묻기 전에 먼저 알려 드립니다.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(16.dp))
            DisclosureItem(Icons.Rounded.LocationOn, "무엇을 모으나요",
                "운행하는 동안 이 폰의 위치(GPS 좌표), 시각, 속도.")
            DisclosureItem(Icons.AutoMirrored.Rounded.HelpOutline, "왜 모으나요",
                "운행 거리와 경로를 계산해 업무용 차량 운행기록부를 만들기 위해서입니다. 다른 목적에는 쓰지 않습니다.")
            DisclosureItem(Icons.Rounded.Schedule, "언제 모으나요",
                "'운행 시작'을 누른 뒤 '운행 종료'를 누를 때까지만. 앱이 화면에 없어도 운행 중에는 알림을 띄운 채 기록합니다. 운행 중에도 '일시정지'로 언제든 멈출 수 있고, 운행이 아닐 때는 모으지 않습니다.")
            DisclosureItem(Icons.Rounded.Visibility, "누가 보나요",
                if (server) "$company 관리자가 운행 날짜·시간·거리·출발·도착 주소·목적을 봅니다. 관리자가 경로 지도를 열면 그때마다 앱의 '관리자 열람 알림'으로 알려 드립니다."
                else "혼자 쓰기 모드입니다. 기록은 이 폰에만 있고 아무에게도 보내지 않습니다.")
            DisclosureItem(Icons.Rounded.Inventory2, "얼마나 보관하나요",
                if (server) "운행기록은 회사가 정한 기간 동안 서버에 보관됩니다. 설정에서 언제든 동의를 철회할 수 있고, 철회하면 그 뒤로는 모으지도 보내지도 않습니다."
                else "앱을 지우면 기록도 함께 지워집니다. 설정에서 언제든 동의를 철회할 수 있습니다.")
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(role = Role.Checkbox) { agreed = !agreed }
                    .heightIn(min = 56.dp).padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(agreed, { agreed = it })
                Spacer(Modifier.width(4.dp))
                Text(
                    if (server) "[필수] 위치기반서비스 이용약관, 개인위치정보 수집·이용 및 $company 제공에 동의합니다."
                    else "[필수] 위치기반서비스 이용약관과 개인위치정보 수집·이용에 동의합니다.",
                    style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f),
                )
            }
            TextButton(onClick = { showTerms = !showTerms }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(if (showTerms) "약관 접기" else "약관 전문 보기", style = MaterialTheme.typography.labelLarge)
            }
            if (showTerms) TermsText(server, company)
            Spacer(Modifier.height(16.dp))
        }
        Box(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            BigButton(if (busy) "저장하는 중…" else "동의하고 계속", {
                busy = true
                vm.launch(onError = { vm.say(it); busy = false }) { vm.repo.agreeLocation(); busy = false; onDone() }
            }, enabled = agreed && !busy)
        }
    }
}

@Composable
private fun TermsText(server: Boolean, company: String) {
    val t = buildString {
        appendLine("위치기반서비스 이용약관 (초안 ${BuildConfig.TERMS_VERSION})")
        appendLine()
        appendLine("1. 사업자: JW스튜디오 (주소·연락처는 정식 출시 전에 적습니다)")
        appendLine("2. 서비스 내용: 운행 시작부터 종료까지 단말기 위치로 운행 거리·경로를 계산하고 운행기록부를 만듭니다.")
        if (server) appendLine("3. 제3자 제공: 이용자가 속한 $company 에 운행기록(날짜·거리·주소·목적·경로)을 제공합니다. 경로를 열람할 때마다 앱으로 즉시 알립니다.")
        else appendLine("3. 제3자 제공: 하지 않습니다(혼자 쓰기 모드).")
        appendLine("4. 보유 목적·기간: 운행기록부 작성 목적. 동의 철회 또는 목적 달성 시 지체 없이 파기합니다(다른 법률이 보관을 정한 경우 그 기간).")
        appendLine("5. 위치정보 이용·제공사실 확인자료는 6개월 이상 보관합니다.")
        appendLine("6. 권리: 언제든 동의 전부 또는 일부를 철회하거나, 수집 일시정지를 요구하거나, 이용·제공 사실의 열람·고지를 요구할 수 있습니다.")
        append("7. 통보: 제3자 제공 사실은 앱 안 '관리자 열람 알림'으로 알립니다.")
    }
    Text(t, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant).padding(14.dp))
}

// ---------------- 권한 요청 ----------------

fun locationPermissions(): Array<String> = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
fun startupPermissions(): Array<String> =
    if (Build.VERSION.SDK_INT >= 33) locationPermissions() + Manifest.permission.POST_NOTIFICATIONS else locationPermissions()

@Composable
fun PermissionScreen(onDone: () -> Unit) {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { onDone() }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
            Spacer(Modifier.height(24.dp))
            Text("권한 두 가지를 허용해 주세요", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(16.dp))
            DisclosureItem(Icons.Rounded.LocationOn, "위치 · '앱 사용 중에만 허용'",
                "운행 중 거리를 재는 데 씁니다. '정확한 위치'를 켜 주세요. 항상 허용(백그라운드 위치)은 요청하지 않습니다.")
            DisclosureItem(Icons.Rounded.Notifications, "알림",
                "기록 중이라는 사실을 알림창에 계속 보여 주고, 거기서 바로 일시정지·종료할 수 있게 합니다.")
            DisclosureItem(Icons.Rounded.Badge, "허용하지 않아도 앱은 열립니다",
                "다만 운행을 기록할 수 없습니다. 나중에 설정 > 앱 상태 점검에서 다시 켤 수 있습니다.")
        }
        Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BigButton("권한 허용하기", { launcher.launch(startupPermissions()) })
            TextButton(onClick = onDone, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text("나중에", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
