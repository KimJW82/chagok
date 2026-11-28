package kr.jwstudio.chagok.ui

import kr.jwstudio.chagok.data.Purpose
import kr.jwstudio.chagok.data.TripEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class StatsTest {
    private val zone = ZoneId.systemDefault()
    private fun at(d: LocalDate, h: Int = 9) = d.atTime(h, 0).atZone(zone).toInstant().toEpochMilli()
    private fun trip(id: String, d: LocalDate, m: Long, p: Purpose, ended: Boolean = true) =
        TripEntity(id = id, vehicleId = "v", driverId = "u", startedAt = at(d), endedAt = if (ended) at(d, 10) else null,
            distanceM = m, purpose = p.code)

    private val today = LocalDate.of(2026, 11, 29)

    @Test fun businessRatio_countsBusinessAndCommute() {
        val l = listOf(trip("a", today, 6000, Purpose.BUSINESS), trip("b", today, 2000, Purpose.COMMUTE), trip("c", today, 2000, Purpose.PERSONAL))
        assertEquals(80, Stats.businessRatio(l))
    }

    @Test fun businessRatio_nullWhenNoDistance() {
        assertNull(Stats.businessRatio(emptyList()))
        assertNull(Stats.businessRatio(listOf(trip("a", today, 5000, Purpose.BUSINESS, ended = false))))
    }

    @Test fun lastDays_endsTodayAndSumsPerDay() {
        val l = listOf(trip("a", today, 1000, Purpose.BUSINESS), trip("b", today, 500, Purpose.UNSET), trip("c", today.minusDays(6), 300, Purpose.BUSINESS),
            trip("d", today.minusDays(7), 999, Purpose.BUSINESS))
        val d = Stats.lastDays(l, today)
        assertEquals(7, d.size)
        assertEquals(today, d.last().first)
        assertEquals(1500L, d.last().second)
        assertEquals(300L, d.first().second)
    }

    @Test fun monthToDateDelta_comparesSameDays() {
        val l = listOf(trip("a", today, 10_000, Purpose.BUSINESS), trip("b", LocalDate.of(2026, 10, 3), 4_000, Purpose.BUSINESS),
            trip("c", LocalDate.of(2026, 10, 30), 99_000, Purpose.BUSINESS))
        assertEquals(6_000L, Stats.monthToDateDelta(l, today))
        assertNull(Stats.monthToDateDelta(listOf(trip("a", today, 1, Purpose.BUSINESS)), today))
    }

    @Test fun withRo_followsFinalConsonant() {
        assertEquals("업무로", withRo("업무"))
        assertEquals("출퇴근으로", withRo("출퇴근"))
        assertEquals("비업무로", withRo("비업무"))
        assertEquals("서울로", withRo("서울"))
    }

    @Test fun splashDrop_landsAndSettles() {
        assertEquals(-46f, dropY(0f), 0.01f)
        assertEquals(0f, dropY(0.5f), 0.01f)
        assertEquals(0f, dropY(1f), 0.01f)
        assertEquals(1f, dropAlpha(0.3f), 0.001f)
    }
}
