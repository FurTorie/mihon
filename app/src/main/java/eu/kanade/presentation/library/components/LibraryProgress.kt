package eu.kanade.presentation.library.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.browse.components.SourceIcon
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.ui.library.LibraryItem

// Fixed rather than themed, as they sit on covers and must read the same on any of them
private val ReadColor = Color(0xFF5BC8F5)
private val UnreadColor = Color(0xFFEF5350)
private val CounterColor = Color(0xCC303030)

/**
 * How far along an entry is, as "read/released" with what is left to read next to it.
 */
@Composable
internal fun ReadingProgressCounter(
    progress: LibraryItem.Progress,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(CounterColor)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (progress.source != null) {
            SourceIcon(
                source = progress.source,
                modifier = Modifier
                    .padding(end = 4.dp)
                    .size(14.dp),
            )
        }
        Text(
            text = "${progress.read}/${progress.total}",
            color = Color.White,
            maxLines = 1,
            style = MaterialTheme.typography.labelSmall,
        )
        if (progress.unread > 0) {
            Text(
                text = "${progress.unread}",
                modifier = Modifier
                    .padding(start = 4.dp)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .background(UnreadColor)
                    .padding(horizontal = 3.dp),
                color = Color.White,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

/**
 * Marks an entry linked to a title on MyAnimeList.
 */
@Composable
internal fun MyAnimeListIcon(modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.brand_myanimelist),
        contentDescription = "MyAnimeList",
        modifier = modifier
            .size(20.dp)
            .clip(MaterialTheme.shapes.extraSmall),
    )
}

/**
 * The read part of the released chapters in blue, over what is left in red.
 */
@Composable
internal fun ReadingProgressBar(
    progress: LibraryItem.Progress,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(5.dp)
            .clip(CircleShape)
            .drawWithCache {
                val readWidth = size.width * progress.fraction
                // A few chapters out of hundreds would otherwise be too thin to see
                val width = if (progress.read > 0) maxOf(readWidth, size.height) else 0f
                val left = if (layoutDirection == LayoutDirection.Rtl) size.width - width else 0f
                onDrawBehind {
                    drawRect(UnreadColor)
                    drawRoundRect(
                        color = ReadColor,
                        topLeft = Offset(left, 0f),
                        size = Size(width, size.height),
                        cornerRadius = CornerRadius(size.height / 2),
                    )
                }
            },
    )
}

@PreviewLightDark
@Composable
private fun ReadingProgressPreview() {
    TachiyomiPreviewTheme {
        Column {
            listOf(0L to 12L, 1L to 1148L, 9L to 21L, 12L to 12L).forEach { (read, total) ->
                val progress = LibraryItem.Progress(read = read, total = total)
                ReadingProgressCounter(progress)
                ReadingProgressBar(progress)
            }
        }
    }
}
