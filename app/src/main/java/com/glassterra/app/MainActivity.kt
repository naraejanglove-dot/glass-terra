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
        // 배경이 항상 어두운 청록이므로 시스템 바 아이콘은 항상 밝게(흰색) 고정한다.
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
