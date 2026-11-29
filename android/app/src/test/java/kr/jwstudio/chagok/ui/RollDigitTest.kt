package kr.jwstudio.chagok.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** 굴러가는 숫자가 멈춘 상태에서 정확한 숫자를 보여 주는지 (198,800 → 298,800 버그 재발 방지) */
class RollDigitTest {
    /** 멈춘 화면에 보이는 문자열: 칸마다 넘어간 정도가 0이어야 하고 숫자가 맞아야 함 */
    private fun rendered(v: Double, intLen: Int, decimals: Int = 1): String {
        val pow10 = Math.pow(10.0, decimals.toDouble())
        val total = intLen + decimals
        val sb = StringBuilder()
        for (i in 0 until total) {
            val p = total - 1 - i
            val (d, f) = rollDigit(v, pow10, p, i == total - 1)
            assertEquals("칸 $i 가 숫자 사이에 걸려 있음 (값 $v)", 0f, f, 1e-3f)
            if (i == intLen) sb.append('.')
            sb.append(d)
        }
        return sb.toString()
    }

    @Test fun 수석님_차량_198800() = assertEquals("198800.0", rendered(198800.0, 6))
    @Test fun 아랫자리_9가_많아도_정확() {
        assertEquals("189999.9", rendered(189999.9, 6))
        assertEquals("099999.0", rendered(99999.0, 6))
        assertEquals("228000.0", rendered(228000.0, 6))
        assertEquals("012345.6", rendered(12345.6, 6))
    }
    @Test fun 부동소수_오차() = assertEquals("000.3", rendered(0.1 + 0.2, 3))

    @Test fun 올림은_마지막_한_칸에서만() {
        // 199999.95 : 마지막 칸이 9→0 절반 → 모든 윗자리도 절반 굴러감
        val pow10 = 10.0
        val (d5, f5) = rollDigit(199999.95, pow10, 6, false)
        assertEquals(1, d5); assertEquals(0.5f, f5, 0.02f)
        // 198800.05 : 윗자리는 전혀 굴러가지 않음
        val (d, f) = rollDigit(198800.05, pow10, 6, false)
        assertEquals(1, d); assertEquals(0f, f, 1e-4f)
    }
}
