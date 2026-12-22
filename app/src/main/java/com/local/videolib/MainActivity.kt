package com.local.videolib

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.local.videolib.player.PlaybackHostActivity
import com.local.videolib.ui.VideoLibraryScreen
import com.local.videolib.ui.components.PillMenuOverlayHost

class MainActivity : PlaybackHostActivity(hasLibrary = true) {
    @Composable
    override fun LibraryContent() {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            PillMenuOverlayHost { VideoLibraryScreen() }
        }
    }
}
