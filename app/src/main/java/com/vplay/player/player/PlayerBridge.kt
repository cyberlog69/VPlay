package com.vplay.player.player

import kotlinx.coroutines.flow.MutableStateFlow

/** Small bridge between the Compose player UI and the Activity (PiP, system bars). */
object PlayerBridge {
    val inPip = MutableStateFlow(false)

    @Volatile
    var isPlaying: Boolean = false

    @Volatile
    var aspectRatio: Float = 16f / 9f
}
