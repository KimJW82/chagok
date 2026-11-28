package kr.jwstudio.chagok.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kr.jwstudio.chagok.data.ApiException
import kr.jwstudio.chagok.data.ConsentEntity
import kr.jwstudio.chagok.data.Graph
import kr.jwstudio.chagok.data.TripEntity
import kr.jwstudio.chagok.data.VehicleEntity

sealed interface Route {
    data object Main : Route
    data class Trip(val id: String) : Route
    data object Consent : Route
    data object Transparency : Route
    data object Consents : Route
    data object Notices : Route
    data object Health : Route
    data object Server : Route
    data object Vehicles : Route
    data object Licenses : Route
}

enum class Tab { DRIVE, RECORDS, SETTINGS }

/** 동의 상태: 아직 읽는 중 / 한 번도 결정 안 함 / 유효 동의 / 철회됨 */
data class ConsentState(val loaded: Boolean, val all: List<ConsentEntity>) {
    val active get() = all.firstOrNull { it.kind == "location" && it.withdrawnAt == null }
    val neverAsked get() = loaded && all.isEmpty()
}

class AppViewModel : ViewModel() {
    val repo = Graph.repo
    private val db = Graph.db
    val session = Graph.prefs.session

    val vehicles: StateFlow<List<VehicleEntity>> =
        db.vehicles().observeActive().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val trips: StateFlow<List<TripEntity>?> =
        db.trips().observeAll().stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val activeTrip: StateFlow<TripEntity?> =
        db.trips().observeActive().stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val pendingReview: StateFlow<TripEntity?> =
        db.trips().observePendingReview().stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val consent: StateFlow<ConsentState> =
        db.consents().observeAll().map { ConsentState(true, it) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, ConsentState(false, emptyList()))
    val unsynced: StateFlow<Int> =
        db.trips().observeUnsyncedCount().stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    // ---------- 내비게이션 ----------
    val stack = mutableStateListOf<Route>(Route.Main)
    var tab by mutableStateOf(Tab.DRIVE)
    fun go(r: Route) { stack.add(r) }
    fun back(): Boolean = if (stack.size > 1) { stack.removeAt(stack.lastIndex); true } else false
    fun resetNavigation() { stack.clear(); stack.add(Route.Main); tab = Tab.DRIVE }

    /** 운행 탭의 노랑 알림 줄 → 기록 탭을 '미선택' 필터로 연다 */
    var recordsUnsetRequest by mutableStateOf(false)
    fun showUnsetRecords() { recordsUnsetRequest = true; tab = Tab.RECORDS }

    // ---------- 한 줄 알림(스낵바) ----------
    var message by mutableStateOf<String?>(null)
    fun say(m: String) { message = m }

    /** 오류를 사람이 읽을 문장으로 */
    fun errorText(e: Throwable): String = when (e) {
        is ApiException -> e.message
        else -> e.message ?: "알 수 없는 오류가 났어요."
    }

    /** 화면이 사라져도 끝까지 가야 하는 작업(가입·동의 등)은 ViewModel 범위에서 돌린다 */
    fun launch(onError: (String) -> Unit = { say(it) }, block: suspend () -> Unit) = viewModelScope.launch {
        try { block() } catch (e: CancellationException) { throw e } catch (e: Exception) { onError(errorText(e)) }
    }

    init {
        // 서버 모드: 로그인될 때와 앱을 열 때 차량·내 정보 새로고침 + 밀린 전송
        viewModelScope.launch {
            session.map { it.isServer to it.token }.distinctUntilChanged().collect { (server, token) ->
                if (server && token != null) {
                    try { repo.refreshMe() } catch (e: CancellationException) { throw e } catch (_: Exception) { }
                    try { repo.pullTrips() } catch (e: CancellationException) { throw e } catch (_: Exception) { }
                    repo.enqueueSync()
                }
            }
        }
    }
}
