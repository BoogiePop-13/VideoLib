package com.local.videolib.player

import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.local.videolib.data.PrefsStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Public boundary: only the granted content URI is forwarded; caller extras are ignored. */
class ExternalVideoActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uri = intent.data
        if (uri == null || uri.toString().length > 8192 || !uri.isHierarchical) {
            unavailable(); return
        }
        lifecycleScope.launch {
            try {
                val (title, mime) = withContext(Dispatchers.IO) {
                    val mime = contentResolver.getType(uri) ?: intent.type
                    require(ExternalVideoPolicy.accepts(intent.action, uri.scheme, uri.authority, mime))
                    contentResolver.openAssetFileDescriptor(uri, "r").use { requireNotNull(it) }
                    val title = runCatching {
                        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                            if (it.moveToFirst()) it.getString(0)?.take(256) else null
                        }
                    }.getOrNull() ?: "视频"
                    title to requireNotNull(mime)
                }
                // https://developer.android.com/guide/components/intents-filters#GrantPermissions
                if (PrefsStore(this@ExternalVideoActivity).useSamsungVideoPlayer) {
                    SamsungVideoPlayer.open(this@ExternalVideoActivity, uri, mime)
                } else {
                    startActivity(PlayerActivity.externalIntent(this@ExternalVideoActivity, uri, title))
                }
                finish()
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { unavailable() }
        }
    }

    private fun unavailable() {
        Toast.makeText(this, "无法打开视频：文件无效或未授予读取权限", Toast.LENGTH_LONG).show()
        finish()
    }
}
