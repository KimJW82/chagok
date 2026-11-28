package kr.jwstudio.chagok

import android.app.Application
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import kr.jwstudio.chagok.data.Graph
import kr.jwstudio.chagok.tracking.TrackingService
import kr.jwstudio.chagok.ui.ChagokRoot
import kr.jwstudio.chagok.ui.ChagokTheme
import kr.jwstudio.chagok.ui.IntroGate
import kr.jwstudio.chagok.ui.SplashSync
import org.osmdroid.config.Configuration
import java.io.File

class ChagokApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Graph.init(this)
        TrackingService.ensureChannel(this)
        // osmdroid: 타일 캐시는 앱 내부 저장소에만(외부 저장소 권한 없음). OSM 타일 정책상 UA 지정.
        Configuration.getInstance().apply {
            userAgentValue = packageName
            osmdroidBasePath = File(cacheDir, "osmdroid")
            osmdroidTileCache = File(cacheDir, "osmdroid/tiles")
        }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        // 인트로는 콜드 스타트 1회만, '애니메이션 제거'면 생략
        val still = Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        val intro = savedInstanceState == null && !introShown && !still
        if (intro) { introShown = true; IntroGate.open.value = false }
        // 시스템 스플래시 → Compose 인트로: 아이콘 위치와 AVD 시작 시각을 넘기고, 인트로가 같은 장면을 그린 뒤 걷는다(깜빡임 없음)
        splash.setOnExitAnimationListener { p ->
            if (intro) {
                runCatching {
                    val icon = p.iconView
                    val loc = IntArray(2); icon.getLocationInWindow(loc)
                    SplashSync.iconRect = Rect(Offset(loc[0].toFloat(), loc[1].toFloat()), Size(icon.width.toFloat(), icon.height.toFloat()))
                    SplashSync.startUptime = p.iconAnimationStartMillis
                }
                SplashSync.ready.value = true
                val root = window.decorView
                root.postOnAnimation { root.postOnAnimation { p.remove() } }
            } else p.remove()
        }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { ChagokTheme { ChagokRoot(showIntro = intro) } }
    }

    override fun onResume() {
        super.onResume()
        // 앱이 죽었다 살아났는데 기록 중 운행이 남아 있으면 이어서 기록
        lifecycleScope.launch { runCatching { Graph.repo.ensureServiceForActiveTrip() } }
    }

    companion object { private var introShown = false }
}
