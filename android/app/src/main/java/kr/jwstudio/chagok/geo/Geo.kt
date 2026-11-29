package kr.jwstudio.chagok.geo

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.sqrt

/** 위치 한 점. timeMs = epoch ms, accuracyM = 수평 정확도(68%) 미터. */
data class GeoPoint(
    val lat: Double,
    val lng: Double,
    val timeMs: Long = 0L,
    val accuracyM: Float = 0f,
    val speedMps: Float? = null,
)

object Geo {
    /** 평균 지구 반지름(IUGG), 미터 */
    const val EARTH_RADIUS_M = 6_371_008.8

    /** 두 점 사이 대권 거리(미터). haversine. */
    fun haversineM(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val p1 = Math.toRadians(lat1)
        val p2 = Math.toRadians(lat2)
        val dp = p2 - p1
        val dl = Math.toRadians(lng2 - lng1)
        val a = sin(dp / 2).let { it * it } + cos(p1) * cos(p2) * sin(dl / 2).let { it * it }
        return 2 * EARTH_RADIUS_M * asin(min(1.0, sqrt(a)))
    }

    fun haversineM(a: GeoPoint, b: GeoPoint) = haversineM(a.lat, a.lng, b.lat, b.lng)
}

/**
 * 거르기 + 누적.
 *  - 정확도 [maxAccuracyM] 초과 점 제외
 *  - 직전 채택 점 대비 비현실적 속도([maxSpeedMps], 기본 70m/s ≈ 252km/h) 제외
 *  - 시간이 거꾸로/같은 점 제외
 *  - 정지 중 GPS 흔들림이 쌓이지 않도록, 기준점(anchor)에서 [minStepM] 이상 멀어졌을 때만 거리를 더한다.
 *    (기준점은 그때만 옮기므로, 천천히 움직여도 결국 쌓인다)
 * 누적 거리는 미터 정수로 내보낸다.
 */
class DistanceAccumulator(
    private val maxAccuracyM: Float = 50f,
    private val maxSpeedMps: Double = 70.0,
    private val minStepM: Double = 8.0,
    private val gapSec: Double = 15.0,
    private val gapMinM: Double = 150.0,
    private val gapMaxRatio: Double = 1.2,
) {
    enum class Verdict { FIRST, MOVED, STILL, BAD_ACCURACY, BAD_SPEED, BAD_TIME }

    /** 마지막으로 거리를 더한 기준점 */
    var anchor: GeoPoint? = null
        private set
    /** 마지막으로 채택한 점(속도 검사용) */
    var lastAccepted: GeoPoint? = null
        private set
    private var totalExact = 0.0

    val totalM: Long get() = totalExact.roundToLong()

    /** 저장된 운행을 이어서 기록할 때: 누적 거리와 마지막 점으로 복원 */
    fun restore(totalM: Long, last: GeoPoint?) {
        totalExact = totalM.toDouble()
        anchor = last
        lastAccepted = last
    }

    /** 일시정지 후 재개: 정지 동안 움직인 거리는 잇지 않는다 */
    fun breakSegment() {
        anchor = null
        lastAccepted = null
    }

    fun offer(p: GeoPoint): Verdict {
        if (p.accuracyM <= 0f || p.accuracyM > maxAccuracyM) return Verdict.BAD_ACCURACY
        val last = lastAccepted
        if (last == null) {
            anchor = p; lastAccepted = p
            return Verdict.FIRST
        }
        val dt = (p.timeMs - last.timeMs) / 1000.0
        if (dt <= 0.0) return Verdict.BAD_TIME
        val dLast = Geo.haversineM(last, p)
        // 정확도 반경만큼은 오차로 보고 속도 계산에서 빼 준다(짧은 간격의 튐에 너그럽게)
        val slack = (last.accuracyM + p.accuracyM).toDouble()
        val implied = max(0.0, dLast - slack) / dt
        if (implied > maxSpeedMps) return Verdict.BAD_SPEED
        lastAccepted = p
        val a = anchor ?: run { anchor = p; return Verdict.FIRST }
        val d = Geo.haversineM(a, p)
        // 정확도가 나쁘고(15m 초과) 폰이 속도를 못 재거나 1m/s 미만이면 '정지 중 흔들림'으로 본다.
        // 기준점은 그대로 두므로, 다시 잘 잡히면 그동안 실제로 움직인 거리는 직선으로 이어 붙는다.
        val sp = p.speedMps
        if (p.accuracyM > 15f && (sp == null || sp < 1f)) return Verdict.STILL
        // 정확도 반경 전체를 흔들림으로 본다(실내·정차 중 정확도 20m대 튐이 쌓이던 문제: 폰 정지 5분에 178m).
        // 주행 중 야외 정확도는 3~8m라 기준 8m가 그대로 적용된다.
        val step = max(minStepM, min(max(p.accuracyM, a.accuracyM).toDouble(), 35.0))
        return if (d >= step) {
            totalExact += gapCorrected(a, last, p, d)
            anchor = p
            Verdict.MOVED
        } else Verdict.STILL
    }

    /** GPS 끊김(터널·지하차도) 보정으로 더한 거리(미터)와 구간 수. 화면 표시·검증용 */
    var gapExtraM = 0.0
        private set
    var gapCount = 0
        private set

    /**
     * 터널처럼 위치가 [gapSec]초 넘게 안 들어오다가 [gapMinM]m 이상 떨어진 곳에서 다시 잡히면,
     * 직선 거리 d 대신 '끊기기 직전·다시 잡힌 직후 속도 중 느린 쪽 × 끊긴 시간'으로 추정한다.
     * 터널 안 정체로 과대 추정되지 않게 직선의 [gapMaxRatio]배를 넘지 않고, 직선보다 짧게도 잡지 않는다.
     * 속도를 모르면 직선 거리만 쓴다(기존 동작).
     */
    private fun gapCorrected(a: GeoPoint, last: GeoPoint, p: GeoPoint, d: Double): Double {
        val gap = (p.timeMs - last.timeMs) / 1000.0
        if (gap < gapSec || d < gapMinM) return d
        gapCount++
        val vBefore = last.speedMps?.takeIf { it > 2f } ?: return d
        val vAfter = p.speedMps?.takeIf { it > 2f } ?: return d
        val span = (p.timeMs - a.timeMs) / 1000.0
        val est = min(vBefore, vAfter) * span
        val corrected = est.coerceIn(d, d * gapMaxRatio)
        gapExtraM += corrected - d
        return corrected
    }

    companion object {
        fun accepted(v: Verdict) = v == Verdict.FIRST || v == Verdict.MOVED || v == Verdict.STILL
    }
}

