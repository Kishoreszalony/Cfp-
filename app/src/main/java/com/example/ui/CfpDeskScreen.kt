package com.example.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.CfpConstants
import com.example.data.FieldTab
import com.example.data.ViewFilter
import com.example.ui.theme.Vermilion
import com.example.ui.theme.WarnBgDark
import com.example.ui.theme.WarnBgLight
import com.example.ui.theme.WarnTextDark
import com.example.ui.theme.WarnTextLight

@Composable
fun CfpDeskScreen(viewModel: CfpViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()

    var showAddSheet by remember { mutableStateOf(false) }
    var typeMenuExpanded by remember { mutableStateOf(false) }

    fun openHttpsUrl(url: String) {
        if (!url.startsWith("https://")) return
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        runCatching { context.startActivity(intent) }
    }

    fun shareIcsCalendar() {
        val icsText = viewModel.buildIcsExport()
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/calendar"
            putExtra(Intent.EXTRA_SUBJECT, "CFP desk deadlines.ics")
            putExtra(Intent.EXTRA_TEXT, icsText)
        }
        runCatching { context.startActivity(Intent.createChooser(intent, "Share CFP desk calendar (.ics)")) }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddSheet = true },
                containerColor = Vermilion,
                contentColor = Color.White,
                modifier = Modifier
                    .navigationBarsPadding()
                    .testTag("fab_add_call")
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.action_add_call))
                Text(
                    text = stringResource(R.string.action_add_call),
                    modifier = Modifier.padding(start = 6.dp)
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp),
                contentPadding = PaddingValues(bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "header") {
                    CfpDeskHeader(
                        counters = state.counters,
                        isRefreshing = state.isRefreshing,
                        onRefresh = { viewModel.refreshFeeds() },
                        onExportIcs = { shareIcsCalendar() },
                        onOpenInomics = { openHttpsUrl(CfpConstants.INOMICS_URL) }
                    )
                }

                // Sync status & failed source notice
                item(key = "status") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (state.isRefreshing) {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = state.progressLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            val updatedText = if (state.prefs.lastUpdatedLabel.isNotBlank()) {
                                "Last updated: ${state.prefs.lastUpdatedLabel}"
                            } else {
                                "Tap Refresh to fetch PhilEvents & EconBiz"
                            }
                            Text(
                                text = updatedText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (state.errorBanner != null) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (dark) WarnBgDark else WarnBgLight
                            ) {
                                Text(
                                    text = state.errorBanner.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (dark) WarnTextDark else WarnTextLight,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        if (state.prefs.failedSources.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (dark) WarnBgDark else WarnBgLight
                            ) {
                                Text(
                                    text = "Sources failed on last refresh (previous items kept): ${state.prefs.failedSources.joinToString(", ")}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (dark) WarnTextDark else WarnTextLight,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }

                // Discipline Tabs
                item(key = "tabs") {
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        val tabs = listOf(
                            FieldTab.ALL to stringResource(R.string.tab_all),
                            FieldTab.PHIL to stringResource(R.string.tab_philosophy),
                            FieldTab.ECON to stringResource(R.string.tab_economics)
                        )
                        tabs.forEachIndexed { idx, (tab, label) ->
                            SegmentedButton(
                                selected = state.prefs.fieldTab == tab,
                                onClick = { viewModel.setFieldTab(tab) },
                                shape = SegmentedButtonDefaults.itemShape(index = idx, count = tabs.size),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("tab_${tab.key}")
                            ) {
                                Text(label, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }

                // Search + Type + View Filters + Focus Topics Switch
                item(key = "filters") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = state.prefs.searchQuery,
                            onValueChange = { viewModel.setSearchQuery(it) },
                            placeholder = { Text(stringResource(R.string.search_placeholder)) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                            trailingIcon = {
                                if (state.prefs.searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                        Icon(Icons.Default.Clear, contentDescription = "Clear search")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("search_input")
                        )

                        // View filter row
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ViewFilter.entries) { view ->
                                FilterChip(
                                    selected = state.prefs.viewFilter == view,
                                    onClick = { viewModel.setViewFilter(view) },
                                    label = { Text(view.label) },
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("view_filter_${view.key}")
                                )
                            }
                        }

                        // Type filter dropdown
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box {
                                OutlinedButton(
                                    onClick = { typeMenuExpanded = true },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("type_filter_button")
                                ) {
                                    Text(
                                        text = if (state.prefs.typeFilter == "all") {
                                            "Type: All"
                                        } else {
                                            "Type: ${state.prefs.typeFilter}"
                                        }
                                    )
                                }
                                DropdownMenu(
                                    expanded = typeMenuExpanded,
                                    onDismissRequest = { typeMenuExpanded = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("All types") },
                                        onClick = {
                                            viewModel.setTypeFilter("all")
                                            typeMenuExpanded = false
                                        }
                                    )
                                    CfpConstants.CALL_TYPES.forEach { t ->
                                        DropdownMenuItem(
                                            text = { Text(t) },
                                            onClick = {
                                                viewModel.setTypeFilter(t)
                                                typeMenuExpanded = false
                                            }
                                        )
                                    }
                                }
                            }

                            Text(
                                text = "${state.calls.size} ${if (state.calls.size == 1) "call" else "calls"} · nearest first",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        FocusTopicsCard(
                            checked = state.prefs.focusOnly,
                            onCheckedChange = { viewModel.setFocusOnly(it) }
                        )
                    }
                }

                if (state.calls.isEmpty() && !state.isRefreshing) {
                    item(key = "empty") {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier.padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.EventNote,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(40.dp)
                                )
                                Text(
                                    text = stringResource(R.string.empty_calls_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.empty_calls_body),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(items = state.calls, key = { it.id }) { call ->
                        CfpCallCard(
                            call = call,
                            onToggleStar = { viewModel.toggleStar(call.id) },
                            onToggleSubmitted = { viewModel.toggleSubmitted(call.id) },
                            onToggleHidden = { viewModel.toggleHidden(call.id) },
                            onOpenUrl = { openHttpsUrl(it) },
                            onDeleteLocal = if (call.source == "local") {
                                { viewModel.deleteLocalCall(call.id) }
                            } else {
                                null
                            },
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }

                item(key = "footer") {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Sources & Calendar",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Live feeds from 12 PhilEvents topics and EconBiz v1 API. INOMICS RSS is excluded (degree programmes only); tap INOMICS above to browse calls directly.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            OutlinedButton(
                                onClick = { shareIcsCalendar() },
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("footer_export_ics_button")
                            ) {
                                Text("Share deadlines.ics calendar")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddSheet) {
        AddCallSheet(
            onDismiss = { showAddSheet = false },
            onSave = { title, field, type, deadline, eventDates, place, url, tagsCsv, note ->
                viewModel.addLocalCall(
                    title = title,
                    field = field,
                    type = type,
                    deadline = deadline,
                    eventDates = eventDates,
                    place = place,
                    url = url,
                    tagsCsv = tagsCsv,
                    note = note
                )
            }
        )
    }
}
