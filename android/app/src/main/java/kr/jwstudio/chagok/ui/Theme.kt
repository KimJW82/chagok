package kr.jwstudio.chagok.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kr.jwstudio.chagok.R
import java.text.DecimalFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// ---------- 색 (DESIGN.md · design/tokens.css 와 같은 값 — check_tokens.py 가 검사) ----------
// 세계: 따뜻한 무채색(뼈색 바탕) + 차콜 + 주황 하나. 빛(글로우)은 그래프 표식에만.
object Palette {
    val Bone = Color(0xFFEEECE7)         // 바탕
    val Card = Color(0xFFF7F6F2)         // 카드 면
    val Ink = Color(0xFF1F1E1B)          // 잉크·차콜(주 버튼 면)
    val Sub = Color(0xFF77736B)          // 보조 글자
    val Muted = Color(0xFF8A867D)        // 더 옅은 보조(라벨)
    val Line = Color(0xFFE2DFD8)         // 구분선
    val Track = Color(0xFFE7E4DD)        // 막대·태그 바탕
    val Orange = Color(0xFFE8692E)       // 강조(밝은 면 위)
    val OrangeBright = Color(0xFFFF7A3D) // 어두운 히어로 위 주황
    val OrangeCream = Color(0xFFFFC59E)  // 어두운 히어로 위 크림 주황
    val TagBg = Color(0xFFFBE3D6)        // 미선택 태그 면
    val TagInk = Color(0xFFB4471A)       // 미선택 태그 글자
    val Danger = Color(0xFFB42318)       // 오류·삭제
    val PersonalTone = Color(0xFFCFCAC0) // 비업무 계열(막대)

    // 어두운 히어로 카드·기록 화면 (테마와 관계없이 같은 값)
    val Hero1 = Color(0xFF34312C)
    val Hero2 = Color(0xFF22211E)
    val Night = Color(0xFF171614)        // 스플래시·기록 화면 바탕
    val HeroLine = Color(0xFF3B3833)     // 히어로 위 트랙·막대
    val HeroSub = Color(0xFFA8A39A)      // 히어로 위 보조 글자
    val HeroMuted = Color(0xFF8F8A80)
    val DrumGap = Color(0xFF0E0D0C)      // 주행거리계 드럼 하우징
    val PlateCorp = Color(0xFFC5D84F)    // 법인 연두색 번호판(실물 색)

    // 다크
    val DBg = Color(0xFF151412)
    val DSurface = Color(0xFF1F1E1B)
    val DText = Color(0xFFEEECE7)
    val DSub = Color(0xFFA8A39A)
    val DLine = Color(0xFF2E2C28)
    val DTrack = Color(0xFF2A2824)
    val DOrange = Color(0xFFFF7A3D)

    /** 어두운 히어로 카드 면: 오른쪽 위에서 퍼지는 방사 그라데이션 (이 카드·기록 화면에만) */
    fun heroBrush(w: Float, h: Float) = Brush.radialGradient(
        0f to Hero1, 0.55f to Hero2, 1f to Night,
        center = Offset(w * 0.9f, 0f), radius = maxOf(w, h, 1f) * 1.2f,
    )
}

/** Material 역할에 없는 브랜드 색 */
@Immutable
data class ChagokColors(
    val accent: Color,       // 주황(밝은 면 위 / 다크에선 밝은 주황)
    val card: Color,         // 카드 면
    val track: Color,        // 막대·태그 바탕
    val sub: Color,          // 보조 글자
    val tagBg: Color,
    val tagInk: Color,
    val pill: Color,         // 주 버튼(알약) 면
    val onPill: Color,
    val business: Color,
    val commute: Color,
    val personal: Color,
    val dark: Boolean,
)

val LocalChagok = staticCompositionLocalOf {
    ChagokColors(Palette.Orange, Palette.Card, Palette.Track, Palette.Sub, Palette.TagBg, Palette.TagInk,
        Palette.Ink, Color.White, Palette.Orange, Palette.Ink, Palette.PersonalTone, false)
}

