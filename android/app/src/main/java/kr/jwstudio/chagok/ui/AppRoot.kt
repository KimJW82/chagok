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

    // 상태 표시줄 아이콘: 기록 중 노랑 띠 위에서는 어두운 아이콘
    val yellowTop = active != null && session.mode != Mode.NONE && vm.stack.last() == Route.Main && vm.tab == Tab.DRIVE
    SideEffect {
        val w = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(w, view).apply {
            isAppearanceLightStatusBars = yellowTop || !dark
            isAppearanceLightNavigationBars = !dark
        }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        when {
            session.mode == Mode.NONE -> StartFlow(vm)
            !consent.loaded -> Box(Modifier.fillMaxSize())
            consent.neverAsked -> ConsentScreen(vm, onDone = {})
            !session.permissionsAsked -> PermissionScreen(onDone = { markPermissionsAsked() })
            else -> MainArea(vm)
        }
    }
}

private fun markPermissionsAsked() = kr.jwstudio.chagok.data.Graph.prefs.update { copy(permissionsAsked = true) }

@Composable
private fun MainArea(vm: AppViewModel) {
    val route = vm.stack.last()
    BackHandler(enabled = vm.stack.size > 1) { vm.back() }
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
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                    val colors = NavigationBarItemDefaults.colors(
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
                                if (unsetCount > 0) Badge(containerColor = LocalChagok.current.yellow, contentColor = Palette.OnYellow) {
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
        Box(Modifier.padding(pad).fillMaxSize()) {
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
