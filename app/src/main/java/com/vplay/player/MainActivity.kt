package com.vplay.player

import android.app.PictureInPictureParams
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vplay.player.data.VideoRepository
import com.vplay.player.player.PlayerBridge
import com.vplay.player.ui.VPlayRoot
import com.vplay.player.ui.theme.VPlayTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    private val pendingUri = MutableStateFlow<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        handleViewIntent(intent)
        setContent {
            VPlayTheme {
                val externalUri by pendingUri.collectAsStateWithLifecycle()
                VPlayRoot(
                    pendingExternalUri = externalUri,
                    onExternalConsumed = { pendingUri.value = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleViewIntent(intent)
    }

    private fun handleViewIntent(intent: Intent?) {
        if (VideoRepository.hasViewIntent(intent)) {
            pendingUri.value = intent?.data
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (PlayerBridge.isPlaying && !isInPictureInPictureMode) {
            enterPip()
        }
    }

    fun enterPip(): Boolean {
        if (isInPictureInPictureMode) return false
        return runCatching {
            val ratio = PlayerBridge.aspectRatio.coerceIn(0.42f, 2.39f)
            val rational = if (ratio >= 1f) {
                Rational((ratio * 1000).toInt(), 1000)
            } else {
                Rational(1000, (1000 / ratio).toInt())
            }
            val builder = PictureInPictureParams.Builder().setAspectRatio(rational)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                builder.setSeamlessResizeEnabled(true)
            }
            enterPictureInPictureMode(builder.build())
        }.getOrDefault(false)
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        PlayerBridge.inPip.value = isInPictureInPictureMode
    }

    override fun onDestroy() {
        PlayerBridge.inPip.value = false
        PlayerBridge.isPlaying = false
        super.onDestroy()
    }
}
