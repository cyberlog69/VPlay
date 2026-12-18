package com.vplay.player.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.vplay.player.VPlayApp
import com.vplay.player.data.PlaybackSession
import com.vplay.player.player.PlayerScreen

@Composable
fun VPlayRoot(
    pendingExternalUri: Uri?,
    onExternalConsumed: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember(context) { (context.applicationContext as VPlayApp).prefs }
    var session by remember { mutableStateOf<PlaybackSession?>(null) }
    val current = session

    if (current == null) {
        LibraryScreen(
            prefs = prefs,
            pendingExternalUri = pendingExternalUri,
            onExternalConsumed = onExternalConsumed,
            onOpen = { video, playlist -> session = PlaybackSession(video, playlist) },
        )
    } else {
        key(current) {
            BackHandler { session = null }
            PlayerScreen(
                session = current,
                prefs = prefs,
                onBack = { session = null },
            )
        }
    }
}
