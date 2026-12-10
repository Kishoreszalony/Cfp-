package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.CfpCallEntity
import com.example.data.CfpDateUtils
import com.example.data.CfpFilterPrefs
import com.example.data.CfpRepository
import com.example.data.FieldTab
import com.example.data.ViewFilter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale

data class CfpCounters(
    val dueIn7Days: Int = 0,
    val dueIn30Days: Int = 0,
    val openCalls: Int = 0,
    val starred: Int = 0
)

data class CfpUiState(
    val calls: List<CfpCallEntity> = emptyList(),
    val allCallsCount: Int = 0,
    val counters: CfpCounters = CfpCounters(),
    val prefs: CfpFilterPrefs = CfpFilterPrefs(),
    val isRefreshing: Boolean = false,
    val progressLabel: String = "",
    val errorBanner: String? = null
)

class CfpViewModel(
    private val repository: CfpRepository
) : ViewModel() {

    private val isRefreshingFlow = MutableStateFlow(false)
    private val progressLabelFlow = MutableStateFlow("")
    private val errorBannerFlow = MutableStateFlow<String?>(null)

    val uiState: StateFlow<CfpUiState> = combine(
        repository.allCalls,
        repository.prefsFlow,
        isRefreshingFlow,
        progressLabelFlow,
        errorBannerFlow
    ) { allCalls, prefs, isRefreshing, progress, errorBanner ->
        val sorted = allCalls.sortedWith(
            compareBy<CfpCallEntity>(
                { if (it.deadline.isBlank()) 1 else 0 },
                { it.deadline.ifBlank { "9999-99-99" } },
                { it.title.lowercase(Locale.US) }
            )
        )

        val visibleBase = sorted.filter { !it.isHidden }
        val activeBase = if (prefs.focusOnly) {
            visibleBase.filter { CfpDateUtils.matchesFocusTopics(it) }
        } else {
            visibleBase
        }

        var due7 = 0
        var due30 = 0
        var openCount = 0
        var starredCount = 0
        for (item in activeBase) {
            if (!item.isSubmitted) openCount++
            if (item.isStarred) starredCount++
            val days = CfpDateUtils.daysLeft(item.deadline)
            if (!item.isSubmitted && days != null && days >= 0) {
                if (days <= 7) due7++
                if (days <= 30) due30++
            }
        }

        val query = prefs.searchQuery.trim().lowercase(Locale.US)
        val filtered = sorted.filter { item ->
            val viewPass = when (prefs.viewFilter) {
                ViewFilter.HIDDEN -> item.isHidden
                ViewFilter.OPEN -> !item.isHidden && !item.isSubmitted
                ViewFilter.WITH_DEADLINE -> !item.isHidden && !item.isSubmitted && item.deadline.isNotBlank()
                ViewFilter.STARRED -> !item.isHidden && item.isStarred
                ViewFilter.SUBMITTED -> !item.isHidden && item.isSubmitted
            }
            if (!viewPass) return@filter false

            val fieldPass = when (prefs.fieldTab) {
                FieldTab.ALL -> true
                FieldTab.PHIL -> item.field == "phil" || item.field == "both"
                FieldTab.ECON -> item.field == "econ" || item.field == "both"
            }
            if (!fieldPass) return@filter false

            if (prefs.typeFilter != "all" && item.type != prefs.typeFilter) return@filter false
            if (prefs.focusOnly && !CfpDateUtils.matchesFocusTopics(item)) return@filter false

            if (query.isNotEmpty()) {
                val hay = listOf(
                    item.title, item.place, item.note, item.eventDates,
                    item.type, item.source, item.tagsJoined
                ).joinToString(" ").lowercase(Locale.US)
                if (!hay.contains(query)) return@filter false
            }
            true
        }

        CfpUiState(
            calls = filtered,
            allCallsCount = allCalls.size,
            counters = CfpCounters(
                dueIn7Days = due7,
                dueIn30Days = due30,
                openCalls = openCount,
                starred = starredCount
            ),
            prefs = prefs,
            isRefreshing = isRefreshing,
            progressLabel = progress,
            errorBanner = errorBanner
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CfpUiState()
    )

    init {
        viewModelScope.launch {
            val existing = repository.allCalls.first()
            if (existing.isEmpty()) {
                refreshFeeds()
            }
        }
    }

    fun refreshFeeds() {
        if (isRefreshingFlow.value) return
        viewModelScope.launch {
            isRefreshingFlow.value = true
            errorBannerFlow.value = null
            progressLabelFlow.value = "Connecting to PhilEvents & EconBiz…"
            try {
                val summary = repository.refreshFromWeb { label ->
                    progressLabelFlow.value = label
                }
                if (summary.allFailed) {
                    errorBannerFlow.value = "Every remote source failed. Kept previously saved calls."
                }
            } catch (_: Exception) {
                errorBannerFlow.value = "Could not reach feeds right now. Showing saved calls."
            } finally {
                isRefreshingFlow.value = false
                progressLabelFlow.value = ""
            }
        }
    }

    fun setFieldTab(tab: FieldTab) = viewModelScope.launch { repository.setFieldTab(tab) }
    fun setSearchQuery(q: String) = viewModelScope.launch { repository.setSearchQuery(q) }
    fun setTypeFilter(type: String) = viewModelScope.launch { repository.setTypeFilter(type) }
    fun setViewFilter(view: ViewFilter) = viewModelScope.launch { repository.setViewFilter(view) }
    fun setFocusOnly(enabled: Boolean) = viewModelScope.launch { repository.setFocusOnly(enabled) }

    fun toggleStar(id: String) = viewModelScope.launch { repository.toggleStar(id) }
    fun toggleSubmitted(id: String) = viewModelScope.launch { repository.toggleSubmitted(id) }
    fun toggleHidden(id: String) = viewModelScope.launch { repository.toggleHidden(id) }
    fun deleteLocalCall(id: String) = viewModelScope.launch { repository.deleteLocalCall(id) }

    fun addLocalCall(
        title: String,
        field: String,
        type: String,
        deadline: String,
        eventDates: String,
        place: String,
        url: String,
        tagsCsv: String,
        note: String
    ) {
        viewModelScope.launch {
            val tags = tagsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            repository.addLocalCall(
                title = title,
                field = field,
                type = type,
                deadline = deadline,
                eventDates = eventDates,
                place = place,
                url = url,
                tags = tags,
                note = note
            )
        }
    }

    fun buildIcsExport(): String = CfpDateUtils.buildIcs(uiState.value.calls)

    class Factory(private val repository: CfpRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = CfpViewModel(repository) as T
    }
}
