package kr.jwstudio.chagok

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import kr.jwstudio.chagok.data.Graph
import kr.jwstudio.chagok.tracking.TrackingService
import kr.jwstudio.chagok.ui.AppRoot
import kr.jwstudio.chagok.ui.ChagokTheme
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
        // 스플래시 퇴장: 마크가 살짝 커지며 위로 빠지고, 배경은 첫 화면(밤 도로)으로 녹아든다
        splash.setOnExitAnimationListener { v ->
            val icon = v.iconView
            icon.animate().scaleX(0.6f).scaleY(0.6f).alpha(0f)
                .setDuration(220).setInterpolator(android.view.animation.PathInterpolator(0.4f, 0f, 1f, 1f)).start()
            v.view.animate().alpha(0f).setStartDelay(80).setDuration(260).withEndAction { v.remove() }.start()
        }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { ChagokTheme { AppRoot() } }
    }

    override fun onResume() {
        super.onResume()
        // 앱이 죽었다 살아났는데 기록 중 운행이 남아 있으면 이어서 기록
        lifecycleScope.launch { runCatching { Graph.repo.ensureServiceForActiveTrip() } }
    }
}
