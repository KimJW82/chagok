package kr.jwstudio.chagok.ui

import android.app.Activity
import androidx.activity.BackEventCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kr.jwstudio.chagok.data.Mode
import kr.jwstudio.chagok.data.Purpose

/** 앱 맨 위: 실제 화면 + (콜드 스타트면) 인트로 덮개 */
@Composable
fun ChagokRoot(showIntro: Boolean) {
    var intro by remember { mutableStateOf(showIntro) }
    Box(Modifier.fillMaxSize()) {
        AppRoot(introActive = intro)
        if (intro) SplashIntro(onDone = { intro = false })
    }
}

// ---------- 공유 요소(행/카드 → 상세 화면 컨테이너 변형) ----------
@OptIn(ExperimentalSharedTransitionApi::class)
class SharedScopes(val st: SharedTransitionScope, val av: AnimatedVisibilityScope)

val LocalShared = staticCompositionLocalOf<SharedScopes?> { null }

/** 운행 행·카드 ↔ 운행 상세: 같은 열쇠로 묶으면 커지며 열리고, 닫으면 원래 자리로 줄어든다 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedTrip(id: String, radius: androidx.compose.ui.unit.Dp = 18.dp): Modifier {
    val s = LocalShared.current ?: return this
    return with(s.st) {
        this@sharedTrip.sharedBounds(
            rememberSharedContentState("trip-$id"), s.av,
            enter = fadeIn(tween(220, delayMillis = 60)), exit = fadeOut(tween(160)),
            boundsTransform = { _, _ -> tween(460, easing = BrandEase) },
            resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
            clipInOverlayDuringTransition = OverlayClip(RoundedCornerShape(radius)),
        )
    }
}

@Composable
fun AppRoot(vm: AppViewModel = viewModel(), introActive: Boolean = false) {
    val session by vm.session.collectAsStateWithLifecycle()
    val consent by vm.consent.collectAsStateWithLifecycle()
    val active by vm.activeTrip.collectAsStateWithLifecycle()
    val dark = LocalChagok.current.dark
    val view = LocalView.current

    // 기록 화면(차콜)·인트로는 테마와 관계없이 어두움 → 시스템 막대 아이콘 밝게
    val driveMode = active != null && session.mode != Mode.NONE && vm.stack.last() == Route.Main && vm.tab == Tab.DRIVE
    val lightIcons = introActive || driveMode || dark
    SideEffect {
        val w = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(w, view).apply {
            isAppearanceLightStatusBars = !lightIcons
            isAppearanceLightNavigationBars = !lightIcons
        }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        when {
            session.mode == Mode.NONE -> StartFlow(vm)
            !consent.loaded -> Box(Modifier.fillMaxSize())
            consent.neverAsked -> ConsentScreen(vm, onDone = {})
            !session.permissionsAsked -> PermissionScreen(onDone = { markPermissionsAsked() })
            else -> MainArea(vm, driveMode)
        }
    }
}

private fun markPermissionsAsked() = kr.jwstudio.chagok.data.Graph.prefs.update { copy(permissionsAsked = true) }

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun MainArea(vm: AppViewModel, driveMode: Boolean) {
    val route = vm.stack.last()
    var backProgress by remember { mutableFloatStateOf(0f) }
    var backEdgeLeft by remember { mutableStateOf(true) }
    PredictiveBackHandler(enabled = vm.stack.size > 1) { events ->
        try {
            events.collect { backProgress = it.progress; backEdgeLeft = it.swipeEdge == BackEventCompat.EDGE_LEFT }
            vm.back()
        } finally { backProgress = 0f }
    }
    val still = reduceMotion()
    BackHandler(enabled = vm.stack.size == 1 && vm.tab != Tab.DRIVE) { vm.tab = Tab.DRIVE }

    val pending by vm.pendingReview.collectAsStateWithLifecycle()
    val trips by vm.trips.collectAsStateWithLifecycle()
    val unsetCount = trips?.count { it.endedAt != null && it.purposeEnum == Purpose.UNSET } ?: 0
    val density = LocalDensity.current

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                if (!still && backProgress > 0f) {
                    val p = backProgress
                    scaleX = 1f - 0.1f * p; scaleY = 1f - 0.1f * p
                    translationX = with(density) { (if (backEdgeLeft) 1 else -1) * 24.dp.toPx() } * p
                    shape = RoundedCornerShape(32.dp * p); clip = true
                }
            },
        ) {
            SharedTransitionLayout(Modifier.fillMaxSize()) {
                AnimatedContent(
                    targetState = route,
                    transitionSpec = {
                        if (still) EnterTransition.None togetherWith ExitTransition.None
                        else if (initialState is Route.Trip || targetState is Route.Trip) fadeIn(tween(460, easing = BrandEase)) togetherWith fadeOut(tween(460, easing = BrandEase))
                        else fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                    },
                    label = "route",
                ) { r ->
                    CompositionLocalProvider(LocalShared provides if (still) null else SharedScopes(this@SharedTransitionLayout, this@AnimatedContent)) {
                        when (r) {
                            Route.Main -> when (vm.tab) {
                                Tab.DRIVE -> DriveScreen(vm)
                                Tab.RECORDS -> RecordsScreen(vm)
                                Tab.SETTINGS -> SettingsScreen(vm)
                            }
                            is Route.Trip -> TripDetailScreen(vm, r.id)
                            Route.Consent -> ConsentScreen(vm, onDone = { vm.back() }, onBack = { vm.back() })
                            Route.Transparency -> TransparencyScreen(vm)
                            Route.Consents -> ConsentsScreen(vm)
                            Route.Notices -> NoticesScreen(vm)
                            Route.Health -> HealthScreen(vm)
                            Route.Server -> ServerScreen(vm)
                            Route.Vehicles -> VehiclesScreen(vm)
                            Route.Licenses -> LicensesScreen(vm)
                        }
                    }
                }
            }
        }

        // 떠 있는 알약 내비 — 기록 화면(차콜)에선 숨긴다
        val gateOpen by IntroGate.open.collectAsState()
        AnimatedVisibility(
            visible = route == Route.Main && !driveMode && gateOpen,
            enter = if (still) EnterTransition.None else fadeIn(tween(220)) + slideInVertically(tween(420, easing = BrandEase)) { it / 2 },
            exit = if (still) ExitTransition.None else fadeOut(tween(160)),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            PillNav(vm.tab, unsetCount) { t -> vm.tab = t }
        }

        TopToast(vm)
    }

    EndSheetHost(vm, pending, route == Route.Main)
}

/** 떠 있는 알약 내비: 선택 항목은 차콜 알약 */
@Composable
private fun PillNav(tab: Tab, unset: Int, onTab: (Tab) -> Unit) {
    val c = LocalChagok.current
    val items = listOf(Tab.DRIVE to "운행", Tab.RECORDS to "기록", Tab.SETTINGS to "설정")
    Row(
        Modifier
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = 20.dp, end = 20.dp, bottom = 14.dp)
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .softCard(30.dp, elevation = 12.dp)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEach { (t, label) ->
            val sel = t == tab
            val bg by animateColorAsState(if (sel) c.pill else Color.Transparent, tween(200), label = "navBg")
            val fg by animateColorAsState(if (sel) c.onPill else c.sub, tween(200), label = "navFg")
            Row(
                Modifier.weight(1f).heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp)).background(bg)
                    .clickable(role = Role.Tab) { onTab(t) }
                    .semantics { selected = sel; if (t == Tab.RECORDS && unset > 0) contentDescription = "기록, 목적 미선택 ${unset}건" },
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(label, style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium),
                    color = fg, maxLines = 1)
                if (t == Tab.RECORDS && unset > 0) {
                    Spacer(Modifier.width(6.dp))
                    Box(Modifier.clip(CircleShape).background(c.accent).padding(horizontal = 6.dp, vertical = 1.dp)) {
                        Text(unset.toString(), style = MaterialTheme.typography.labelSmall.merge(Tnum), color = Color.White)
                    }
                }
            }
        }
    }
}

