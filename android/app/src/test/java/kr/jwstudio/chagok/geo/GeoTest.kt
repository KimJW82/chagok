package kr.jwstudio.chagok.geo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeoTest {

    @Test fun haversine_oneDegreeLatitude() {
        // 위도 1도 = πR/180 ≈ 111,195 m
        val d = Geo.haversineM(37.0, 127.0, 38.0, 127.0)
        assertEquals(111_195.0, d, 5.0)
    }

    @Test fun haversine_seoulCityHallToBusanCityHall() {
        // 서울시청(37.5663, 126.9779) ↔ 부산시청(35.1798, 129.0750) 직선 약 325 km
        val d = Geo.haversineM(37.5663, 126.9779, 35.1798, 129.0750)
        assertEquals(325_000.0, d, 2_000.0)
    }

    @Test fun haversine_samePointIsZero_andSymmetric() {
        assertEquals(0.0, Geo.haversineM(37.4, 127.1, 37.4, 127.1), 1e-9)
        val a = Geo.haversineM(37.4, 127.1, 37.41, 127.12)
        val b = Geo.haversineM(37.41, 127.12, 37.4, 127.1)
        assertEquals(a, b, 1e-9)
    }
}

class DistanceAccumulatorTest {
    private val base = 1_700_000_000_000L
    /** 위도 방향으로 meters 만큼 떨어진 점 */
    private fun north(m: Double, sec: Int, acc: Float = 5f) =
        GeoPoint(37.5 + m / 111_195.0, 127.0, base + sec * 1000L, acc)

    @Test fun rejectsPoorAccuracy() {
        val acc = DistanceAccumulator()
        assertEquals(DistanceAccumulator.Verdict.BAD_ACCURACY, acc.offer(north(0.0, 0, acc = 51f)))
        assertEquals(DistanceAccumulator.Verdict.BAD_ACCURACY, acc.offer(north(0.0, 0, acc = 0f)))
        assertEquals(DistanceAccumulator.Verdict.FIRST, acc.offer(north(0.0, 0, acc = 50f)))
        assertEquals(0L, acc.totalM)
    }

    @Test fun accumulatesStraightDriveInWholeMeters() {
        val acc = DistanceAccumulator()
        // 10 m/s(36km/h)로 100초 = 1,000 m
        for (s in 0..100) acc.offer(north(s * 10.0, s))
        assertEquals(1000L, acc.totalM)
    }

    @Test fun rejectsTeleportJump() {
        val acc = DistanceAccumulator()
        acc.offer(north(0.0, 0))
        acc.offer(north(10.0, 1))
        // 1초 만에 2km 튐 → 제외
        assertEquals(DistanceAccumulator.Verdict.BAD_SPEED, acc.offer(north(2_010.0, 2)))
        acc.offer(north(20.0, 3))
        assertEquals(20L, acc.totalM)
    }

    @Test fun rejectsTimeGoingBackwards() {
        val acc = DistanceAccumulator()
        acc.offer(north(0.0, 10))
        assertEquals(DistanceAccumulator.Verdict.BAD_TIME, acc.offer(north(10.0, 10)))
        assertEquals(DistanceAccumulator.Verdict.BAD_TIME, acc.offer(north(10.0, 5)))
    }

    @Test fun parkedJitterDoesNotAccumulate() {
        val acc = DistanceAccumulator()
        acc.offer(north(0.0, 0, acc = 10f))
        // 정지 상태에서 ±4m 흔들림 10분
        for (s in 1..600) acc.offer(north(if (s % 2 == 0) 4.0 else -4.0, s, acc = 10f))
        assertEquals(0L, acc.totalM)
    }

    @Test fun indoorDriftWithPoorAccuracyDoesNotAccumulate() {
        // 실제 폰(책상 위 5분): 정확도 16~25m, 점끼리 ±10~20m 튐 → 예전엔 178m 쌓임
        val acc = DistanceAccumulator()
        val rnd = java.util.Random(7)
        for (s in 0..300 step 5) acc.offer(north(rnd.nextGaussian() * 9.0, s, acc = 16f + rnd.nextFloat() * 9f))
        assertTrue("got ${acc.totalM}", acc.totalM <= 40L)
    }

    @Test fun drivingWithGoodAccuracyStillCounts() {
        // 시속 36km(10m/s) 2분, 정확도 5m → 약 1200m
        val acc = DistanceAccumulator()
        for (s in 0..120) acc.offer(north(s * 10.0, s, acc = 5f))
        assertTrue("got ${acc.totalM}", acc.totalM in 1180L..1200L)
    }

