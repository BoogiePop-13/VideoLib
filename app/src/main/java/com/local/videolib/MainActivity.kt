package com.local.videolib

import android.content.res.Configuration
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.local.videolib.player.PlayerPipEntry
import com.local.videolib.ui.VideoLibraryScreen
import com.local.videolib.ui.components.PillMenuOverlayHost
import com.local.videolib.ui.theme.VideoLibTheme

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PlayerPipEntry.attachLibrary(this)
        enableEdgeToEdge()
        setContent {
            VideoLibTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    PillMenuOverlayHost { VideoLibraryScreen() }
                }
            }
        }
    }

    override fun onDestroy() {
        PlayerPipEntry.detachLibrary(this)
        super.onDestroy()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        enableEdgeToEdge()
    }
}
