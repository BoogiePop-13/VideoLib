package com.local.videolib.ui

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.local.videolib.ui.theme.VideoLibTheme

class TrashActivity : AppCompatActivity() {
    private val manager by viewModels<MediaManagementViewModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        applyLibraryPageTransitions()
        setContent { VideoLibTheme { TrashScreen(manager, onBack = ::finish) } }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        enableEdgeToEdge()
    }

    override fun onResume() {
        super.onResume()
        if (!manager.busy && manager.systemRequest == null) manager.observeTrash()
    }

    companion object {
        fun start(context: Context) {
            context.startActivity(Intent(context, TrashActivity::class.java))
        }
    }
}