private val Light: ColorScheme = lightColorScheme(
    primary = Palette.Ink, onPrimary = Color.White,
    primaryContainer = Palette.Track, onPrimaryContainer = Palette.Ink,
    secondary = Palette.Orange, onSecondary = Color.White,
    secondaryContainer = Palette.TagBg, onSecondaryContainer = Palette.TagInk,
    tertiary = Palette.Orange, onTertiary = Color.White,
    background = Palette.Bone, onBackground = Palette.Ink,
    surface = Palette.Bone, onSurface = Palette.Ink,
    surfaceVariant = Palette.Track, onSurfaceVariant = Palette.Sub,
    surfaceContainerLowest = Color.White, surfaceContainerLow = Palette.Card,
    surfaceContainer = Palette.Card, surfaceContainerHigh = Palette.Card,
    surfaceContainerHighest = Palette.Track,
    surfaceBright = Palette.Card, surfaceDim = Palette.Track,
    outline = Color(0xFFB3AFA6), outlineVariant = Palette.Line,
    error = Palette.Danger, onError = Color.White,
    errorContainer = Color(0xFFFBE4DF), onErrorContainer = Color(0xFF5C1209),
    inverseSurface = Palette.Ink, inverseOnSurface = Palette.Bone, inversePrimary = Palette.OrangeBright,
    scrim = Color.Black,
)

private val Dark: ColorScheme = darkColorScheme(
    primary = Palette.DText, onPrimary = Palette.DBg,
    primaryContainer = Palette.DTrack, onPrimaryContainer = Palette.DText,
    secondary = Palette.DOrange, onSecondary = Palette.Night,
    secondaryContainer = Color(0xFF3A241A), onSecondaryContainer = Palette.OrangeCream,
    tertiary = Palette.DOrange, onTertiary = Palette.Night,
    background = Palette.DBg, onBackground = Palette.DText,
    surface = Palette.DBg, onSurface = Palette.DText,
    surfaceVariant = Palette.DTrack, onSurfaceVariant = Palette.DSub,
    surfaceContainerLowest = Color(0xFF100F0E), surfaceContainerLow = Palette.DSurface,
    surfaceContainer = Palette.DSurface, surfaceContainerHigh = Color(0xFF262421),
    surfaceContainerHighest = Palette.DTrack,
    surfaceBright = Color(0xFF2B2926), surfaceDim = Palette.DBg,
    outline = Color(0xFF6B675F), outlineVariant = Palette.DLine,
    error = Color(0xFFFF8A75), onError = Color(0xFF3A0B04),
    errorContainer = Color(0xFF4A1A12), onErrorContainer = Color(0xFFFFDAD3),
    inverseSurface = Palette.DText, inverseOnSurface = Palette.DBg, inversePrimary = Palette.Ink,
    scrim = Color.Black,
)

