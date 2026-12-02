package com.local.videolib.player

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.ResolveInfo
import com.local.videolib.data.PrefsStore
import com.local.videolib.data.VideoItem
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SamsungVideoPlayerTest {
    private lateinit var controller: ActivityController<Activity>
    private val activity get() = controller.get()
    private val video = VideoItem(
        id = 7,
        uriString = "content://media/external_primary/video/media/7",
        name = "video.mp4",
        durationMs = 1_000,
        sizeBytes = 100,
        bucketId = 1,
        bucketName = "Movies",
        dateModified = 0,
    )

    @Before fun startActivity() {
        controller = Robolectric.buildActivity(Activity::class.java).setup()
    }

    @After fun destroyActivity() {
        controller.pause().stop().destroy()
    }

    @Test fun intentGrantsOnlyTemporaryReadAccessToTheSelectedVideo() {
        val intent = SamsungVideoPlayer.viewIntent(video.uri, video.mimeType)
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("com.samsung.android.video", intent.`package`)
        assertEquals(video.mimeType, intent.type)
        assertEquals(video.uri, intent.data)
        assertEquals(1, intent.clipData?.itemCount)
        assertEquals(video.uri, intent.clipData?.getItemAt(0)?.uri)
        assertEquals(Intent.FLAG_GRANT_READ_URI_PERMISSION, intent.flags)
        assertNull(intent.extras)
    }

    @Test fun libraryLaunchUsesTheSelectedPlayer() {
        val launchObserver = shadowOf(activity)
        PlayerActivity.start(activity, video)
        assertEquals(ComponentName(activity, PlayerActivity::class.java), launchObserver.nextStartedActivity.component)

        val expected = SamsungVideoPlayer.viewIntent(video.uri, video.mimeType)
        val samsungPackage = requireNotNull(expected.`package`)
        shadowOf(activity.packageManager).addResolveInfoForIntent(expected, ResolveInfo().apply {
            isDefault = true
            activityInfo = ActivityInfo().apply {
                packageName = samsungPackage
                name = "$samsungPackage.TestVideoActivity"
                exported = true
                enabled = true
                applicationInfo = ApplicationInfo().apply {
                    packageName = samsungPackage
                    flags = ApplicationInfo.FLAG_SYSTEM
                    enabled = true
                }
            }
        })
        PrefsStore(activity).useSamsungVideoPlayer = true
        PlayerActivity.start(activity, video)
        val launch = requireNotNull(launchObserver.nextStartedActivity)
        assertEquals(samsungPackage, launch.`package` ?: launch.component?.packageName)
        assertEquals(video.uri, launch.data)
        assertNull(launchObserver.nextStartedActivity)
    }

    @Test fun missingSamsungHandlerKeepsLibraryOpenWithoutStartingAnotherPlayer() {
        PrefsStore(activity).useSamsungVideoPlayer = true
        PlayerActivity.start(activity, video)
        assertNull(shadowOf(activity).nextStartedActivity)
    }
}
