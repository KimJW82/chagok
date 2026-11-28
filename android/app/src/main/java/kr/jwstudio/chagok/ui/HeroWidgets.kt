package kr.jwstudio.chagok.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 업무비율 원호(어두운 히어로 위). 트랙 + 옅은 눈금 + 주황 빛 원호 + 원호 끝 작은 크림 알약 표식.
 * [fill] 0..1 (그리는 순간 값 — 등장 시간축을 곱해서 넘긴다), [value]·[label] 가운데 글자.
 */
@Composable
fun HeroRing(fill: () -> Float, value: String, label: String, modifier: Modifier = Modifier, size: Dp = 104.dp) {
    Box(modifier.size(size).semantics(mergeDescendants = true) { contentDescription = "$label $value" }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val stroke = 9.dp.toPx()
            val r = (this.size.minDimension - stroke) / 2 - 4.dp.toPx()
            val c = center
            drawCircle(Palette.HeroLine, r, c, style = Stroke(stroke))
            // 눈금: 원 밖 짧은 선 40개
            for (k in 0 until 40) {
                val a = (k / 40f) * 2f * PI.toFloat() - PI.toFloat() / 2
                val r1 = r + stroke / 2 + 2.dp.toPx(); val r2 = r1 + (if (k % 5 == 0) 3.dp else 1.5.dp).toPx()
                drawLine(Color.White.copy(alpha = if (k % 5 == 0) 0.22f else 0.10f), Offset(c.x + r1 * cos(a), c.y + r1 * sin(a)),
                    Offset(c.x + r2 * cos(a), c.y + r2 * sin(a)), strokeWidth = 1.dp.toPx())
            }
            val f = fill().coerceIn(0f, 1f)
            if (f > 0.002f) {
                val arc = Path().apply { addArc(Rect(c, r), -90f, 360f * f) }
                glowPath(arc, Palette.OrangeBright, stroke, glow = 6.dp.toPx())
                // 원호 끝 알약 표식(접선 방향)
                val a = (-90f + 360f * f) * PI.toFloat() / 180f
                val p = Offset(c.x + r * cos(a), c.y + r * sin(a))
                rotate(-90f + 360f * f + 90f, p) {
                    val pw = 6.dp.toPx(); val ph = 14.dp.toPx()
                    drawRoundRect(Palette.OrangeCream, Offset(p.x - pw / 2 - 1.5.dp.toPx(), p.y - ph / 2 - 1.5.dp.toPx()),
                        Size(pw + 3.dp.toPx(), ph + 3.dp.toPx()), androidx.compose.ui.geometry.CornerRadius(pw), alpha = 0.25f)
                    drawRoundRect(Palette.OrangeCream, Offset(p.x - pw / 2, p.y - ph / 2), Size(pw, ph), androidx.compose.ui.geometry.CornerRadius(pw / 2))
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clearAndSetSemantics { }) {
            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp), color = Palette.HeroSub, maxLines = 1)
            Text(value, style = MaterialTheme.typography.headlineMedium.merge(Tnum).copy(letterSpacing = (-0.8).sp, fontWeight = FontWeight.Bold),
                color = Color.White, maxLines = 1)
        }
    }
}

/**
 * 요일 막대(어두운 히어로 위). 높이에 따라 다른 스프링으로 솟아오르고, 오늘 막대만 주황으로 빛난다.
 * [rise] 막대 i 의 진행률(0..1, 스프링 값).
 */
