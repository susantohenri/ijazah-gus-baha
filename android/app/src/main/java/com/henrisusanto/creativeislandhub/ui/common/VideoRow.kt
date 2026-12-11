package com.henrisusanto.creativeislandhub.ui.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.henrisusanto.creativeislandhub.R
import com.henrisusanto.creativeislandhub.data.model.Video
import java.util.Locale

/**
 * One video row used by the playlist and the Favorit list.
 *
 * When [onToggleBookmark] is set, a bookmark button is shown in the trailing
 * slot. Tapping that button does not trigger [onClick].
 */
@Composable
fun VideoRow(
    video: Video,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    supportingText: String = formatDuration(video.durationSeconds),
    isBookmarked: Boolean = false,
    onToggleBookmark: (() -> Unit)? = null,
    testTag: String? = null,
) {
    ListItem(
        modifier = modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(onClick = onClick),
        headlineContent = {
            Text(
                text = video.title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
        supportingContent = {
            Text(
                text = supportingText,
                style = MaterialTheme.typography.bodySmall,
            )
        },
        leadingContent = {
            Thumbnail(
                model = video.thumbnailUrl,
                contentDescription = stringResource(
                    R.string.video_thumbnail_description,
                    video.title,
                ),
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(8.dp)),
            )
        },
        trailingContent = onToggleBookmark?.let { toggle ->
            {
                IconButton(
                    onClick = toggle,
                    modifier = Modifier.testTag("bookmark_toggle_${video.id}"),
                ) {
                    Icon(
                        imageVector = if (isBookmarked) {
                            Icons.Filled.Bookmark
                        } else {
                            Icons.Outlined.BookmarkBorder
                        },
                        contentDescription = stringResource(
                            if (isBookmarked) R.string.remove_bookmark else R.string.add_bookmark,
                        ),
                    )
                }
            }
        },
    )
}

fun formatDuration(seconds: Int?): String {
    if (seconds == null) return "--:--"
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    val remainingSeconds = seconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, remainingSeconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, remainingSeconds)
    }
}
