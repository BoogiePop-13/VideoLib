package com.local.videolib.ui

import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VideoSharingTest {
    @Test fun oneVideoUsesSingleSendSoSingleFileReceiversAreIncluded() {
        assertEquals(Intent.ACTION_SEND, videoShareOptions(listOf("video/mp4"))?.action)
    }

    @Test fun mp4VideosUseTheirSpecificMimeType() {
        assertEquals("video/mp4", videoShareOptions(listOf("video/mp4"))?.mimeType)
    }

    @Test fun multipleVideosUseMultipleSend() {
        assertEquals(Intent.ACTION_SEND_MULTIPLE,
            videoShareOptions(listOf("video/mp4", "video/x-matroska"))?.action)
    }

    @Test fun mixedVideoFormatsUseTheVideoFamily() {
        assertEquals("video/*",
            videoShareOptions(listOf("video/mp4", "video/x-matroska"))?.mimeType)
    }

    @Test fun matchingFormatsKeepTheSpecificMimeTypeWhenSharingMultipleVideos() {
        assertEquals(VideoShareOptions(Intent.ACTION_SEND_MULTIPLE, "video/mp4"),
            videoShareOptions(listOf("video/mp4", "video/mp4")))
    }

    @Test fun mimeTypesAreComparedWithoutCaseOrSurroundingWhitespace() {
        assertEquals("video/mp4",
            videoShareOptions(listOf(" VIDEO/MP4 ", "video/mp4"))?.mimeType)
    }

    @Test fun unknownVideoTypesUseTheVideoFamily() {
        for (type in listOf("", "application/octet-stream", "video/")) {
            assertEquals(VideoShareOptions(Intent.ACTION_SEND, "video/*"), videoShareOptions(listOf(type)))
        }
    }

    @Test fun partiallyUnknownFormatsUseTheVideoFamily() {
        assertEquals("video/*", videoShareOptions(listOf("video/mp4", ""))?.mimeType)
    }

    @Test fun emptySelectionHasNoShareRequest() {
        assertNull(videoShareOptions(emptyList()))
    }
}
