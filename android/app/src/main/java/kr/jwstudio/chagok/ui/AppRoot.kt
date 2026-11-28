package kr.jwstudio.chagok.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kr.jwstudio.chagok.data.Mode
import kr.jwstudio.chagok.data.Purpose

@Composable
fun AppRoot(vm: AppViewModel = viewModel()) {
    val session by vm.session.collectAsStateWithLifecycle()
    val consent by vm.consent.collectAsStateWithLifecycle()
    val active by vm.activeTrip.collectAsStateWithLifecycle()
    val dark = LocalChagok.current.dark
    val view = LocalView.current

    // 주행 모드(기록 중 운행 탭)는 테마와 관계없이 아스팔트 → 시스템 막대 아이콘은 밝게
    val driveMode = active != null && session.mode != Mode.NONE && vm.stack.last() == Route.Main && vm.tab == Tab.DRIVE
    SideEffect {
        val w = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(w, view).apply {
            isAppearanceLightStatusBars = !driveMode && !dark
            isAppearanceLightNavigationBars = !driveMode && !dark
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

@Composable
private fun MainArea(vm: AppViewModel, driveMode: Boolean) {
    val route = vm.stack.last()
    // 예측형 뒤로가기: 손가락을 따라 화면이 살짝 작아지며 물러난다(놓으면 뒤로, 취소하면 제자리)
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

    val snack = remember { SnackbarHostState() }
    LaunchedEffect(vm.message) {
        vm.message?.let { snack.showSnackbar(it); vm.message = null }
    }

    val pending by vm.pendingReview.collectAsStateWithLifecycle()
    val trips by vm.trips.collectAsStateWithLifecycle()
    val unsetCount = trips?.count { it.endedAt != null && it.purposeEnum == Purpose.UNSET } ?: 0

    Scaffold(
        snackbarHost = { SnackbarHost(snack) },
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            if (route == Route.Main) {
                // 주행 모드로 바뀔 때 화면 전환(240ms)과 같은 박자로 색이 바뀐다
                val navBg by androidx.compose.animation.animateColorAsState(
                    if (driveMode) Palette.Road else MaterialTheme.colorScheme.surfaceContainerLow,
                    androidx.compose.animation.core.tween(if (still) 0 else 240), label = "navBg")
                NavigationBar(containerColor = navBg) {
                    val colors = if (driveMode) NavigationBarItemDefaults.colors(
                        indicatorColor = Palette.Road2, selectedIconColor = Color.White, selectedTextColor = Color.White,
                        unselectedIconColor = Palette.DSub, unselectedTextColor = Palette.DSub,
                    ) else NavigationBarItemDefaults.colors(
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedTextColor = MaterialTheme.colorScheme.onSurface,
                    )
                    NavigationBarItem(
                        selected = vm.tab == Tab.DRIVE, onClick = { vm.tab = Tab.DRIVE },
                        icon = { Icon(Icons.Rounded.DirectionsCar, null) },
                        label = { Text("운행", maxLines = 1) }, colors = colors,
                    )
                    NavigationBarItem(
                        selected = vm.tab == Tab.RECORDS, onClick = { vm.tab = Tab.RECORDS },
                        icon = {
                            BadgedBox(badge = {
                                if (unsetCount > 0) Badge(containerColor = LocalChagok.current.yellow, contentColor = Palette.OnAccent) {
                                    Text(unsetCount.toString(), style = MaterialTheme.typography.labelSmall.merge(Tnum))
                                }
                            }) { Icon(Icons.AutoMirrored.Rounded.ListAlt, null) }
                        },
                        label = { Text("기록", maxLines = 1) }, colors = colors,
                    )
                    NavigationBarItem(
                        selected = vm.tab == Tab.SETTINGS, onClick = { vm.tab = Tab.SETTINGS },
                        icon = { Icon(Icons.Rounded.Settings, null) },
                        label = { Text("설정", maxLines = 1) }, colors = colors,
                    )
                }
            }
        },
    ) { pad ->
        val density = LocalDensity.current
        Box(
            Modifier.padding(pad).fillMaxSize().graphicsLayer {
                if (!still && backProgress > 0f) {
                    val p = backProgress
                    scaleX = 1f - 0.1f * p; scaleY = 1f - 0.1f * p
                    translationX = with(density) { (if (backEdgeLeft) 1 else -1) * 24.dp.toPx() } * p
                    shape = RoundedCornerShape(32.dp * p); clip = true
                }
            },
        ) {
            AnimatedContent(
                targetState = route,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                label = "route",
            ) { r ->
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

    // 운행이 끝나면 확인 시트(나중에 해도 됨)
    pending?.let { t -> if (route == Route.Main) EndTripSheet(vm, t) }
}
