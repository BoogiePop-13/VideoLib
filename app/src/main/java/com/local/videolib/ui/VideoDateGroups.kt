package com.local.videolib.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.videolib.R
import com.local.videolib.data.VideoItem
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

internal class VideoDateGroups(videos: List<VideoItem>, zone: ZoneId = ZoneId.systemDefault()) {
    val sections = videos.groupBy { video ->
        val date = when {
            video.dateTaken > 0L -> video.dateTaken
            video.dateAdded > 0L -> video.dateAdded
            else -> video.dateModified
        }
        if (date > 0L) Instant.ofEpochMilli(date).atZone(zone).toLocalDate() else null
    }.entries.sortedWith(compareByDescending { it.key })

    // Index zero is the collapsible header. Each date adds one full-width item in every view mode.
    val videoIndices: Map<Any, Int> = buildMap {
        var index = 1
        for ((_, videosForDay) in sections) {
            index++
            for (video in videosForDay) put(video.uriString, index++)
        }
    }
}

internal fun videoDayHeadingKey(date: LocalDate?) = "video-day:$date"

@Composable
internal fun VideoDayHeading(date: LocalDate?, modifier: Modifier = Modifier) {
    val title = when {
        date == null -> stringResource(R.string.library_date_unknown)
        date.year == LocalDate.now().year ->
            stringResource(R.string.library_date_this_year_format, date.monthValue, date.dayOfMonth)
        else -> stringResource(R.string.library_date_other_year_format, date.year, date.monthValue, date.dayOfMonth)
    }
    Text(
        text = title,
        modifier = modifier.padding(top = 10.dp, bottom = 4.dp).semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
    )
}