@Composable
fun WeekBars(values: List<Long>, labels: List<String>, todayIndex: Int, rise: (Int) -> Float, modifier: Modifier = Modifier, height: Dp = 64.dp) {
    val max = (values.maxOrNull() ?: 0L).coerceAtLeast(1L)
    Column(modifier.fillMaxWidth().clearAndSetSemantics {
        contentDescription = "최근 7일 " + labels.zip(values).joinToString(", ") { (l, v) -> "$l ${fmtKm(v)}km" }
    }) {
        Canvas(Modifier.fillMaxWidth().height(height - 18.dp)) {
            val n = values.size
            val gap = 8.dp.toPx()
            val bw = (size.width - gap * (n - 1)) / n
            values.forEachIndexed { i, v ->
                val hFull = maxOf(3.dp.toPx(), (v.toFloat() / max) * size.height)
                val h = hFull * rise(i).coerceAtLeast(0f)
                if (h <= 0.5f) return@forEachIndexed
                val x = i * (bw + gap)
                val tl = Offset(x, size.height - h)
                val rr = minOf(6.dp.toPx(), bw / 2)
                if (i == todayIndex) glowRoundRect(tl, Size(bw, h), rr, Palette.OrangeBright, glow = 6.dp.toPx())
                else drawRoundRect(Palette.HeroLine, tl, Size(bw, h), androidx.compose.ui.geometry.CornerRadius(rr))
            }
        }
        Row(Modifier.fillMaxWidth().height(18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
            labels.forEachIndexed { i, l ->
                Text(l, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                    color = if (i == todayIndex) Palette.OrangeCream else Palette.HeroMuted, textAlign = TextAlign.Center, maxLines = 1)
            }
        }
    }
}

/** 위경도 목록 → 칸에 맞춘 경로(위가 북쪽). 점이 2개 미만이면 null */
fun routePath(points: List<Pair<Double, Double>>, w: Float, h: Float, pad: Float): Path? {
    if (points.size < 2) return null
    val lats = points.map { it.first }; val lngs = points.map { it.second }
    val minLat = lats.min(); val maxLat = lats.max(); val minLng = lngs.min(); val maxLng = lngs.max()
    val k = cos(Math.toRadians((minLat + maxLat) / 2)).toFloat()
    val sx = ((maxLng - minLng) * k).toFloat().coerceAtLeast(1e-6f); val sy = (maxLat - minLat).toFloat().coerceAtLeast(1e-6f)
    val scale = minOf((w - 2 * pad) / sx, (h - 2 * pad) / sy)
    val ox = (w - sx * scale) / 2; val oy = (h - sy * scale) / 2
    return Path().apply {
        points.forEachIndexed { i, (lat, lng) ->
            val x = ox + ((lng - minLng) * k).toFloat() * scale
            val y = oy + (maxLat - lat).toFloat() * scale
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
    }
}

/** 예시 곡선(경로가 없을 때) — 시안 A4의 미니 경로 모양 */
fun samplePath(w: Float, h: Float): Path = Path().apply {
    val sx = w / 120f; val sy = h / 64f
    moveTo(6 * sx, 52 * sy)
    cubicTo(30 * sx, 56 * sy, 34 * sx, 20 * sy, 58 * sx, 26 * sy)
    cubicTo(82 * sx, 32 * sy, 86 * sx, 58 * sy, 100 * sx, 38 * sy)
    cubicTo(108 * sx, 26 * sy, 112 * sx, 12 * sy, 114 * sx, 10 * sy)
}

/**
 * 미니 경로: 바탕 선 + 빛나며 그려지는 주황 선 + 끝점(맥박 두 번).
 * [draw] 0..1, [pulse] 0..2(두 번) 이후 멈춤.
 */
@Composable
fun MiniRoute(points: List<Pair<Double, Double>>?, draw: () -> Float, pulse: () -> Float, modifier: Modifier = Modifier,
              track: Color, line: Color, width: Dp = 4.dp, dotRing: Color = Color.White) {
    Canvas(modifier) {
        val path = points?.let { routePath(it, size.width, size.height, 8.dp.toPx()) } ?: samplePath(size.width, size.height)
        drawPath(path, track, style = Stroke(width.toPx(), cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        val pm = PathMeasure().apply { setPath(path, false) }
        val len = pm.length
        val d = draw().coerceIn(0f, 1f)
        if (d > 0f) {
            val seg = Path(); pm.getSegment(0f, len * d, seg, true)
            glowPath(seg, line, width.toPx(), glow = 4.dp.toPx(), strength = 0.9f)
        }
        val head = pm.getPosition(len * d.coerceAtLeast(0.001f))
        val p = pulse()
        if (p in 0f..2f && p > 0f) {
            val k = p % 1f
            drawCircle(line.copy(alpha = (1f - k) * 0.8f), 5.dp.toPx() + 12.dp.toPx() * k, head, style = Stroke(2.dp.toPx()))
        }
        drawCircle(dotRing, 5.dp.toPx() + 2.5.dp.toPx(), head)
        drawCircle(line, 5.dp.toPx(), head)
    }
}

/** 라벨 위 작은 주황 대시(A4 kick): ── 11월 운행 */
@Composable
fun Kick(text: String, color: Color = Palette.OrangeBright, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(26.dp, 7.dp)) {
            drawRoundRect(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color.Transparent, color)),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2))
        }
        androidx.compose.foundation.layout.Spacer(Modifier.size(8.dp))
        Text(text, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp), color = color, maxLines = 1)
    }
}

/** 시간축에서 끝점 맥박 값(0..2 → 두 번, 그 뒤 -1=멈춤) */
fun pulseTwice(t: Float, start: Float, period: Float = 1200f): Float {
    val p = (t - start) / period
    return if (p <= 0f || p >= 2f) -1f else p
}

@Composable
fun rememberWeekLabels(days: List<java.time.LocalDate>, today: java.time.LocalDate): List<String> = remember(days, today) {
    days.map { d -> if (d == today) "오늘" else d.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.KOREAN) }
}
