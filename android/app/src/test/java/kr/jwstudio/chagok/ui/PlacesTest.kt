package kr.jwstudio.chagok.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlacesTest {
    @Test fun jibunAddressGivesDong() {
        assertEquals("풍덕천동", Places.short("대한민국 경기도 용인시 수지구 풍덕천동 554-1"))
        assertEquals("역삼동", Places.short("서울특별시 강남구 역삼동 737"))
        assertEquals("종로1가", Places.short("서울특별시 종로구 종로1가 1"))
        assertEquals("풍덕천2동", Places.short("용인시 수지구 풍덕천2동 1114"))
    }

    @Test fun roadAddressFallsBackToGu() {
        assertEquals("중구", Places.short("서울특별시 중구 세종대로 110"))
        assertEquals("분당구", Places.short("경기도 성남시 분당구 판교역로 166"))
        assertEquals("화성시", Places.short("경기도 화성시 동탄대로 1"))
    }

    @Test fun routeLine() {
        assertEquals("풍덕천동 → 역삼동", Places.route("경기도 용인시 수지구 풍덕천동 554-1", "서울특별시 강남구 역삼동 737"))
        assertEquals("역삼동 안에서", Places.route("서울 강남구 역삼동 1", "서울 강남구 역삼동 2"))
        assertNull(Places.route("", ""))
    }
}
