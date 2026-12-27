package mihon.feature.readingstatus

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.components.DropdownMenu
import mihon.domain.readingstatus.model.ReadingStatus
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.KeyboardArrowDown
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.TextButton
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource

private val ReadingStatus.label: StringResource
    get() = when (this) {
        ReadingStatus.Reading -> MR.strings.reading
        ReadingStatus.PlanToRead -> MR.strings.plan_to_read
        ReadingStatus.OnHold -> MR.strings.on_hold
        ReadingStatus.Completed -> MR.strings.completed
        ReadingStatus.Dropped -> MR.strings.dropped
        ReadingStatus.Rereading -> MR.strings.repeating
    }

private val ReadingStatus.color: Color
    get() = when (this) {
        ReadingStatus.Reading -> Color(0xFF2DBE60)
        ReadingStatus.PlanToRead -> Color(0xFFB45BD3)
        ReadingStatus.OnHold -> Color(0xFFEE964B)
        ReadingStatus.Completed -> Color(0xFF5BC8F5)
        ReadingStatus.Dropped -> Color(0xFFE0475B)
        ReadingStatus.Rereading -> Color(0xFF3A9DB5)
    }

@Composable
private fun StatusDot(status: ReadingStatus) {
    Box(
        modifier = Modifier
            .size(12.dp)
            .background(status.color, CircleShape),
    )
}

/**
 * The status of one entry, which opens the list of the others.
 */
@Composable
fun ReadingStatusPicker(
    status: ReadingStatus,
    onSelect: (ReadingStatus) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        AssistChip(
            onClick = { expanded = true },
            // Named, since the page also tells whether the series itself is ongoing
            label = { Text(stringResource(MR.strings.reading_status_label, stringResource(status.label))) },
            leadingIcon = { StatusDot(status) },
            trailingIcon = {
                Icon(
                    imageVector = MaterialSymbols.Rounded.KeyboardArrowDown,
                    contentDescription = stringResource(MR.strings.status),
                    modifier = Modifier.size(18.dp),
                )
            },
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            ReadingStatus.entries.forEach { entry ->
                DropdownMenuItem(
                    text = { Text(stringResource(entry.label)) },
                    leadingIcon = { StatusDot(entry) },
                    onClick = {
                        expanded = false
                        onSelect(entry)
                    },
                )
            }
        }
    }
}

/**
 * Narrows the library down to one status, or shows it whole when [selected] is null.
 */
@Composable
fun ReadingStatusFilterRow(
    selected: ReadingStatus?,
    counts: Map<ReadingStatus, Int>,
    onSelect: (ReadingStatus?) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = MaterialTheme.padding.small),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
    ) {
        FilterChip(
            selected = selected == null,
            onClick = { onSelect(null) },
            label = { Text("${stringResource(MR.strings.all)} ${counts.values.sum()}") },
        )
        ReadingStatus.entries.forEach { status ->
            val count = counts[status] ?: 0
            // The selected one stays, or there would be nothing left to show where one is
            if (count == 0 && status != selected) return@forEach
            FilterChip(
                selected = status == selected,
                onClick = { onSelect(status) },
                label = { Text("${stringResource(status.label)} $count") },
                leadingIcon = { StatusDot(status) },
            )
        }
    }
}

/**
 * Asks for the status to give several entries.
 */
@Composable
fun ReadingStatusDialog(
    onDismissRequest: () -> Unit,
    onSelect: (ReadingStatus) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(stringResource(MR.strings.status)) },
        text = {
            Column {
                ReadingStatus.entries.forEach { status ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .clickable { onSelect(status) }
                            .padding(MaterialTheme.padding.medium),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.medium),
                    ) {
                        StatusDot(status)
                        Text(stringResource(status.label))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismissRequest) {
                Text(stringResource(MR.strings.action_cancel))
            }
        },
    )
}
