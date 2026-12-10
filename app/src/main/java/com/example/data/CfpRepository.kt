package com.example.data

import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class RefreshSummary(
    val totalItems: Int,
    val succeededSources: Int,
    val totalSources: Int,
    val failedSources: List<String>,
    val allFailed: Boolean
)

class CfpRepository(
    private val dao: CfpDao,
    private val preferences: CfpPreferences,
    private val fetcher: CfpRemoteFetcher = CfpRemoteFetcher()
) {
    val allCalls: Flow<List<CfpCallEntity>> = dao.observeAllCalls()
    val prefsFlow: Flow<CfpFilterPrefs> = preferences.prefsFlow

    suspend fun setFieldTab(tab: FieldTab) = preferences.setFieldTab(tab)
    suspend fun setSearchQuery(query: String) = preferences.setSearchQuery(query)
    suspend fun setTypeFilter(type: String) = preferences.setTypeFilter(type)
    suspend fun setViewFilter(view: ViewFilter) = preferences.setViewFilter(view)
    suspend fun setFocusOnly(enabled: Boolean) = preferences.setFocusOnly(enabled)

    suspend fun toggleStar(id: String) = dao.toggleStar(id)
    suspend fun toggleSubmitted(id: String) = dao.toggleSubmitted(id)
    suspend fun toggleHidden(id: String) = dao.toggleHidden(id)
    suspend fun deleteLocalCall(id: String) = dao.deleteById(id)

    suspend fun addLocalCall(
        title: String,
        field: String,
        type: String,
        deadline: String,
        eventDates: String,
        place: String,
        url: String,
        tags: List<String>,
        note: String
    ) {
        val safeUrl = CfpDateUtils.sanitizeHttpsUrl(url)
        val id = "local-${System.currentTimeMillis()}-${CfpDateUtils.stableId(title).take(6)}"
        dao.upsert(
            CfpCallEntity(
                id = id,
                title = title.trim(),
                field = field,
                type = type,
                deadline = deadline.trim(),
                deadlineAuto = false,
                eventDates = eventDates.trim(),
                place = place.trim(),
                url = safeUrl,
                tagsJoined = tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString("|"),
                note = note.trim(),
                source = "local",
                sourceKeysJoined = "local"
            )
        )
    }

    suspend fun refreshFromWeb(onProgress: (String) -> Unit): RefreshSummary {
        val existingSnapshot = dao.getAllCallsSnapshot()
        val existingById = existingSnapshot.associateBy { it.id }
        val result = fetcher.fetchAllSources(onProgress)

        if (result.totalAttempts > 0 && result.succeededCount == 0) {
            return RefreshSummary(
                totalItems = existingSnapshot.size,
                succeededSources = 0,
                totalSources = result.totalAttempts,
                failedSources = result.failedSources,
                allFailed = true
            )
        }

        val today = CfpDateUtils.todayIso()
        val combined = mutableListOf<CfpCallEntity>()
        combined += result.items

        // Keep previous remote items for any source that failed so the app never goes empty
        if (result.failedSourceKeys.isNotEmpty()) {
            for (prev in existingSnapshot) {
                if (prev.source == "local") continue
                if (prev.sourceKeysSet().any { it in result.failedSourceKeys }) {
                    combined += prev
                }
            }
        }

        val mergedRemote = mergeCalls(combined, existingById, today)
        dao.deleteRemoteCalls()
        dao.upsertAll(mergedRemote)

        val timestamp = SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault()).format(Date())
        preferences.saveSyncStatus(timestamp, result.failedSources)

        return RefreshSummary(
            totalItems = mergedRemote.size,
            succeededSources = result.succeededCount,
            totalSources = result.totalAttempts,
            failedSources = result.failedSources,
            allFailed = false
        )
    }

    private fun mergeCalls(
        items: List<CfpCallEntity>,
        existingById: Map<String, CfpCallEntity>,
        today: String
    ): List<CfpCallEntity> {
        val map = LinkedHashMap<String, CfpCallEntity>()

        for (item in items) {
            val normUrl = item.url.trim().trimEnd('/').lowercase(Locale.US)
            val normTitle = item.title.lowercase(Locale.US).replace(Regex("""[^a-z0-9]+"""), " ").trim()
            val dedupKey = normUrl.ifBlank { "$normTitle|${item.eventDates.lowercase(Locale.US)}" }

            val prev = map[dedupKey]
            if (prev == null) {
                val oldFlags = existingById[item.id]
                map[dedupKey] = item.copy(
                    isStarred = oldFlags?.isStarred ?: item.isStarred,
                    isSubmitted = oldFlags?.isSubmitted ?: item.isSubmitted,
                    isHidden = oldFlags?.isHidden ?: item.isHidden
                )
            } else {
                val mergedTags = (prev.tagsList() + item.tagsList()).distinct().joinToString("|")
                val mergedKeys = (prev.sourceKeysSet() + item.sourceKeysSet()).joinToString("|")
                val mergedField = if (prev.field != item.field) "both" else prev.field
                val chooseNewDeadline = item.deadline.isNotBlank() &&
                    (prev.deadline.isBlank() || item.deadline < prev.deadline)
                val oldFlags = existingById[item.id]

                map[dedupKey] = prev.copy(
                    field = mergedField,
                    deadline = if (chooseNewDeadline) item.deadline else prev.deadline,
                    deadlineAuto = if (chooseNewDeadline) item.deadlineAuto else prev.deadlineAuto,
                    place = prev.place.ifBlank { item.place },
                    eventDates = prev.eventDates.ifBlank { item.eventDates },
                    note = prev.note.ifBlank { item.note },
                    url = prev.url.ifBlank { item.url },
                    tagsJoined = mergedTags,
                    sourceKeysJoined = mergedKeys,
                    isStarred = prev.isStarred || (oldFlags?.isStarred == true),
                    isSubmitted = prev.isSubmitted || (oldFlags?.isSubmitted == true),
                    isHidden = prev.isHidden || (oldFlags?.isHidden == true)
                )
            }
        }

        return map.values.filter { item ->
            when {
                item.deadline.isNotBlank() -> item.deadline >= today
                else -> !CfpDateUtils.isEventDatePast(item.eventDates, today)
            }
        }
    }
}
