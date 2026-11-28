package kr.jwstudio.chagok.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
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

// ---------- 색 (DESIGN.md) ----------
object Palette {
    // 브랜드: 보라 → 핑크 → 파랑 (KioskBuild 샘플 톤). 흰 바탕 위 보라 대비 7.4:1
    val Brand = Color(0xFF5937FF)
    val BrandTint = Color(0xFFEEE9FF)
    val Purple = Color(0xFF8738FF)
    val Accent = Color(0xFFF751D7)       // 핑크: 기록 중·확인 필요·드럼 마지막 자리
    val OnAccent = Color(0xFF2A0B28)
    val Asphalt = Color(0xFF241C40)      // 잉크
    val RoadGray = Color(0xFF6A6485)
    val Line = Color(0xFFE7E3F1)
    val Paper = Color(0xFFFBFAFE)
    val Surface = Color(0xFFFFFFFF)
    val StopRed = Color(0xFFC2185B)
    val Slate = Color(0xFF8D88A3)
    val CommuteBlue = Color(0xFF007FCE)
    val Aqua = Color(0xFF1EDED0)

    val DBg = Color(0xFF15112A)
    val DSurface = Color(0xFF1E1737)
    val DText = Color(0xFFF3F0FB)
    val DSub = Color(0xFFB4ADCF)
    val DPrimary = Color(0xFFB788FF)
    val DAccent = Color(0xFFFF7FE3)
    val DLine = Color(0xFF332B55)

    // 주행 모드·계기판 소재 — 테마와 관계없이 같은 값
    val Road = Color(0xFF1E1737)
    val Road2 = Color(0xFF30274C)
    val DrumGap = Color(0xFF120D24)
    val PlateCorp = Color(0xFFC5D84F)
    val CommuteDeep = Color(0xFF00609C)

    /** 대표 그라데이션 */
    val BrandBrush get() = androidx.compose.ui.graphics.Brush.linearGradient(listOf(Brand, Purple, Accent))
}

/** Material 역할에 없는 브랜드 색 */
@Immutable
data class ChagokColors(
    val yellow: Color,
    val onYellow: Color,
    /** '운행 종료' 버튼 면 (라이트: 먹색, 다크: 밝은 면) */
    val stopFill: Color,
    val onStopFill: Color,
    val business: Color,
    val commute: Color,
    val personal: Color,
    val good: Color,
    val dark: Boolean,
)

val LocalChagok = staticCompositionLocalOf {
    ChagokColors(Palette.Accent, Palette.OnAccent, Palette.Asphalt, Color.White,
        Palette.Brand, Palette.CommuteBlue, Palette.Slate, Palette.Brand, false)
}

private val Light: ColorScheme = lightColorScheme(
    primary = Palette.Brand, onPrimary = Color.White,
    primaryContainer = Palette.BrandTint, onPrimaryContainer = Color(0xFF22106B),
    secondary = Palette.Brand, onSecondary = Color.White,
    secondaryContainer = Palette.BrandTint, onSecondaryContainer = Color(0xFF22106B),
    tertiary = Palette.CommuteBlue, onTertiary = Color.White,
    background = Palette.Paper, onBackground = Palette.Asphalt,
    surface = Palette.Paper, onSurface = Palette.Asphalt,
    surfaceVariant = Color(0xFFF2EFF8), onSurfaceVariant = Palette.RoadGray,
    surfaceContainerLowest = Palette.Surface, surfaceContainerLow = Palette.Surface,
    surfaceContainer = Palette.Surface, surfaceContainerHigh = Palette.Surface,
    surfaceContainerHighest = Color(0xFFF2EFF8),
    surfaceBright = Palette.Surface, surfaceDim = Color(0xFFE9E5F2),
    outline = Color(0xFF8F89A8), outlineVariant = Palette.Line,
    error = Palette.StopRed, onError = Color.White,
    errorContainer = Color(0xFFFCE4EE), onErrorContainer = Color(0xFF5E0B2C),
    inverseSurface = Palette.Asphalt, inverseOnSurface = Color.White, inversePrimary = Palette.DPrimary,
    scrim = Color.Black,
)