    @Test fun poorAccuracyButMovingStillCounts() {
        // 도심 빌딩 사이: 정확도 20m지만 GPS 속도 10m/s → 거리는 쌓여야 함
        val acc = DistanceAccumulator()
        for (s in 0..60) acc.offer(GeoPoint(37.0 + s * 10.0 / 111_195.0, 127.0, s * 1000L, 20f, 10f))
        assertTrue("got ${acc.totalM}", acc.totalM in 560L..600L)
    }

    @Test fun slowCreepEventuallyCounts() {
        val acc = DistanceAccumulator()
        // 1 m/s로 60초 = 60 m (한 번에 8m 이상 쌓일 때마다 반영)
        for (s in 0..60) acc.offer(north(s * 1.0, s))
        assertTrue("got ${acc.totalM}", acc.totalM in 56L..60L)
    }

    @Test fun pauseBreaksSegment() {
        val acc = DistanceAccumulator()
        acc.offer(north(0.0, 0)); acc.offer(north(100.0, 10))
        assertEquals(100L, acc.totalM)
        acc.breakSegment()
        // 일시정지 동안 5km 이동 후 재개 → 그 구간은 더하지 않는다
        acc.offer(north(5_100.0, 600)); acc.offer(north(5_200.0, 610))
        assertEquals(200L, acc.totalM)
    }

    @Test fun restoreContinuesFromSavedState() {
        val acc = DistanceAccumulator()
        acc.restore(1234L, north(0.0, 0))
        acc.offer(north(50.0, 5))
        assertEquals(1284L, acc.totalM)
    }
}

class PolylineTest {
    @Test fun encode_googleReferenceExample() {
        // https://developers.google.com/maps/documentation/utilities/polylinealgorithm
        val pts = listOf(38.5 to -120.2, 40.7 to -120.95, 43.252 to -126.453)
        assertEquals("_p~iF~ps|U_ulLnnqC_mqNvxq`@", Polyline.encode(pts))
    }

    @Test fun encode_singlePointAndEmpty() {
        assertEquals("", Polyline.encode(emptyList()))
        assertEquals("_p~iF~ps|U", Polyline.encode(listOf(38.5 to -120.2)))
    }

    @Test fun decode_roundTripKoreanCoords() {
        val pts = listOf(37.56630 to 126.97790, 37.56702 to 126.98011, 37.55001 to 127.00012, 35.17980 to 129.07500)
        val back = Polyline.decode(Polyline.encode(pts))
        assertEquals(pts.size, back.size)
        pts.zip(back).forEach { (a, b) ->
            assertEquals(a.first, b.first, 1e-5)
            assertEquals(a.second, b.second, 1e-5)
        }
    }

    @Test fun decode_reference() {
        val back = Polyline.decode("_p~iF~ps|U_ulLnnqC_mqNvxq`@")
        assertEquals(3, back.size)
        assertEquals(43.252, back[2].first, 1e-6)
        assertEquals(-126.453, back[2].second, 1e-6)
    }
}

class SimplifyTest {
    @Test fun straightLineCollapsesToEnds() {
        val pts = (0..100).map { 37.5 + it * 0.0001 to 127.0 }
        val s = Simplify.douglasPeucker(pts, 5.0)
        assertEquals(2, s.size)
        assertEquals(pts.first(), s.first()); assertEquals(pts.last(), s.last())
    }

    @Test fun keepsCorner() {
        val leg1 = (0..50).map { 37.5 + it * 0.0001 to 127.0 }
        val leg2 = (1..50).map { 37.505 to 127.0 + it * 0.0001 }
        val s = Simplify.douglasPeucker(leg1 + leg2, 5.0)
        assertEquals(3, s.size)
        assertEquals(37.505, s[1].first, 1e-9)
        assertEquals(127.0, s[1].second, 1e-9)
    }

    @Test fun smallWobbleRemoved_largeKept() {
        val pts = listOf(37.5 to 127.0, 37.50001 to 127.0005, 37.5 to 127.001) // ~1m 흔들림
        assertEquals(2, Simplify.douglasPeucker(pts, 5.0).size)
        val pts2 = listOf(37.5 to 127.0, 37.5002 to 127.0005, 37.5 to 127.001) // ~22m 꺾임
        assertEquals(3, Simplify.douglasPeucker(pts2, 5.0).size)
    }

    @Test fun shortInputsUnchanged() {
        assertEquals(1, Simplify.douglasPeucker(listOf(1.0 to 2.0), 5.0).size)
        assertEquals(2, Simplify.douglasPeucker(listOf(1.0 to 2.0, 1.1 to 2.1), 5.0).size)
    }
}
