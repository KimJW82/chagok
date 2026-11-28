package kr.jwstudio.chagok.data

import android.annotation.SuppressLint
import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

/** 안드로이드 기본 Geocoder(무료)로 짧은 한국어 주소. 실패하면 빈 문자열. */
object AddressLookup {
    suspend fun shortAddress(ctx: Context, lat: Double, lng: Double): String {
        if (!Geocoder.isPresent()) return ""
        val g = Geocoder(ctx, Locale.KOREA)
        val addr = withTimeoutOrNull(6_000) { lookup(g, lat, lng) } ?: return ""
        return format(addr)
    }

    @SuppressLint("NewApi")
    @Suppress("DEPRECATION")
    private suspend fun lookup(g: Geocoder, lat: Double, lng: Double): Address? =
        if (Build.VERSION.SDK_INT >= 33) {
            suspendCancellableCoroutine { cont ->
                g.getFromLocation(lat, lng, 1, object : Geocoder.GeocodeListener {
                    override fun onGeocode(addresses: MutableList<Address>) { if (cont.isActive) cont.resume(addresses.firstOrNull()) }
                    override fun onError(errorMessage: String?) { if (cont.isActive) cont.resume(null) }
                })
            }
        } else withContext(Dispatchers.IO) {
            runCatching { g.getFromLocation(lat, lng, 1)?.firstOrNull() }.getOrNull()
        }

    /** "대한민국 경기도 용인시 수지구 풍덕천로 123" → "용인시 수지구 풍덕천로 123" 처럼 줄인다 */
    fun format(a: Address): String {
        val line = a.getAddressLine(0)?.trim().orEmpty()
        if (line.isNotEmpty()) {
            val parts = line.removePrefix("대한민국").trim().split(' ').filter { it.isNotBlank() }
            // 광역 단위(○○도/특별시/광역시)는 앞에서 하나 뺀다. 남는 게 너무 짧으면 그대로.
            val top = parts.firstOrNull().orEmpty()
            val isProvince = top.endsWith("도") || top.endsWith("특별시") || top.endsWith("광역시") || top.endsWith("특별자치시")
            val trimmed = if (parts.size > 3 && isProvince) parts.drop(1) else parts
            return trimmed.joinToString(" ")
        }
        return listOfNotNull(a.locality, a.subLocality, a.thoroughfare, a.subThoroughfare)
            .filter { it.isNotBlank() }.joinToString(" ")
    }
}
