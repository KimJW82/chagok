package kr.jwstudio.chagok.tracking

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kr.jwstudio.chagok.MainActivity
import kr.jwstudio.chagok.R
import kr.jwstudio.chagok.data.AddressLookup
import kr.jwstudio.chagok.data.Graph
import kr.jwstudio.chagok.data.PointEntity
import kr.jwstudio.chagok.data.Repository
import kr.jwstudio.chagok.data.TripEntity
import kr.jwstudio.chagok.geo.DistanceAccumulator
import kr.jwstudio.chagok.geo.DistanceAccumulator.Verdict
import kr.jwstudio.chagok.geo.GeoPoint
import kr.jwstudio.chagok.geo.Polyline
import kr.jwstudio.chagok.geo.Simplify
import kr.jwstudio.chagok.ui.fmtKm
import kotlin.math.max

/**
 * 운행 기록 엔진. 사용자가 '운행 시작'을 누른 뒤 '운행 종료'까지만 동작하는 포그라운드 서비스(type=location).
 *  - 이동 중 1초 간격, 60초 이상 멈춰 있으면 10초 간격으로 늘린다.
 *  - 거른 점은 Room에 즉시 저장 → 프로세스가 죽어도 남고, 다시 켜지면(START_STICKY / 앱 열기) 이어서 기록.
 *  - 종료 시 경로 단순화(5m) + Google polyline 인코딩, 출발·도착 주소(Geocoder).
 */
class TrackingService : LifecycleService() {

