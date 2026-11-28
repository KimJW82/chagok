package kr.jwstudio.chagok.data

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

/** 끝난 운행을 서버로 보낸다(POST /api/trips/sync, upsert). 네트워크 연결 시에만, 실패하면 지수 백오프로 재시도. */
class SyncWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val prefs = Graph.prefs
        if (!prefs.current.isServer || prefs.current.token == null) return Result.success()
        val repo = Graph.repo
        val trips = Graph.db.trips()
        return try {
            repo.pushPendingConsent()
            val pending = trips.unsynced()
            pending.chunked(20).forEach { chunk ->
                val r = Graph.api.sync(chunk)
                chunk.forEach { t ->
                    r.saved[t.id]?.let { flags -> trips.markSynced(t.id, flags.joinToString(","), t.updatedAt) }
                    // 서버가 거부한 운행(차량 없음·권한)은 다시 보내도 저장되지 않으므로 재전송을 멈추고 '확인 필요'로 표시
                    r.rejected[t.id]?.let { code -> trips.markSynced(t.id, "sync_rejected_${code.lowercase()}", t.updatedAt) }
                }
            }
            runCatching { repo.refreshMe() }
            runCatching { repo.pullTrips() }
            Result.success()
        } catch (e: ApiException) {
            when {
                e.status == 0 || e.status >= 500 || e.status == 429 -> Result.retry()
                else -> Result.failure() // 401(토큰), 403(CONSENT_REQUIRED) 등: 사용자가 고쳐야 함
            }
        } catch (e: Exception) {
            Result.retry()
        }
    }
}
