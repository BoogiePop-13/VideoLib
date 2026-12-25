package com.local.videolib.ui.settings

import android.animation.ValueAnimator
import android.app.UiModeManager
import android.content.res.Configuration
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.RecyclerView
import com.local.videolib.R
import com.local.videolib.ui.theme.oneUiSettingsTheme
import dev.chrisbanes.haze.HazeState
import dev.oneuiproject.oneui.layout.ToolbarLayout
import kotlin.math.roundToLong

/** https://github.com/tribalfs/oneui-design/tree/main/sample-app */
abstract class OneUiSettingsActivity(private val pageTitle: String) : AppCompatActivity() {
    private lateinit var settingsLayout: OneUiSettingsLayout
    private val glass = SettingsGlassState()
    private val appearanceHandler = Handler(Looper.getMainLooper())
    private var appliedTheme = 0
    private var pendingNightMode: Int? = null
    private val applyAppearance = Runnable {
        val nightModeWillChange = applyPendingNightMode()
        if (!nightModeWillChange && appliedTheme != oneUiSettingsTheme() && !isFinishing) {
            recreate()
        }
    }
    internal val hazeState = HazeState()
    protected abstract fun createSettingsFragment(): Fragment

    override fun onCreate(savedInstanceState: Bundle?) {
        appliedTheme = oneUiSettingsTheme()
        setTheme(appliedTheme)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.isNavigationBarContrastEnforced = false
        setContentView(R.layout.activity_oneui_settings)
        val toolbar = findViewById<ToolbarLayout>(R.id.settings_toolbar).apply {
            setTitle(pageTitle)
            showNavigationButtonAsBack = true
        }
        settingsLayout = OneUiSettingsLayout(toolbar)
        val canvas = Color(ContextCompat.getColor(this, R.color.settings_canvas))
        findViewById<ComposeView>(R.id.settings_glass_container).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent { OneUiSettingsOverlay(canvas, glass, hazeState) }
        }
        if (supportFragmentManager.findFragmentById(R.id.settings_container) == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.settings_container, createSettingsFragment())
                .commitNow()
        }
        applyPageTransitions()
    }

    protected open fun applyPageTransitions() {
        overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, R.anim.slide_in_right, R.anim.slide_out_left)
        overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, R.anim.slide_in_left, R.anim.slide_out_right)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        settingsLayout.updateExpandedHeight()
    }

    internal fun refreshAppearanceAfterSwitch(nightMode: Int? = null) {
        if (nightMode != null) pendingNightMode = nightMode
        appearanceHandler.removeCallbacks(applyAppearance)
        val scale = ValueAnimator.getDurationScale()
        val delay = if (scale > 0f) {
            (SWITCH_THUMB_DURATION_MS * scale).roundToLong() + SWITCH_BIND_GRACE_MS
        } else {
            0L
        }
        appearanceHandler.postDelayed(applyAppearance, delay)
    }

    override fun onDestroy() {
        appearanceHandler.removeCallbacks(applyAppearance)
        applyPendingNightMode()
        super.onDestroy()
    }

    private fun applyPendingNightMode(): Boolean {
        val mode = pendingNightMode ?: return false
        pendingNightMode = null
        val isDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        requireNotNull(getSystemService(UiModeManager::class.java)).setApplicationNightMode(mode)
        // A night resource change already causes Android to recreate this activity.
        return isDark != (mode == UiModeManager.MODE_NIGHT_YES)
    }

    private companion object {
        // SESL SwitchCompat animates for 300 ms once the preference row binds.
        const val SWITCH_THUMB_DURATION_MS = 300L
        const val SWITCH_BIND_GRACE_MS = 32L
    }

    internal fun attachPreferences(
        list: RecyclerView,
        updatePadding: (Int, Int, Int, Int) -> Unit,
    ): AutoCloseable = settingsLayout.attach(list, glass, updatePadding)
}