/** 위에서 내려오는 한 줄 알림(차콜 알약 + 주황 점) */
@Composable
private fun TopToast(vm: AppViewModel) {
    var shown by remember { mutableStateOf<String?>(null) }
    var visible by remember { mutableStateOf(false) }
    // message 를 키로 쓰면 비우는 순간 효과가 취소돼 알림이 안 사라진다 → 흐름으로 받는다
    LaunchedEffect(Unit) {
        androidx.compose.runtime.snapshotFlow { vm.message }.filterNotNull().collectLatest { m ->
            vm.message = null
            shown = m; visible = true
            delay(2200)
            visible = false
        }
    }
    val still = reduceMotion()
    Box(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 8.dp), contentAlignment = Alignment.TopCenter) {
        AnimatedVisibility(
            visible = visible,
            enter = if (still) fadeIn(tween(0)) else slideInVertically(tween(450, easing = BrandEase)) { -it * 2 } + fadeIn(tween(150)),
            exit = if (still) fadeOut(tween(0)) else slideOutVertically(tween(300)) { -it * 2 } + fadeOut(tween(200)),
        ) {
            Row(
                Modifier.padding(horizontal = 24.dp).clip(CircleShape).background(Palette.Ink)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Canvas(Modifier.size(8.dp)) { glowDot(center, size.minDimension / 2, Palette.OrangeBright, glow = 4.dp.toPx()) }
                Spacer(Modifier.width(8.dp))
                Text(shown ?: "", style = MaterialTheme.typography.labelMedium, color = Color.White, maxLines = 2)
            }
        }
    }
}
