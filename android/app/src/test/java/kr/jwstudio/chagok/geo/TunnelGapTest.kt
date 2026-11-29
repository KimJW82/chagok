package kr.jwstudio.chagok.geo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 터널·지하차도처럼 GPS가 끊긴 구간.
 * 실측(2026-11-29 주행 3건, 끊김 14곳): 곧은 터널은 직선 ≈ 도로 → 직선을 그대로 더하고 구간만 센다.
 * 굽은 지하도로 보정은 운행 종료 후 도로 경로 길이로 따로 한다.
 */
class TunnelGapTest {
    private val mPerDegLat = 111_195.0

    /** 북쪽으로 m 미터, sec 초, 속도 v(m/s) */
    private fun pt(m: Double, sec: Double, v: Float?, acc: Float = 5f) =
        GeoPoint(37.0 + m / mPerDegLat, 127.0, (sec * 1000).toLong(), acc, v)

    /** 진입 전 30초(25m/s) → 끊김 gapSec초 → 출구에서 chord 만큼 떨어져 다시 잡힘 → 이후 30초 */
    private fun drive(chord: Double, gapSec: Double, vIn: Float? = 25f, vOut: Float? = 25f): DistanceAccumulator {
        val acc = DistanceAccumulator()
        for (s in 0..30) acc.offer(pt(s * 25.0, s.toDouble(), vIn))
        val exitM = 750.0 + chord
        val t0 = 30.0 + gapSec
        for (s in 0..30) acc.offer(pt(exitM + s * 25.0, t0 + s, vOut))
        return acc
    }

    @Test fun 곧은_터널은_직선과_같다() {
        val a = drive(chord = 2000.0, gapSec = 80.0)
        assertEquals(750.0 + 2000.0 + 750.0, a.totalM.toDouble(), 5.0)
        assertEquals(1, a.gapCount)
        assertEquals(0.0, a.gapExtraM, 1.0)
    }

    @Test fun 터널_안_정체로_오래_끊겨도_부풀리지_않는다() {
        val a = drive(chord = 2000.0, gapSec = 300.0)
        assertEquals(750.0 + 2000.0 + 750.0, a.totalM.toDouble(), 5.0)
    }

    @Test fun 속도를_몰라도_직선으로_이어_붙인다() {
        val a = drive(chord = 1800.0, gapSec = 80.0, vIn = null, vOut = null)
        assertEquals(0.0, a.gapExtraM, 1.0)
        assertEquals(750.0 + 1800.0 + 750.0, a.totalM.toDouble(), 5.0)
    }

    @Test fun 짧은_끊김은_보정_안_함() {
        val a = drive(chord = 200.0, gapSec = 8.0)
        assertEquals(0, a.gapCount)
    }
}
