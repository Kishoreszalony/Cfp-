package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CfpCallEntity
import com.example.data.CfpDateUtils
import com.example.ui.theme.DeepIndigo
import com.example.ui.theme.DeepIndigoDark
import com.example.ui.theme.ForestSuccess
import com.example.ui.theme.ForestSuccessDark
import com.example.ui.theme.ForestSuccessDarkBg
import com.example.ui.theme.ForestSuccessLight
import com.example.ui.theme.StarAmberBg
import com.example.ui.theme.StarAmberDarkBg
import com.example.ui.theme.StarAmberDarkText
import com.example.ui.theme.StarAmberText
import com.example.ui.theme.Vermilion
import com.example.ui.theme.VermilionDark

@Composable
fun CfpDeskHeader(
    counters: CfpCounters,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onExportIcs: () -> Unit,
    onOpenInomics: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.linearGradient(
                    colors = listOf(DeepIndigo, DeepIndigoDark)
                )
            )
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 16.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.displaySmall,
                        color = Color.White
                    )
                    Text(
                        text = stringResource(R.string.app_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.84f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = onRefresh,
                        enabled = !isRefreshing,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("refresh_feeds_button")
                    ) {
                        if (isRefreshing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = stringResource(R.string.action_refresh),
                                tint = Color.White
                            )
                        }
                    }

                    IconButton(
                        onClick = onExportIcs,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("export_ics_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = stringResource(R.string.action_export_ics),
                            tint = Color.White
                        )
                    }

                    OutlinedButton(
                        onClick = onOpenInomics,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("open_inomics_button")
                    ) {
                        Text(
                            text = "INOMICS",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = stringResource(R.string.action_inomics),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CounterTile(
                    value = counters.dueIn7Days,
                    label = stringResource(R.string.counter_due_7),
                    urgent = true,
                    modifier = Modifier.weight(1f)
                )
                CounterTile(
                    value = counters.dueIn30Days,
                    label = stringResource(R.string.counter_due_30),
                    urgent = false,
                    modifier = Modifier.weight(1f)
                )
                CounterTile(
                    value = counters.openCalls,
                    label = stringResource(R.string.counter_open),
                    urgent = false,
                    modifier = Modifier.weight(1f)
                )
                CounterTile(
                    value = counters.starred,
                    label = stringResource(R.string.counter_starred),
                    urgent = false,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun CounterTile(
    value: Int,
    label: String,
    urgent: Boolean,
    modifier: Modifier = Modifier
) {
    val bg = if (urgent) Vermilion.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.12f)
    val borderColor = if (urgent) Vermilion.copy(alpha = 0.75f) else Color.White.copy(alpha = 0.18f)

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.90f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun FocusTopicsCard(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onCheckedChange(!checked) }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.focus_topics_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = stringResource(R.string.focus_topics_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag("focus_topics_switch"),
                colors = SwitchDefaults.colors(
                    checkedTrackColor = DeepIndigo,
                    checkedThumbColor = Color.White
                )
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CfpCallCard(
    call: CfpCallEntity,
    onToggleStar: () -> Unit,
    onToggleSubmitted: () -> Unit,
    onToggleHidden: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onDeleteLocal: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val dark = isSystemInDarkTheme()
    val days = CfpDateUtils.daysLeft(call.deadline)
    val isUrgent = days != null && days in 0..7 && !call.isSubmitted
    val safeUrl = CfpDateUtils.sanitizeHttpsUrl(call.url)

    val accentColor = when {
        call.isSubmitted -> if (dark) ForestSuccessDark else ForestSuccess
        isUrgent -> if (dark) VermilionDark else Vermilion
        else -> MaterialTheme.colorScheme.primary
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("cfp_card_${call.id}"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(
                        color = accentColor,
                        topLeft = Offset.Zero,
                        size = Size(width = 4.dp.toPx(), height = size.height)
                    )
                }
                .padding(start = 16.dp, end = 14.dp, top = 14.dp, bottom = 12.dp)
        ) {
            // Deadline date + days left badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (call.deadline.isNotBlank()) {
                        CfpDateUtils.formatDisplayDate(call.deadline)
                    } else {
                        stringResource(R.string.deadline_not_listed)
                    },
                    style = if (call.deadline.isNotBlank()) {
                        MaterialTheme.typography.headlineSmall
                    } else {
                        MaterialTheme.typography.titleMedium
                    },
                    color = when {
                        call.deadline.isBlank() -> MaterialTheme.colorScheme.onSurfaceVariant
                        isUrgent -> accentColor
                        else -> MaterialTheme.colorScheme.primary
                    }
                )

                if (days != null) {
                    val badgeText = when {
                        days < 0 -> "${-days}d past"
                        days == 0 -> "Due today"
                        days == 1 -> "1 day left"
                        else -> "$days days left"
                    }
                    Surface(
                        shape = CircleShape,
                        color = if (isUrgent) {
                            if (dark) VermilionDark else Vermilion
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        }
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isUrgent) Color.White else MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (call.deadline.isNotBlank() && call.deadlineAuto) {
                Text(
                    text = stringResource(R.string.auto_deadline_note),
                    style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Title (clickable only if https://)
            Text(
                text = call.title,
                style = MaterialTheme.typography.titleLarge.copy(
                    textDecoration = if (safeUrl.isNotBlank()) TextDecoration.Underline else TextDecoration.None
                ),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = if (safeUrl.isNotBlank()) {
                    Modifier.clickable { onOpenUrl(safeUrl) }
                } else {
                    Modifier
                }
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Field & Type pills
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val fieldLabel = when (call.field) {
                    "phil" -> "Philosophy"
                    "econ" -> "Economics"
                    "both" -> "Philosophy & Economics"
                    else -> call.field
                }
                MetaPill(
                    text = fieldLabel,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
                MetaPill(
                    text = call.type,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (call.source == "local") {
                    MetaPill(
                        text = "This phone only",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            val metaDetails = buildList {
                if (call.eventDates.isNotBlank()) add("Event: ${call.eventDates}")
                if (call.place.isNotBlank()) add("Place: ${call.place}")
            }.joinToString(" · ")

            if (metaDetails.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = metaDetails,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (call.note.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = call.note,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }

            val tags = call.tagsList()
            if (tags.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    tags.forEach { tag ->
                        Surface(
                            shape = CircleShape,
                            color = Color.Transparent,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Spacer(modifier = Modifier.height(8.dp))

            // Action row with 48dp minimum touch targets
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val starBg = if (call.isStarred) {
                    if (dark) StarAmberDarkBg else StarAmberBg
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                }
                val starFg = if (call.isStarred) {
                    if (dark) StarAmberDarkText else StarAmberText
                } else {
                    MaterialTheme.colorScheme.onSurface
                }

                ActionChipButton(
                    label = stringResource(if (call.isStarred) R.string.action_starred else R.string.action_star),
                    icon = if (call.isStarred) Icons.Filled.Star else Icons.Outlined.StarBorder,
                    containerColor = starBg,
                    contentColor = starFg,
                    onClick = onToggleStar,
                    tag = "star_btn_${call.id}"
                )

                val subBg = if (call.isSubmitted) {
                    if (dark) ForestSuccessDarkBg else ForestSuccessLight
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                }
                val subFg = if (call.isSubmitted) {
                    if (dark) ForestSuccessDark else ForestSuccess
                } else {
                    MaterialTheme.colorScheme.onSurface
                }

                ActionChipButton(
                    label = stringResource(R.string.action_mark_submitted),
                    icon = if (call.isSubmitted) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                    containerColor = subBg,
                    contentColor = subFg,
                    onClick = onToggleSubmitted,
                    tag = "submitted_btn_${call.id}"
                )

                ActionChipButton(
                    label = stringResource(if (call.isHidden) R.string.action_unhide else R.string.action_hide),
                    icon = if (call.isHidden) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    onClick = onToggleHidden,
                    tag = "hide_btn_${call.id}"
                )

                if (safeUrl.isNotBlank()) {
                    Button(
                        onClick = { onOpenUrl(safeUrl) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = DeepIndigo,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("open_btn_${call.id}")
                    ) {
                        Text(
                            text = stringResource(R.string.action_open),
                            style = MaterialTheme.typography.labelLarge
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = stringResource(R.string.action_open),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                if (onDeleteLocal != null) {
                    IconButton(
                        onClick = onDeleteLocal,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("delete_local_btn_${call.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Delete phone-only call",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetaPill(
    text: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = containerColor
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = contentColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun ActionChipButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = containerColor,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor
            )
        }
    }
}