private val Dark: ColorScheme = darkColorScheme(
    primary = Palette.DPrimary, onPrimary = Color(0xFF1E0B52),
    primaryContainer = Color(0xFF34236E), onPrimaryContainer = Color(0xFFE6DAFF),
    secondary = Palette.DPrimary, onSecondary = Color(0xFF1E0B52),
    secondaryContainer = Color(0xFF34236E), onSecondaryContainer = Color(0xFFE6DAFF),
    tertiary = Color(0xFF6CC4FF), onTertiary = Color(0xFF002A45),
    background = Palette.DBg, onBackground = Palette.DText,
    surface = Palette.DBg, onSurface = Palette.DText,
    surfaceVariant = Color(0xFF261F42), onSurfaceVariant = Palette.DSub,
    surfaceContainerLowest = Color(0xFF100C21), surfaceContainerLow = Palette.DSurface,
    surfaceContainer = Palette.DSurface, surfaceContainerHigh = Color(0xFF241C40),
    surfaceContainerHighest = Color(0xFF2B2349),
    surfaceBright = Color(0xFF30274C), surfaceDim = Palette.DBg,
    outline = Color(0xFF746C95), outlineVariant = Palette.DLine,
    error = Color(0xFFFF8A80), onError = Color(0xFF4A0D08),
    errorContainer = Color(0xFF5A1A14), onErrorContainer = Color(0xFFFFDAD5),
    inverseSurface = Palette.DText, inverseOnSurface = Palette.DBg, inversePrimary = Palette.Brand,
    scrim = Color.Black,
)

// ---------- 글꼴: Pretendard Variable 하나, 400/600/800 ----------
@OptIn(ExperimentalTextApi::class)
val Pretendard = FontFamily(
    Font(R.font.pretendard_variable, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.pretendard_variable, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
    Font(R.font.pretendard_variable, FontWeight.ExtraBold, variationSettings = FontVariation.Settings(FontVariation.weight(800))),
)

/** 한국어는 어절(띄어쓰기) 단위로 줄을 바꾼다(Android 14+ phrase 줄바꿈). '습니\n다.' 같은 한 글자 끊김 방지 */
private val KoreanBreak = LineBreak.Paragraph.copy(wordBreak = LineBreak.WordBreak.Phrase)

private fun ts(size: Int, w: FontWeight, lh: Float = 1.45f) =
    TextStyle(fontFamily = Pretendard, fontWeight = w, fontSize = size.sp, lineHeight = (size * lh).sp, letterSpacing = 0.sp,
        lineBreak = KoreanBreak, localeList = LocaleList("ko-KR"))

private val Type = Typography(
    displayLarge = ts(48, FontWeight.ExtraBold, 1.15f).copy(fontFeatureSettings = "tnum", letterSpacing = (-1).sp),
    displayMedium = ts(32, FontWeight.ExtraBold, 1.2f).copy(letterSpacing = (-0.6).sp),
    displaySmall = ts(24, FontWeight.ExtraBold, 1.25f).copy(letterSpacing = (-0.4).sp),
    headlineLarge = ts(32, FontWeight.ExtraBold, 1.2f).copy(letterSpacing = (-0.6).sp),
    headlineMedium = ts(24, FontWeight.ExtraBold, 1.3f).copy(letterSpacing = (-0.4).sp),
    headlineSmall = ts(20, FontWeight.ExtraBold, 1.35f),
    titleLarge = ts(20, FontWeight.SemiBold, 1.35f),
    titleMedium = ts(16, FontWeight.SemiBold),
    titleSmall = ts(14, FontWeight.SemiBold),
    bodyLarge = ts(16, FontWeight.Normal, 1.55f),
    bodyMedium = ts(14, FontWeight.Normal, 1.5f),
    bodySmall = ts(12, FontWeight.Normal, 1.45f),
    labelLarge = ts(16, FontWeight.SemiBold, 1.3f),
    labelMedium = ts(14, FontWeight.SemiBold, 1.3f),
    labelSmall = ts(12, FontWeight.SemiBold, 1.3f),
)

/** 숫자는 항상 tabular */
val Tnum = TextStyle(fontFeatureSettings = "tnum")

private val ChagokShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(14.dp),   // 입력·버튼
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(24.dp),   // 시트·패널
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun ChagokTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val extra = if (dark) ChagokColors(
        yellow = Palette.DAccent, onYellow = Palette.OnAccent,
        stopFill = Palette.DText, onStopFill = Palette.DBg,
        business = Palette.DPrimary, commute = Color(0xFF6CC4FF), personal = Color(0xFFA49FBA),
        good = Palette.DPrimary, dark = true,
    ) else ChagokColors(
        yellow = Palette.Accent, onYellow = Palette.OnAccent,
        stopFill = Palette.Asphalt, onStopFill = Color.White,
        business = Palette.Brand, commute = Palette.CommuteBlue, personal = Palette.Slate,
        good = Palette.Brand, dark = false,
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