/** Google Encoded Polyline (precision 5) */
object Polyline {
    fun encode(points: List<Pair<Double, Double>>, precision: Int = 5): String {
        val factor = Math.pow(10.0, precision.toDouble())
        val sb = StringBuilder()
        var pLat = 0L
        var pLng = 0L
        for ((lat, lng) in points) {
            val la = Math.round(lat * factor)
            val ln = Math.round(lng * factor)
            enc(la - pLat, sb); enc(ln - pLng, sb)
            pLat = la; pLng = ln
        }
        return sb.toString()
    }

    private fun enc(v: Long, sb: StringBuilder) {
        var s = v shl 1
        if (v < 0) s = s.inv()
        while (s >= 0x20) {
            sb.append(((0x20L or (s and 0x1f)) + 63).toInt().toChar())
            s = s shr 5
        }
        sb.append((s + 63).toInt().toChar())
    }

    fun decode(str: String, precision: Int = 5): List<Pair<Double, Double>> {
        val factor = Math.pow(10.0, precision.toDouble())
        val out = ArrayList<Pair<Double, Double>>()
        var i = 0
        var lat = 0L
        var lng = 0L
        while (i < str.length) {
            val r1 = dec(str, i); lat += r1.first; i = r1.second
            if (i >= str.length) break
            val r2 = dec(str, i); lng += r2.first; i = r2.second
            out.add(lat / factor to lng / factor)
        }
        return out
    }

    private fun dec(s: String, start: Int): Pair<Long, Int> {
        var i = start
        var result = 0L
        var shift = 0
        var b: Int
        do {
            b = s[i++].code - 63
            result = result or ((b and 0x1f).toLong() shl shift)
            shift += 5
        } while (b >= 0x20 && i < s.length)
        val v = if (result and 1L != 0L) (result shr 1).inv() else result shr 1
        return v to i
    }
}

/** Douglas–Peucker 단순화. 허용 오차는 미터(국지 평면 근사). 처음·끝 점은 항상 남긴다. */
object Simplify {
    fun douglasPeucker(points: List<Pair<Double, Double>>, toleranceM: Double): List<Pair<Double, Double>> {
        if (points.size < 3) return points
        val lat0 = Math.toRadians(points.map { it.first }.average())
        val mPerDegLat = Math.PI / 180 * Geo.EARTH_RADIUS_M
        val mPerDegLng = mPerDegLat * cos(lat0)
        val xy = points.map { (it.second * mPerDegLng) to (it.first * mPerDegLat) }
        val keep = BooleanArray(points.size)
        keep[0] = true; keep[points.lastIndex] = true
        val stack = ArrayDeque<Pair<Int, Int>>()
        stack.addLast(0 to points.lastIndex)
        while (stack.isNotEmpty()) {
            val (s, e) = stack.removeLast()
            if (e - s < 2) continue
            var maxD = -1.0
            var idx = -1
            for (k in s + 1 until e) {
                val d = segDist(xy[k], xy[s], xy[e])
                if (d > maxD) { maxD = d; idx = k }
            }
            if (maxD > toleranceM) {
                keep[idx] = true
                stack.addLast(s to idx); stack.addLast(idx to e)
            }
        }
        return points.filterIndexed { i, _ -> keep[i] }
    }

    private fun segDist(p: Pair<Double, Double>, a: Pair<Double, Double>, b: Pair<Double, Double>): Double {
        val dx = b.first - a.first
        val dy = b.second - a.second
        val len2 = dx * dx + dy * dy
        if (len2 == 0.0) return Math.hypot(p.first - a.first, p.second - a.second)
        var t = ((p.first - a.first) * dx + (p.second - a.second) * dy) / len2
        t = t.coerceIn(0.0, 1.0)
        return Math.hypot(p.first - (a.first + t * dx), p.second - (a.second + t * dy))
    }
}