    companion object {
        const val ACTION_START = "kr.jwstudio.chagok.START"
        const val ACTION_RESTORE = "kr.jwstudio.chagok.RESTORE"
        const val ACTION_PAUSE = "kr.jwstudio.chagok.PAUSE"
        const val ACTION_RESUME = "kr.jwstudio.chagok.RESUME"
        const val ACTION_STOP = "kr.jwstudio.chagok.STOP"
        const val CHANNEL = "trip"
        const val NOTIF_ID = 42
        private const val TAG = "Chagok"
        private const val FAST_MS = 1_000L
        private const val SLOW_MS = 10_000L
        private const val STILL_AFTER_MS = 60_000L

        private val _running = MutableStateFlow(false)
        val running: StateFlow<Boolean> = _running

        /** GPS 상태(화면 표시용): 마지막 수신 시각, 정확도 */
        val lastFix = MutableStateFlow<GeoPoint?>(null)

        fun ensureChannel(ctx: Context) {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CHANNEL) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL, "운행 기록", NotificationManager.IMPORTANCE_LOW).apply {
                        description = "운행을 기록하는 동안 표시됩니다."
                        setShowBadge(false)
                    }
                )
            }
        }
    }

    private lateinit var fused: FusedLocationProviderClient
    private val acc = DistanceAccumulator()
    private val mutex = Mutex()
    private var trip: TripEntity? = null
    private var currentInterval = 0L
    private var lastMoveAt = 0L
    private var nextIsSegmentStart = true
    private var lastNotifyAt = 0L
    private var lastNotifyM = -1L
    private var finishing = false

    private val callback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val locs = result.locations
            lifecycleScope.launch { mutex.withLock { locs.forEach { onLocation(it) } } }
        }
    }

    override fun onCreate() {
        super.onCreate()
        fused = LocationServices.getFusedLocationProviderClient(this)
        ensureChannel(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        // startForegroundService 뒤 5초 안에 반드시 startForeground
        if (!goForeground(buildNotification(null))) {
            stopSelf()
            return START_NOT_STICKY
        }
        _running.value = true
        val action = intent?.action ?: ACTION_RESTORE // null = 시스템이 다시 살린 경우
        lifecycleScope.launch {
            mutex.withLock {
                when (action) {
                    ACTION_START, ACTION_RESTORE -> restore()
                    ACTION_PAUSE -> pause()
                    ACTION_RESUME -> resume()
                    ACTION_STOP -> finish()
                }
            }
        }
        return START_STICKY
    }

    private fun goForeground(n: Notification): Boolean = try {
        val type = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
        ServiceCompat.startForeground(this, NOTIF_ID, n, type)
        true
    } catch (e: Exception) {
        // 위치 권한이 없거나(Android 14+) 백그라운드 시작 제한
        Log.w(TAG, "startForeground failed: $e")
        false
    }

    private suspend fun restore() {
        val t = Graph.db.trips().active()
        if (t == null) { shutdown(); return }
        finishing = false
        val first = trip == null || trip!!.id != t.id
        trip = t
        if (first) {
            val last = Graph.db.points().last(t.id)
            acc.restore(t.distanceM, last?.let { GeoPoint(it.lat, it.lng, it.timeMs, it.accuracyM) })
            nextIsSegmentStart = last == null
            Log.i(TAG, "restore trip=${t.id} dist=${t.distanceM} last=${last != null}")
        }
        if (t.isPaused) stopUpdates() else requestUpdates(FAST_MS)
        notifyNow(force = true)
    }

    private suspend fun pause() {
        val t = Graph.db.trips().active() ?: return shutdown()
        if (t.isPaused) return
        stopUpdates()
        val nt = t.copy(pausedAt = System.currentTimeMillis(), updatedAt = System.currentTimeMillis())
        Graph.db.trips().upsert(nt); trip = nt
        acc.breakSegment(); nextIsSegmentStart = true
        notifyNow(force = true)
    }

    private suspend fun resume() {
        val t = Graph.db.trips().active() ?: return shutdown()
        val pa = t.pausedAt
        val nt = if (pa != null) t.copy(pausedAt = null, pausedMs = t.pausedMs + (System.currentTimeMillis() - pa),
            updatedAt = System.currentTimeMillis()) else t
        Graph.db.trips().upsert(nt); trip = nt
        acc.breakSegment(); nextIsSegmentStart = true
        requestUpdates(FAST_MS)
        notifyNow(force = true)
    }

    private suspend fun onLocation(l: android.location.Location) {
        val t = trip ?: return
        if (finishing || t.isPaused) return
        val p = GeoPoint(l.latitude, l.longitude, l.time, if (l.hasAccuracy()) l.accuracy else 999f,
            if (l.hasSpeed()) l.speed else null)
        lastFix.value = p
        val v = acc.offer(p)
        val now = System.currentTimeMillis()
        if (v == Verdict.FIRST || v == Verdict.MOVED) {
            Graph.db.points().insert(PointEntity(tripId = t.id, lat = p.lat, lng = p.lng, timeMs = p.timeMs,
                accuracyM = p.accuracyM, speedMps = p.speedMps, segmentStart = nextIsSegmentStart))
            nextIsSegmentStart = false
            Graph.db.trips().setDistance(t.id, acc.totalM)
        }
        // 간격 조절: 움직이면 1초, 1분 넘게 멈춰 있으면 10초
        val moving = v == Verdict.MOVED || (p.speedMps ?: 0f) > 2f
        if (moving || lastMoveAt == 0L) lastMoveAt = now
        if (moving && currentInterval != FAST_MS) requestUpdates(FAST_MS)
        else if (!moving && currentInterval == FAST_MS && now - lastMoveAt > STILL_AFTER_MS) requestUpdates(SLOW_MS)
        notifyNow(force = false)
    }

    private fun requestUpdates(intervalMs: Long) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            Log.w(TAG, "no location permission")
            return
        }
        val req = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, intervalMs)
            .setMinUpdateIntervalMillis(if (intervalMs == FAST_MS) 1_000L else 5_000L)
            .setWaitForAccurateLocation(false)
            .build()
        try {
            fused.requestLocationUpdates(req, callback, Looper.getMainLooper())
            currentInterval = intervalMs
            Log.i(TAG, "updates every ${intervalMs}ms")
        } catch (e: SecurityException) {
            Log.w(TAG, "requestLocationUpdates: $e")
        }
    }

    private fun stopUpdates() {
        fused.removeLocationUpdates(callback)
        currentInterval = 0L
    }

    private suspend fun finish() {
        if (finishing) return
        finishing = true
        stopUpdates()
        val db = Graph.db
        val t = db.trips().active()
        if (t == null) { shutdown(); return }
        val now = System.currentTimeMillis()
        val pausedMs = t.pausedMs + (t.pausedAt?.let { now - it } ?: 0L)
        val pts = db.points().forTrip(t.id)
        val dist = max(t.distanceM, acc.totalM)
        val latLngs = pts.map { it.lat to it.lng }
        val route = if (latLngs.size >= 2) Polyline.encode(Simplify.douglasPeucker(latLngs, 5.0)) else null
        val first = pts.firstOrNull()
        val lastP = acc.lastAccepted?.let { it.lat to it.lng } ?: pts.lastOrNull()?.let { it.lat to it.lng }
        // 주소는 네트워크가 필요하다 — 실패하면 빈 칸(좌표는 남는다)
        val startAddr = first?.let { AddressLookup.shortAddress(this, it.lat, it.lng) } ?: ""
        val endAddr = lastP?.let { AddressLookup.shortAddress(this, it.first, it.second) } ?: ""
        val done = t.copy(
            endedAt = now, pausedAt = null, pausedMs = pausedMs, distanceM = dist,
            startLat = first?.lat, startLng = first?.lng, endLat = lastP?.first, endLng = lastP?.second,
            startAddr = startAddr, endAddr = endAddr, route = route,
            odoEndKm = t.odoEndKm ?: Repository.suggestOdoEnd(t.odoStartKm, dist),
            synced = false, reviewed = false, updatedAt = now,
        )
        db.trips().upsert(done)
        Log.i(TAG, "finished trip=${t.id} dist=$dist points=${pts.size} route=${route?.length}")
        Graph.repo.enqueueSync()
        shutdown()
    }

    private fun shutdown() {
        stopUpdates()
        trip = null
        _running.value = false
        lastFix.value = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        stopUpdates()
        _running.value = false
        super.onDestroy()
    }

    // ---------- 알림 ----------

    private fun notifyNow(force: Boolean) {
        val now = System.currentTimeMillis()
        val m = acc.totalM
        if (!force && now - lastNotifyAt < 5_000 && (m - lastNotifyM) < 100) return
        lastNotifyAt = now; lastNotifyM = m
        // 알림 권한이 없어도 FGS는 돌아간다(알림 서랍에만 안 보임)
        getSystemService(NotificationManager::class.java).notify(NOTIF_ID, buildNotification(trip))
    }

    private fun pending(action: String, req: Int): PendingIntent =
        PendingIntent.getService(this, req, Intent(this, TrackingService::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private fun buildNotification(t: TripEntity?): Notification {
        val open = PendingIntent.getActivity(this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE)
        val paused = t?.isPaused == true
        val km = fmtKm(acc.totalM)
        val mins = t?.let { ((System.currentTimeMillis() - it.startedAt - it.pausedMs) / 60_000).coerceAtLeast(0) }
        val title = when {
            paused -> "일시정지 중 · 위치를 모으지 않아요"
            mins == null || mins < 1 -> "기록 중 $km km"
            else -> "기록 중 $km km · ${mins}분"
        }
        val text = when {
            t == null -> "운행 기록 준비 중"
            paused -> "지금까지 $km km. 다시 시작하면 이어서 기록해요."
            mins == null || mins < 1 -> "방금 운행을 시작했어요. 끝나면 '운행 종료'를 눌러 주세요."
            else -> "끝나면 '운행 종료'를 눌러 주세요."
        }
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_tracking)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setColor(ContextCompat.getColor(this, R.color.sign_green))
            .setContentIntent(open)
            .apply {
                if (t != null) {
                    if (paused) addAction(0, "다시 시작", pending(ACTION_RESUME, 2))
                    else addAction(0, "일시정지", pending(ACTION_PAUSE, 3))
                    addAction(0, "운행 종료", pending(ACTION_STOP, 1))
                    // Android 16 Live Update: 잠금화면·상태 표시줄 칩에 '12.4 km'. 표시만 바꾸고 기록 로직은 그대로.
                    if (Build.VERSION.SDK_INT >= 36) {
                        // 막대는 주행거리계의 10 km 한 바퀴: 다음 10 km 눈금까지 채워 간다
                        val lap = 10_000L
                        val max = ((acc.totalM / lap) + 1) * lap
                        setStyle(
                            NotificationCompat.ProgressStyle()
                                .addProgressSegment(NotificationCompat.ProgressStyle.Segment(max.toInt())
                                    .setColor(ContextCompat.getColor(this@TrackingService, R.color.sign_green)))
                                .setProgress(acc.totalM.coerceAtMost(max).toInt())
                                .setStyledByProgress(true)
                                .setProgressTrackerIcon(IconCompat.createWithResource(this@TrackingService, R.drawable.ic_stat_tracking))
                        )
                        setRequestPromotedOngoing(!paused)
                        setShortCriticalText(if (paused) "일시정지" else "$km km")
                    }
                }
            }
            .build()
    }
}
