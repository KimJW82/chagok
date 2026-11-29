package kr.jwstudio.chagok.geo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 터널·지하차도처럼 GPS가 끊긴 구간 보정 */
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

    @Test fun 굽은_터널은_속도x시간으로_늘려_준다() {
        // 실제 도로 2000m, 직선 1800m, 25m/s → 80초
        val a = drive(chord = 1800.0, gapSec = 80.0)
        assertEquals(750.0 + 2000.0 + 750.0, a.totalM.toDouble(), 10.0)
        assertEquals(200.0, a.gapExtraM, 10.0)
    }

    @Test fun 터널_안_정체는_직선의_1_2배까지만() {
        // 직선 2000m인데 5분 걸림(정체) → 25m/s×300초=7500m로 잡으면 안 됨
        val a = drive(chord = 2000.0, gapSec = 300.0)
        assertTrue("got ${a.totalM}", a.totalM <= 750 + 2400 + 750 + 5)
    }

    @Test fun 나올_때_느리면_느린_속도로_추정() {
        // 진입 25m/s, 출구 10m/s(신호 대기) → 10×80=800 < 직선 1500 → 직선 유지
        val a = drive(chord = 1500.0, gapSec = 80.0, vOut = 10f)
        assertEquals(0.0, a.gapExtraM, 1.0)
    }

    @Test fun 속도를_모르면_직선만() {
        val a = drive(chord = 1800.0, gapSec = 80.0, vIn = null, vOut = null)
        assertEquals(0.0, a.gapExtraM, 1.0)
        assertEquals(750.0 + 1800.0 + 750.0, a.totalM.toDouble(), 5.0)
    }

    @Test fun 짧은_끊김은_보정_안_함() {
        val a = drive(chord = 200.0, gapSec = 8.0)
        assertEquals(0, a.gapCount)
    }
}
