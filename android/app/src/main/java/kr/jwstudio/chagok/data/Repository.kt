package kr.jwstudio.chagok.data

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import kr.jwstudio.chagok.BuildConfig
import kr.jwstudio.chagok.tracking.TrackingService
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.math.roundToLong

/** 앱 전역 의존성(작은 앱이라 DI 프레임워크 없이). ChagokApp.onCreate에서 초기화. */
object Graph {
    lateinit var app: Context; private set
    lateinit var db: AppDb; private set
    lateinit var prefs: Prefs; private set
    lateinit var api: Api; private set
    lateinit var repo: Repository; private set

    fun init(ctx: Context) {
        app = ctx.applicationContext
        db = AppDb.build(app)
        prefs = Prefs(app)
        api = Api({ prefs.current.serverUrl }, { prefs.current.token })
        repo = Repository(app, db, prefs, api)
    }
}

class Repository(
    private val ctx: Context,
    private val db: AppDb,
    private val prefs: Prefs,
    private val api: Api,
) {
    // ---------- 시작(가입·로그인·혼자 쓰기) ----------

    suspend fun join(serverUrl: String, code: String, name: String, email: String, password: String) {
        prefs.update { copy(serverUrl = normalizeUrl(serverUrl)) }
        val r = api.join(code.trim().uppercase(), name.trim(), email.trim(), password, prefs.current.deviceId)
        afterAuth(r)
    }

    suspend fun deviceLogin(serverUrl: String, email: String, password: String) {
        prefs.update { copy(serverUrl = normalizeUrl(serverUrl)) }
        val r = api.deviceLogin(email.trim(), password, prefs.current.deviceId)
        afterAuth(r)
    }

    private suspend fun afterAuth(r: Api.AuthResult) {
        prefs.update {
            copy(
                mode = Mode.SERVER, token = r.token,
                userId = r.user.optString("id"), userName = r.user.optString("name"),
                userEmail = r.user.optString("email"),
                companyName = r.company?.optString("name") ?: "",
            )
        }
        runCatching { refreshMe() }
    }

    suspend fun refreshMe() {
        if (!prefs.current.isServer) return
        val me = api.me()
        prefs.update {
            copy(userId = me.userId, userName = me.name, userEmail = me.email,
                companyName = me.companyName, department = me.department)
        }
        // 기록 중인 차량의 계기판은 서버 값으로 덮지 않는다(앱이 더 최신일 수 있음)
        val local = me.vehicles.map { v ->
            val mine = db.vehicles().get(v.id)
            if (mine != null && mine.odometerKm > v.odometerKm) v.copy(odometerKm = mine.odometerKm) else v
        }
        db.vehicles().upsertAll(local)
        db.vehicles().deactivateOthers(local.map { it.id })
        val sel = prefs.current.selectedVehicleId
        if (sel == null || local.none { it.id == sel }) prefs.update { copy(selectedVehicleId = local.firstOrNull()?.id) }
    }

    /**
     * 서버의 내 운행(최근 90일)을 받아 합친다. 이 폰에서 아직 못 보낸 수정이 있는 운행은 덮지 않는다.
     * 관리자가 바꾼 목적·서버 검증 결과(flags)가 여기로 들어온다. 경로는 상세를 열 때 받는다.
     */
    suspend fun pullTrips() {
        if (!prefs.current.isServer) return
        val today = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Seoul"))
        val list = api.trips(today.minusDays(90).toString(), today.toString())
        for (st in list) {
            val local = db.trips().get(st.id)
            when {
                local == null -> db.trips().upsert(st)
                local.synced && local.endedAt != null ->
                    db.trips().upsert(st.copy(route = local.route, reviewed = local.reviewed))
            }
        }
    }

    /** 경로가 폰에 없으면(다른 폰에서 기록했거나 새로 로그인) 서버에서 받아 저장 */
    suspend fun ensureRoute(id: String) {
        if (!prefs.current.isServer) return
        val t = db.trips().get(id) ?: return
        if (t.route != null || t.endedAt == null || !t.synced) return
        if (db.points().count(id) > 0) return
        val poly = api.route(id) ?: return
        db.trips().get(id)?.let { db.trips().upsert(it.copy(route = poly)) }
    }

    suspend fun startLocal(name: String, plate: String, model: String, ownership: String, odometerKm: Double) {
        prefs.update { copy(mode = Mode.LOCAL, token = null, userId = "local", userName = name.trim(), companyName = "") }
        val v = addVehicle(plate, model, ownership, odometerKm)
        prefs.update { copy(selectedVehicleId = v.id) }
    }

    suspend fun addVehicle(plate: String, model: String, ownership: String, odometerKm: Double): VehicleEntity {
        val v = VehicleEntity(UUID.randomUUID().toString(), plate.trim(), model.trim(), ownership, odometerKm)
        db.vehicles().upsert(v)
        return v
    }

    suspend fun updateVehicle(v: VehicleEntity) = db.vehicles().upsert(v)

    fun selectVehicle(id: String) = prefs.update { copy(selectedVehicleId = id) }

    suspend fun logoutAndClear() {
        db.trips().clear(); db.points().clear(); db.vehicles().clear(); db.consents().clear()
        WorkManager.getInstance(ctx).cancelAllWork()
        prefs.reset()
    }

    // ---------- 동의 ----------

    suspend fun agreeLocation() {
        val now = System.currentTimeMillis()
        var c = ConsentEntity(kind = "location", termsVersion = BuildConfig.TERMS_VERSION, agreedAt = now)
        val id = db.consents().insert(c)
        c = c.copy(id = id)
        if (prefs.current.isServer) {
            try {
                val (sid, _) = api.postConsent(BuildConfig.TERMS_VERSION)
                db.consents().upsert(c.copy(serverId = sid, serverRecorded = true))
            } catch (_: ApiException) {
                enqueueSync() // 연결되면 다시 보낸다
            }
        }
    }

    /** 철회: 서버에 알리고(서버 모드), 이 기기의 동의를 끝낸다. 기록 중이면 먼저 종료해야 한다. */
    suspend fun withdrawLocation() {
        val active = db.consents().activeLocation() ?: return
        if (prefs.current.isServer) api.withdrawConsent()
        db.consents().upsert(active.copy(withdrawnAt = System.currentTimeMillis()))
    }

    suspend fun pushPendingConsent() {
        if (!prefs.current.isServer) return
        val c = db.consents().activeLocation() ?: return
        if (c.serverRecorded) return
        val (sid, _) = api.postConsent(c.termsVersion)
        db.consents().upsert(c.copy(serverId = sid, serverRecorded = true))
    }

    // ---------- 운행 ----------

    /** 새 운행을 만들고 기록 서비스를 켠다. */
    suspend fun startTrip(vehicleId: String): TripEntity {
        db.trips().active()?.let { return it }
        val v = db.vehicles().get(vehicleId)
        // 다른 운전자가 그 뒤에 탔을 수 있으니 차량 계기판(서버 최신)과 내 직전 종료값 중 큰 값
        val lastEnd = db.trips().lastEnded(vehicleId)?.odoEndKm
        val odoStart = listOfNotNull(lastEnd, v?.odometerKm).maxOrNull()
        val t = TripEntity(
            id = UUID.randomUUID().toString(), vehicleId = vehicleId,
            driverId = prefs.current.userId.ifBlank { "local" },
            startedAt = System.currentTimeMillis(), odoStartKm = odoStart,
        )
        db.trips().insert(t)
        sendToService(TrackingService.ACTION_START)
        return t
    }

    fun pauseTrip() = sendToService(TrackingService.ACTION_PAUSE)
    fun resumeTrip() = sendToService(TrackingService.ACTION_RESUME)
    fun stopTrip() = sendToService(TrackingService.ACTION_STOP)

    /** 앱을 열었을 때 기록 중 운행이 있는데 서비스가 꺼져 있으면 이어서 기록 */
    suspend fun ensureServiceForActiveTrip() {
        if (db.trips().active() != null && !TrackingService.running.value) sendToService(TrackingService.ACTION_RESTORE)
    }

    private fun sendToService(action: String) {
        val i = Intent(ctx, TrackingService::class.java).setAction(action)
        runCatching { ContextCompat.startForegroundService(ctx, i) }
    }

    /** 종료 시트 저장 또는 상세 수정 */
    suspend fun saveTripEdits(id: String, purpose: Purpose, memo: String, odoStartKm: Double?, odoEndKm: Double?, reviewed: Boolean = true) {
        val t = db.trips().get(id) ?: return
        val nt = t.copy(
            purpose = purpose.code, memo = memo.trim(),
            odoStartKm = odoStartKm, odoEndKm = odoEndKm,
            reviewed = reviewed || t.reviewed, synced = false, updatedAt = System.currentTimeMillis(),
        )
        db.trips().upsert(nt)
        // 차량 계기판은 앞으로만 간다
        if (odoEndKm != null) {
            val v = db.vehicles().get(t.vehicleId)
            if (v != null && odoEndKm > v.odometerKm) db.vehicles().setOdometer(v.id, odoEndKm)
        }
        enqueueSync()
    }

    suspend fun dismissReview(id: String) {
        val t = db.trips().get(id) ?: return
        db.trips().upsert(t.copy(reviewed = true))
    }

    /**
     * 운행 삭제(혼자 쓰기 또는 아직 서버에 안 보낸 운행만). 경로 점도 같이 지운다.
     * 이 운행이 계기판을 마지막으로 올린 운행이면 차량 계기판을 출발 값으로 되돌린다.
     */
    suspend fun deleteTrip(id: String): Boolean {
        val t = db.trips().get(id) ?: return false
        if (t.endedAt == null) return false
        if (prefs.current.isServer && t.synced) return false
        val v = db.vehicles().get(t.vehicleId)
        val end = t.odoEndKm; val start = t.odoStartKm
        if (v != null && end != null && start != null && kotlin.math.abs(v.odometerKm - end) < 0.05) {
            db.vehicles().setOdometer(v.id, start)
        }
        db.points().deleteFor(id)
        db.trips().delete(id)
        return true
    }

    fun enqueueSync() {
        if (!prefs.current.isServer) return
        val req = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(ctx).enqueueUniqueWork("trip-sync", ExistingWorkPolicy.APPEND_OR_REPLACE, req)
    }

    suspend fun notifications() = api.notifications()
    suspend fun markRead(ids: List<String>) = api.markRead(ids)

    companion object {
        fun normalizeUrl(u: String): String {
            var s = u.trim().trimEnd('/')
            if (s.isNotEmpty() && !s.startsWith("http://") && !s.startsWith("https://")) s = "https://$s"
            return s
        }

        /** 계기판 종료값 제안: 시작값 + GPS 거리(0.1km 단위 내림 — 화면의 주행거리계와 같은 값), 소수 1자리 */
        fun suggestOdoEnd(odoStartKm: Double?, distanceM: Long): Double? =
            odoStartKm?.let { ((it * 10).roundToLong() + distanceM / 100) / 10.0 }
    }
}
