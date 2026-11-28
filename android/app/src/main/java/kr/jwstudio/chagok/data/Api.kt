package kr.jwstudio.chagok.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

class ApiException(val status: Int, val code: String, override val message: String) : Exception(message)

object Iso {
    private val F = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'").withZone(ZoneOffset.UTC)
    fun format(ms: Long): String = F.format(Instant.ofEpochMilli(ms))
    fun parse(s: String?): Long? = s?.takeIf { it.isNotBlank() && it != "null" }?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }
}

data class Me(
    val userId: String, val name: String, val email: String, val department: String,
    val companyName: String, val vehicles: List<VehicleEntity>,
)

data class NoticeItem(val id: String, val type: String, val message: String, val createdAt: Long?, val readAt: Long?)

/** docs/API.md 계약 그대로. 의존성 없이 HttpURLConnection + org.json. */
class Api(private val baseUrl: () -> String, private val token: () -> String?) {

    private suspend fun call(method: String, path: String, body: Any? = null, auth: Boolean = true): Any? =
        withContext(Dispatchers.IO) {
            val url = URL(baseUrl().trimEnd('/') + path)
            val c = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 10_000
                readTimeout = 20_000
                setRequestProperty("Accept", "application/json")
                if (auth) token()?.let { setRequestProperty("Authorization", "Bearer $it") }
            }
            try {
                if (body != null) {
                    c.doOutput = true
                    c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    c.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                }
                val status = c.responseCode
                val text = (if (status in 200..299) c.inputStream else c.errorStream)
                    ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
                if (status !in 200..299) {
                    val err = runCatching { JSONObject(text).getJSONObject("error") }.getOrNull()
                    throw ApiException(
                        status,
                        err?.optString("code") ?: "HTTP_$status",
                        err?.optString("message")?.takeIf { it.isNotBlank() } ?: "서버 오류 ($status)",
                    )
                }
                val t = text.trim()
                when {
                    t.isEmpty() -> null
                    t.startsWith("[") -> JSONArray(t)
                    else -> JSONObject(t)
                }
            } catch (e: IOException) {
                throw ApiException(0, "NETWORK", "서버에 연결할 수 없습니다. 인터넷과 서버 주소를 확인해 주세요.")
            } finally {
                c.disconnect()
            }
        }

    data class AuthResult(val token: String, val user: JSONObject, val company: JSONObject?)

    private fun auth(o: Any?): AuthResult {
        val j = o as JSONObject
        return AuthResult(j.getString("token"), j.getJSONObject("user"), j.optJSONObject("company"))
    }

    suspend fun join(inviteCode: String, name: String, email: String, password: String, deviceId: String) =
        auth(call("POST", "/api/auth/join", JSONObject().apply {
            put("inviteCode", inviteCode); put("name", name); put("email", email)
            put("password", password); put("deviceId", deviceId)
        }, auth = false))

    suspend fun deviceLogin(email: String, password: String, deviceId: String) =
        auth(call("POST", "/api/auth/device-login", JSONObject().apply {
            put("email", email); put("password", password); put("deviceId", deviceId)
        }, auth = false))

    suspend fun me(): Me {
        val j = call("GET", "/api/me") as JSONObject
        val u = j.getJSONObject("user")
        val co = j.optJSONObject("company")
        val vs = j.optJSONArray("vehicles") ?: JSONArray()
        return Me(
            userId = u.getString("id"), name = u.optString("name"), email = u.optString("email"),
            department = u.optString("department").takeIf { it != "null" } ?: "",
            companyName = co?.optString("name") ?: "",
            vehicles = (0 until vs.length()).map { vehicleOf(vs.getJSONObject(it)) },
        )
    }

    private fun vehicleOf(v: JSONObject) = VehicleEntity(
        id = v.getString("id"), plate = v.optString("plate"), model = v.optString("model"),
        ownership = v.optString("ownership", "corporate"), odometerKm = v.optDouble("odometerKm", 0.0),
        active = v.optBoolean("active", true),
    )

    data class SyncResult(val saved: Map<String, List<String>>, val rejected: Map<String, String>)

    /** POST /api/trips/sync → 저장된 id별 flags, 거부된 id별 코드 */
    suspend fun sync(trips: List<TripEntity>): SyncResult {
        val arr = JSONArray()
        trips.forEach { arr.put(tripInput(it)) }
        val res = call("POST", "/api/trips/sync", JSONObject().put("trips", arr)) as JSONObject
        val saved = res.optJSONArray("saved") ?: JSONArray()
        val rejected = res.optJSONArray("rejected") ?: JSONArray()
        return SyncResult(
            saved = (0 until saved.length()).associate { i ->
                val s = saved.getJSONObject(i)
                val fl = s.optJSONArray("flags") ?: JSONArray()
                s.getString("id") to (0 until fl.length()).map { fl.getString(it) }
            },
            rejected = (0 until rejected.length()).associate { i ->
                val r = rejected.getJSONObject(i)
                r.getString("id") to r.optString("code", "REJECTED")
            },
        )
    }

    /** GET /api/trips (운전자는 자기 운행만). from/to = YYYY-MM-DD(KST) */
    suspend fun trips(from: String, to: String): List<TripEntity> {
        val a = call("GET", "/api/trips?from=$from&to=$to") as? JSONArray ?: JSONArray()
        return (0 until a.length()).mapNotNull { i ->
            val o = a.getJSONObject(i)
            val started = Iso.parse(o.optString("startedAt")) ?: return@mapNotNull null
            val fl = o.optJSONArray("flags") ?: JSONArray()
            fun d(k: String): Double? = if (o.isNull(k) || !o.has(k)) null else o.optDouble(k).takeIf { !it.isNaN() }
            TripEntity(
                id = o.getString("id"), vehicleId = o.optString("vehicleId"), driverId = o.optString("driverId"),
                startedAt = started, endedAt = Iso.parse(o.optString("endedAt")),
                distanceM = o.optLong("distanceM"), odoStartKm = d("odoStartKm"), odoEndKm = d("odoEndKm"),
                purpose = o.optString("purpose", "unset"), memo = o.optString("memo"),
                startAddr = o.optString("startAddr"), endAddr = o.optString("endAddr"),
                startLat = d("startLat"), startLng = d("startLng"), endLat = d("endLat"), endLng = d("endLng"),
                pausedMs = o.optLong("pausedMs"),
                flags = (0 until fl.length()).joinToString(",") { fl.getString(it) },
                source = o.optString("source", "manual"),
                route = null, synced = true, reviewed = true,
                updatedAt = Iso.parse(o.optString("updatedAt")) ?: started,
            )
        }
    }

    /** GET /api/trips/:id/route → polyline (없으면 null) */
    suspend fun route(id: String): String? {
        val j = call("GET", "/api/trips/$id/route") as? JSONObject ?: return null
        return j.optString("polyline").takeIf { it.isNotBlank() && it != "null" }
    }

    suspend fun postConsent(termsVersion: String): Pair<String, Long?> {
        val j = call("POST", "/api/consents", JSONObject().put("termsVersion", termsVersion).put("kind", "location")) as JSONObject
        return j.optString("id") to Iso.parse(j.optString("agreedAt"))
    }

    suspend fun withdrawConsent() { call("DELETE", "/api/consents/location") }

    suspend fun notifications(): List<NoticeItem> {
        val a = call("GET", "/api/notifications") as? JSONArray ?: JSONArray()
        return (0 until a.length()).map {
            val o = a.getJSONObject(it)
            NoticeItem(o.optString("id"), o.optString("type"), o.optString("message"),
                Iso.parse(o.optString("createdAt")), Iso.parse(o.optString("readAt")))
        }
    }

    suspend fun markRead(ids: List<String>) {
        if (ids.isEmpty()) return
        call("POST", "/api/notifications/read", JSONObject().put("ids", JSONArray(ids)))
    }

    companion object {
        fun tripInput(t: TripEntity): JSONObject = JSONObject().apply {
            put("id", t.id); put("vehicleId", t.vehicleId); put("driverId", t.driverId)
            put("startedAt", Iso.format(t.startedAt))
            put("endedAt", t.endedAt?.let { Iso.format(it) } ?: JSONObject.NULL)
            put("distanceM", t.distanceM)
            put("odoStartKm", t.odoStartKm ?: JSONObject.NULL)
            put("odoEndKm", t.odoEndKm ?: JSONObject.NULL)
            put("purpose", t.purpose); put("memo", t.memo)
            put("startAddr", t.startAddr); put("endAddr", t.endAddr)
            put("startLat", t.startLat ?: JSONObject.NULL); put("startLng", t.startLng ?: JSONObject.NULL)
            put("endLat", t.endLat ?: JSONObject.NULL); put("endLng", t.endLng ?: JSONObject.NULL)
            put("pausedMs", t.pausedMs)
            put("source", t.source)
            t.route?.let { put("route", it) }
        }
    }
}
