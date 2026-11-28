package kr.jwstudio.chagok.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OdometerSuggestTest {
    @Test fun addsGpsDistanceFlooredToTenthKm() {
        // 1,268 m → 1.2 km (화면 주행거리계와 같은 내림)
        assertEquals(45211.9, Repository.suggestOdoEnd(45210.7, 1_268)!!, 1e-9)
        assertEquals(18634.2, Repository.suggestOdoEnd(18634.2, 99)!!, 1e-9)
        assertEquals(18635.6, Repository.suggestOdoEnd(18634.2, 1_429)!!, 1e-9)
    }

    @Test fun noStartValueMeansNoSuggestion() {
        assertNull(Repository.suggestOdoEnd(null, 5_000))
    }

    @Test fun normalizeServerUrl() {
        assertEquals("https://api.example.com", Repository.normalizeUrl(" api.example.com/ "))
        assertEquals("http://10.0.2.2:8787", Repository.normalizeUrl("http://10.0.2.2:8787/"))
    }
}