// ---------- 글꼴: Pretendard Variable 하나 ----------
@OptIn(ExperimentalTextApi::class)
val Pretendard = FontFamily(
    Font(R.font.pretendard_variable, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.pretendard_variable, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
    Font(R.font.pretendard_variable, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
    Font(R.font.pretendard_variable, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
    Font(R.font.pretendard_variable, FontWeight.ExtraBold, variationSettings = FontVariation.Settings(FontVariation.weight(800))),
)

/** 한국어는 어절 단위 줄바꿈(Android 14+) */
private val KoreanBreak = LineBreak.Paragraph.copy(wordBreak = LineBreak.WordBreak.Phrase)

private fun ts(size: Int, w: FontWeight, lh: Float = 1.45f, track: Float = 0f) =
    TextStyle(fontFamily = Pretendard, fontWeight = w, fontSize = size.sp, lineHeight = (size * lh).sp, letterSpacing = track.sp,
        lineBreak = KoreanBreak, localeList = LocaleList("ko-KR"))

// 제목은 음수 자간(시안 A4: 24px / -0.7px)
private val Type = Typography(
    displayLarge = ts(46, FontWeight.Bold, 1.1f, -1.8f).copy(fontFeatureSettings = "tnum"),
    displayMedium = ts(34, FontWeight.Bold, 1.15f, -1.0f),
    displaySmall = ts(28, FontWeight.Bold, 1.2f, -0.8f),
    headlineLarge = ts(28, FontWeight.Bold, 1.25f, -0.8f),
    headlineMedium = ts(24, FontWeight.Bold, 1.3f, -0.7f),
    headlineSmall = ts(20, FontWeight.Bold, 1.35f, -0.5f),
    titleLarge = ts(18, FontWeight.SemiBold, 1.35f, -0.4f),
    titleMedium = ts(16, FontWeight.SemiBold, 1.4f, -0.2f),
    titleSmall = ts(14, FontWeight.SemiBold, 1.4f),
    bodyLarge = ts(16, FontWeight.Normal, 1.55f),
    bodyMedium = ts(14, FontWeight.Normal, 1.5f),
    bodySmall = ts(12, FontWeight.Normal, 1.45f),
    labelLarge = ts(16, FontWeight.Bold, 1.3f, -0.2f),
    labelMedium = ts(14, FontWeight.SemiBold, 1.3f),
    labelSmall = ts(12, FontWeight.Medium, 1.3f),
)

/** 숫자는 항상 tabular */
val Tnum = TextStyle(fontFeatureSettings = "tnum")

private val ChagokShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),   // 카드
    large = RoundedCornerShape(26.dp),    // 시트
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun ChagokTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val extra = if (dark) ChagokColors(
        accent = Palette.DOrange, card = Palette.DSurface, track = Palette.DTrack, sub = Palette.DSub,
        tagBg = Color(0xFF3A241A), tagInk = Palette.OrangeCream,
        pill = Palette.DText, onPill = Palette.Night,
        business = Palette.DOrange, commute = Palette.DText, personal = Color(0xFF5A5650), dark = true,
    ) else ChagokColors(
        accent = Palette.Orange, card = Palette.Card, track = Palette.Track, sub = Palette.Sub,
        tagBg = Palette.TagBg, tagInk = Palette.TagInk,
        pill = Palette.Ink, onPill = Color.White,
        business = Palette.Orange, commute = Palette.Ink, personal = Palette.PersonalTone, dark = false,
    )
    CompositionLocalProvider(LocalChagok provides extra) {
        MaterialTheme(colorScheme = if (dark) Dark else Light, typography = Type, shapes = ChagokShapes, content = content)
    }
}

// ---------- 표시 형식 ----------
private val KST: ZoneId = ZoneId.systemDefault()
private val oneDecimal = DecimalFormat("#,##0.0")

/** 미터 → "12.3" (0.1 km 단위로 내림: 계기판처럼 다 채워야 한 칸 올라간다) */
fun fmtKm(m: Long): String = oneDecimal.format(Math.floorDiv(m, 100L) / 10.0)

fun fmtOdo(km: Double?): String = km?.let { oneDecimal.format(it) } ?: "—"

fun fmtDuration(ms: Long): String {
    if (ms in 1 until 60_000) return "1분 미만"
    val totalMin = (ms / 60_000).coerceAtLeast(0)
    val h = totalMin / 60
    val m = totalMin % 60
    return when {
        h == 0L -> "${m}분"
        m == 0L -> "${h}시간"
        else -> "${h}시간 ${m}분"
    }
}

/** 경과 시간 시계 표기: 07:42 / 1:07:42 */
fun fmtClock(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    val h = s / 3600; val m = (s % 3600) / 60; val sec = s % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, sec) else String.format(Locale.US, "%02d:%02d", m, sec)
}

fun fmtTime(ms: Long): String = DateTimeFormatter.ofPattern("HH:mm").format(Instant.ofEpochMilli(ms).atZone(KST))
fun fmtDateLong(ms: Long): String = DateTimeFormatter.ofPattern("M월 d일 (E)", Locale.KOREAN).format(Instant.ofEpochMilli(ms).atZone(KST))
fun fmtDateTime(ms: Long): String = DateTimeFormatter.ofPattern("yyyy년 M월 d일 HH:mm", Locale.KOREAN).format(Instant.ofEpochMilli(ms).atZone(KST))
fun dayKey(ms: Long) = Instant.ofEpochMilli(ms).atZone(KST).toLocalDate()

/** 오늘 / 어제 / 11월 26일 */
fun fmtRelDay(ms: Long): String {
    val d = dayKey(ms); val today = java.time.LocalDate.now()
    return when (d) {
        today -> "오늘"
        today.minusDays(1) -> "어제"
        else -> DateTimeFormatter.ofPattern("M월 d일", Locale.KOREAN).format(d)
    }
}
