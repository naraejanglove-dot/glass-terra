package com.glassterra.app

import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.glassterra.app.audio.BgmPlayer
import com.glassterra.app.ui.GlassTerraTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // v12: 홈 화면은 밝은 햇살 온실 배경, 퍼즐 화면은 어두운 배경이라
        // 상태줄·내비바 아이콘 모드는 GlassTerraApp 이 playing 상태에 맞춰 전환한다(여기서는 투명 엣지투엣지만 설정).
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        // 퍼즐을 푸는 동안 화면이 꺼지지 않게 한다.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            GlassTerraTheme {
                GlassTerraApp()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        BgmPlayer.instance?.resumeFromBackground()
    }

    override fun onStop() {
        super.onStop()
        BgmPlayer.instance?.pauseForBackground()
    }
}
