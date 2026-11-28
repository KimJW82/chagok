package kr.jwstudio.chagok.ui

import kr.jwstudio.chagok.data.Purpose
import kr.jwstudio.chagok.data.TripEntity
import java.time.LocalDate
import java.time.YearMonth

/** 화면 숫자 계산(순수 함수 — 단위 시험 대상). 끝난 운행만 센다. */
object Stats {
    private fun done(trips: List<TripEntity>) = trips.filter { it.endedAt != null }

    fun inMonth(trips: List<TripEntity>, month: YearMonth) = done(trips).filter { YearMonth.from(dayKey(it.startedAt)) == month }

    /** 업무사용비율(%): (일반 업무 + 출·퇴근) / 전체. 거리 0이면 null */
    fun businessRatio(trips: List<TripEntity>): Int? {
        val list = done(trips)
        val total = list.sumOf { it.distanceM }
        if (total <= 0) return null
        val work = list.filter { it.purposeEnum == Purpose.BUSINESS || it.purposeEnum == Purpose.COMMUTE }.sumOf { it.distanceM }
        return Math.round(work * 100.0 / total).toInt()
    }

    /** today 를 끝으로 하는 n일의 (날짜, 미터) */
    fun lastDays(trips: List<TripEntity>, today: LocalDate, n: Int = 7): List<Pair<LocalDate, Long>> {
        val by = done(trips).groupBy { dayKey(it.startedAt) }
        return (n - 1 downTo 0).map { k -> val d = today.minusDays(k.toLong()); d to (by[d]?.sumOf { it.distanceM } ?: 0L) }
    }

    /** 이번 달 오늘까지 vs 지난달 같은 날까지(미터 차이). 지난달 기록이 없으면 null */
    fun monthToDateDelta(trips: List<TripEntity>, today: LocalDate): Long? {
        val cur = inMonth(trips, YearMonth.from(today)).filter { dayKey(it.startedAt).dayOfMonth <= today.dayOfMonth }.sumOf { it.distanceM }
        val prevList = inMonth(trips, YearMonth.from(today).minusMonths(1)).filter { dayKey(it.startedAt).dayOfMonth <= today.dayOfMonth }
        if (prevList.isEmpty()) return null
        return cur - prevList.sumOf { it.distanceM }
    }

    /** 목적별 거리 */
    fun byPurpose(trips: List<TripEntity>): Map<Purpose, Long> {
        val list = done(trips)
        return Purpose.entries.associateWith { p -> list.filter { it.purposeEnum == p }.sumOf { it.distanceM } }
    }
}
