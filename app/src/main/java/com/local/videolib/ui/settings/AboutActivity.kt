package com.local.videolib.ui.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.net.toUri
import com.local.videolib.R
import com.local.videolib.ui.components.useOneUiDialogGlass
import com.local.videolib.ui.theme.oneUiSettingsTheme
import dev.oneuiproject.oneui.design.R as OneUiR
import dev.oneuiproject.oneui.layout.AppInfoLayout

class AboutActivity : AppCompatActivity() {
    private var licenseDialog: AlertDialog? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(oneUiSettingsTheme())
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.isNavigationBarContrastEnforced = false
        setContentView(R.layout.activity_about)

        findViewById<AppInfoLayout>(R.id.about_layout).apply {
            updateStatus = AppInfoLayout.Status.NotUpdatable
            addOptionalText(getString(R.string.about_author))
        }
        showAppIcon()
        findViewById<TextView>(R.id.about_github).setOnClickListener { openGitHubProfile() }
        findViewById<TextView>(R.id.about_licenses).setOnClickListener { showLicenses() }

        overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, R.anim.slide_in_right, R.anim.slide_out_left)
        overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, R.anim.slide_in_left, R.anim.slide_out_right)
    }

    private fun showAppIcon() {
        val size = resources.getDimensionPixelSize(R.dimen.about_icon_size)
        val icon = applicationInfo.loadIcon(packageManager).mutate().apply { setBounds(0, 0, size, size) }
        findViewById<TextView>(OneUiR.id.app_info_name).apply {
            compoundDrawablePadding = resources.getDimensionPixelSize(R.dimen.about_icon_spacing)
            setCompoundDrawablesRelative(null, icon, null, null)
        }
    }

    private fun openGitHubProfile() {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, "https://github.com/BoogiePop-13".toUri()))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.about_github_unavailable, Toast.LENGTH_SHORT).show()
        }
    }

    private fun showLicenses() {
        val license = assets.open("licenses/oneui-design.LICENSE").bufferedReader().use { it.readText() }
        licenseDialog?.dismiss()
        licenseDialog = AlertDialog.Builder(this)
            .setTitle(R.string.about_licenses)
            .setMessage(getString(R.string.about_license_attributions, license))
            .setPositiveButton(R.string.about_done, null)
            .create()
            .apply {
                useOneUiDialogGlass()
                show()
            }
    }

    override fun onDestroy() {
        licenseDialog?.dismiss()
        licenseDialog = null
        super.onDestroy()
    }
}
