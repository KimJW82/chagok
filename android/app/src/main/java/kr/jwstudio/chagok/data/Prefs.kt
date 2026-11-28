package kr.jwstudio.chagok.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kr.jwstudio.chagok.BuildConfig
import java.util.UUID

enum class Mode { NONE, SERVER, LOCAL }

data class Session(
    val mode: Mode,
    val serverUrl: String,
    val token: String?,
    val userId: String,
    val userName: String,
    val userEmail: String,
    val companyName: String,
    val department: String,
    val deviceId: String,
    val selectedVehicleId: String?,
    val permissionsAsked: Boolean,
) {
    val isServer get() = mode == Mode.SERVER
    val isLocal get() = mode == Mode.LOCAL
}

/**
 * 앱 설정·토큰 보관. 앱 전용 저장소(MODE_PRIVATE)에만 두고 백업은 끈다(allowBackup=false).
 */
class Prefs(ctx: Context) {
    private val sp = ctx.getSharedPreferences("chagok", Context.MODE_PRIVATE)
    private val _session = MutableStateFlow(read())
    val session: StateFlow<Session> = _session
    val current: Session get() = _session.value

    private fun read(): Session {
        var device = sp.getString("deviceId", null)
        if (device == null) {
            device = UUID.randomUUID().toString()
            sp.edit().putString("deviceId", device).apply()
        }
        return Session(
            mode = runCatching { Mode.valueOf(sp.getString("mode", "NONE")!!) }.getOrDefault(Mode.NONE),
            serverUrl = sp.getString("serverUrl", null) ?: BuildConfig.DEFAULT_SERVER,
            token = sp.getString("token", null),
            userId = sp.getString("userId", "") ?: "",
            userName = sp.getString("userName", "") ?: "",
            userEmail = sp.getString("userEmail", "") ?: "",
            companyName = sp.getString("companyName", "") ?: "",
            department = sp.getString("department", "") ?: "",
            deviceId = device,
            selectedVehicleId = sp.getString("selectedVehicleId", null),
            permissionsAsked = sp.getBoolean("permissionsAsked", false),
        )
    }

    fun update(block: Session.() -> Session) {
        val s = _session.value.block()
        sp.edit()
            .putString("mode", s.mode.name)
            .putString("serverUrl", s.serverUrl)
            .putString("token", s.token)
            .putString("userId", s.userId)
            .putString("userName", s.userName)
            .putString("userEmail", s.userEmail)
            .putString("companyName", s.companyName)
            .putString("department", s.department)
            .putString("selectedVehicleId", s.selectedVehicleId)
            .putBoolean("permissionsAsked", s.permissionsAsked)
            .apply()
        _session.value = s
    }

    /** 로그아웃/초기화: 기기 ID와 서버 주소는 남긴다 */
    fun reset() {
        val keepUrl = current.serverUrl
        val keepDevice = current.deviceId
        sp.edit().clear().putString("deviceId", keepDevice).putString("serverUrl", keepUrl).apply()
        _session.value = read()
    }
}
