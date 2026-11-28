package kr.jwstudio.chagok.ui

/**
 * 전체 주소를 목록용으로 짧게: 동·읍·면(없으면 구·군·시) 한 단어.
 * 예) "대한민국 경기도 용인시 수지구 풍덕천동 554-1" → "풍덕천동"
 *     "서울특별시 중구 세종대로 110" → "중구"
 * 전체 주소는 상세 화면에서만 보여 준다.
 */
object Places {
    private val dong = Regex("^[가-힣]+[0-9]*[가-힣]*(동|읍|면|리)$")
    private val gaDong = Regex("^[가-힣]+[0-9]+가$") // 종로1가, 을지로3가
    private val gu = Regex("^[가-힣]+(구|군)$")
    private val si = Regex("^[가-힣]+시$")

    fun short(addr: String): String? {
        val words = addr.replace(",", " ").split(' ').map { it.trim() }.filter { it.isNotEmpty() && it != "대한민국" }
        if (words.isEmpty()) return null
        words.lastOrNull { dong.matches(it) || gaDong.matches(it) }?.let { return it }
        words.lastOrNull { gu.matches(it) }?.let { return it }
        words.lastOrNull { si.matches(it) }?.let { return it }
        return words.take(2).joinToString(" ")
    }

    /** "풍덕천동 → 역삼동" (같은 동이면 한 번만) */
    fun route(startAddr: String, endAddr: String): String? {
        val a = short(startAddr); val b = short(endAddr)
        return when {
            a != null && b != null -> if (a == b) "$a 안에서" else "$a → $b"
            a != null -> "$a 출발"
            b != null -> "$b 도착"
            else -> null
        }
    }
}
