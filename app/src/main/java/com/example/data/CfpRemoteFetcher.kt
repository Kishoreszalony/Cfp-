package com.example.data

import android.text.Html
import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit

data class FetchResult(
    val items: List<CfpCallEntity>,
    val failedSources: List<String>,
    val failedSourceKeys: Set<String>,
    val succeededCount: Int,
    val totalAttempts: Int
)

class CfpRemoteFetcher(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
) {
    private val userAgent = "CFP-desk/1.0 (Android; personal academic CFP tracker)"

    private val callKeywordsRegex = Regex(
        """\b(call\s+for\s+(?:papers|abstracts|proposals|contributions|submissions|chapters|essays|manuscripts|presentations|posters|nominations|panels)|cfp|cfa|special\s+issue|edited\s+volume|submission\s+deadline|abstract(?:s)?\s+(?:due|deadline)|paper(?:s)?\s+(?:due|deadline)|deadline\s*(?:for|:)|submit\s+(?:an?\s+)?(?:abstract|paper|proposal|manuscript)|prize|award\s+nominations|essay\s+competition)\b""",
        RegexOption.IGNORE_CASE
    )

    private val philTitleRegex = Regex("""^\s*\[\s*([^\]]+?)\s*\]\s*(?:([^:]{2,45}):\s*)?(.+?)\s*$""")
    private val placeRegex = Regex("""(?im)^(?:location|venue|place|where)\s*:\s*(.{2,110})$""")

    suspend fun fetchAllSources(
        onProgress: (String) -> Unit
    ): FetchResult = withContext(Dispatchers.IO) {
        val today = CfpDateUtils.todayIso()
        val year = CfpDateUtils.currentYear()
        val collected = mutableListOf<CfpCallEntity>()
        val failedSources = mutableListOf<String>()
        val failedKeys = mutableSetOf<String>()
        var attempts = 0
        var successes = 0
        val total = CfpConstants.PHILEVENTS_TOPICS.size + 2

        for ((index, pair) in CfpConstants.PHILEVENTS_TOPICS.withIndex()) {
            val (topicId, topicName) = pair
            attempts++
            onProgress("PhilEvents: $topicName ($attempts/$total)")
            if (index > 0) delay(500L)
            val url = "https://philevents.org/search/topic/$topicId?format=rss"
            val sourceKey = "philevents:$topicId"
            try {
                val body = httpGet(url)
                collected += parsePhilEventsRss(body, topicId, topicName, today)
                successes++
            } catch (_: Exception) {
                failedSources += "PhilEvents ($topicName)"
                failedKeys += sourceKey
            }
        }

        for (targetYear in listOf(year, year + 1)) {
            attempts++
            onProgress("EconBiz $targetYear ($attempts/$total)")
            delay(500L)
            val q = URLEncoder.encode("type:event AND date:$targetYear*", "UTF-8")
            val url = "https://api.econbiz.de/v1/search?q=$q&size=200"
            val sourceKey = "econbiz:$targetYear"
            try {
                val body = httpGet(url)
                collected += parseEconBizJson(body, targetYear, today)
                successes++
            } catch (_: Exception) {
                failedSources += "EconBiz ($targetYear)"
                failedKeys += sourceKey
            }
        }

        FetchResult(
            items = collected,
            failedSources = failedSources,
            failedSourceKeys = failedKeys,
            succeededCount = successes,
            totalAttempts = attempts
        )
    }

    private fun httpGet(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .header("Accept", "application/rss+xml, application/xml, application/json, */*;q=0.8")
            .build()
        client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
            return resp.body?.string().orEmpty()
        }
    }

    private fun cleanHtml(raw: String): String {
        if (raw.isBlank()) return ""
        val plain = Html.fromHtml(raw, Html.FROM_HTML_MODE_LEGACY).toString()
        return plain.lines()
            .map { it.replace(Regex("""\s+"""), " ").trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
    }

    private fun shortNote(text: String, maxLen: Int = 220): String {
        val collapsed = text.replace(Regex("""\s+"""), " ").trim()
        if (collapsed.length <= maxLen) return collapsed
        val cut = collapsed.substring(0, maxLen - 1).substringBeforeLast(' ', collapsed.substring(0, maxLen - 1))
        return cut.trimEnd(' ', ',', ';', ':', '-') + "…"
    }

    private fun inferType(rawType: String, title: String, text: String): String {
        val blob = "$rawType $title".lowercase(Locale.US)
        val full = "$blob ${text.take(400)}".lowercase(Locale.US)
        return when {
            listOf("prize", "award", "essay competition", "medal").any { blob.contains(it) } -> "Prize"
            listOf("special issue", "journal issue", "topical collection").any { full.contains(it) } -> "Journal issue"
            listOf("edited volume", "book chapters", "call for chapters", "anthology", "handbook").any { full.contains(it) } -> "Edited volume"
            listOf("workshop", "summer school", "winter school", "symposium", "colloquium").any { blob.contains(it) } -> "Workshop"
            listOf("seminar", "lecture series", "reading group", "webinar").any { blob.contains(it) } -> "Seminar"
            listOf("prize", "essay competition").any { full.contains(it) } -> "Prize"
            else -> "Conference"
        }
    }

    private fun parsePhilEventsRss(
        xmlText: String,
        topicId: Int,
        topicName: String,
        today: String
    ): List<CfpCallEntity> {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
        parser.setInput(StringReader(xmlText))

        val items = mutableListOf<CfpCallEntity>()
        var inItem = false
        var rawTitle = ""
        var rawLink = ""
        var rawGuid = ""
        var rawEncoded = ""
        var rawDesc = ""
        var currentTag = ""

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    val name = parser.name.orEmpty().lowercase(Locale.US)
                    if (name == "item") {
                        inItem = true
                        rawTitle = ""
                        rawLink = ""
                        rawGuid = ""
                        rawEncoded = ""
                        rawDesc = ""
                    } else if (inItem) {
                        currentTag = name
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inItem) {
                        val txt = parser.text.orEmpty()
                        when (currentTag) {
                            "title" -> rawTitle += txt
                            "link" -> rawLink += txt
                            "guid" -> rawGuid += txt
                            "encoded" -> rawEncoded += txt
                            "description" -> rawDesc += txt
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val name = parser.name.orEmpty().lowercase(Locale.US)
                    if (name == "item" && inItem) {
                        inItem = false
                        buildPhilEventsEntity(
                            rawTitle = rawTitle.replace(Regex("""\s+"""), " ").trim(),
                            rawLink = rawLink.trim(),
                            rawGuid = rawGuid.trim(),
                            bodyHtml = rawEncoded.ifBlank { rawDesc },
                            topicId = topicId,
                            topicName = topicName,
                            today = today
                        )?.let { items += it }
                    }
                    currentTag = ""
                }
            }
            eventType = parser.next()
        }
        return items
    }

    private fun buildPhilEventsEntity(
        rawTitle: String,
        rawLink: String,
        rawGuid: String,
        bodyHtml: String,
        topicId: Int,
        topicName: String,
        today: String
    ): CfpCallEntity? {
        if (rawTitle.isBlank()) return null
        val bodyText = cleanHtml(bodyHtml)
        var eventDates = ""
        var typePrefix = ""
        var title = rawTitle
        val m = philTitleRegex.matchEntire(rawTitle)
        if (m != null) {
            eventDates = m.groupValues[1].trim()
            typePrefix = m.groupValues[2].trim()
            title = m.groupValues[3].trim()
        }

        val combined = "$title\n$bodyText"
        val extracted = CfpDateUtils.extractDeadline(combined, today)
        val isCall = callKeywordsRegex.containsMatchIn(combined) || extracted.foundAny
        if (!isCall) return null
        if (extracted.foundAny && extracted.allPassed) return null
        if (extracted.deadlineIso.isBlank() && CfpDateUtils.isEventDatePast(eventDates, today)) return null

        val url = CfpDateUtils.sanitizeHttpsUrl(rawLink).ifBlank { CfpDateUtils.sanitizeHttpsUrl(rawGuid) }
        val place = placeRegex.find(bodyText)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        val key = if (url.isNotBlank()) "philevents:$url" else "philevents:${title.lowercase(Locale.US)}|${eventDates.lowercase(Locale.US)}"

        return CfpCallEntity(
            id = CfpDateUtils.stableId(key),
            title = title.ifBlank { rawTitle },
            field = "phil",
            type = inferType(typePrefix, title, bodyText),
            deadline = extracted.deadlineIso,
            deadlineAuto = extracted.deadlineIso.isNotBlank(),
            eventDates = eventDates,
            place = place,
            url = url,
            tagsJoined = topicName,
            note = shortNote(bodyText),
            source = "philevents",
            sourceKeysJoined = "philevents:$topicId"
        )
    }

    private fun firstString(obj: JSONObject, key: String): String {
        if (!obj.has(key) || obj.isNull(key)) return ""
        val v = obj.opt(key)
        return when (v) {
            is JSONArray -> {
                for (i in 0 until v.length()) {
                    val s = v.optString(i).trim()
                    if (s.isNotEmpty()) return s
                }
                ""
            }
            else -> v?.toString()?.trim().orEmpty()
        }
    }

    private fun stringList(obj: JSONObject, key: String): List<String> {
        if (!obj.has(key) || obj.isNull(key)) return emptyList()
        val v = obj.opt(key)
        return when (v) {
            is JSONArray -> (0 until v.length()).mapNotNull {
                val s = v.optString(it).trim()
                s.ifEmpty { null }
            }
            is String -> if (v.isNotBlank()) listOf(v.trim()) else emptyList()
            else -> emptyList()
        }
    }

    private fun parseEconBizJson(jsonText: String, year: Int, today: String): List<CfpCallEntity> {
        val root = JSONObject(jsonText)
        val hitsNode = root.opt("hits")
        val hitsArray = when (hitsNode) {
            is JSONObject -> hitsNode.optJSONArray("hits")
            is JSONArray -> hitsNode
            else -> null
        } ?: return emptyList()

        val items = mutableListOf<CfpCallEntity>()
        for (i in 0 until hitsArray.length()) {
            val hit = hitsArray.optJSONObject(i) ?: continue
            val rec = hit.optJSONObject("_source") ?: hit
            val title = firstString(rec, "title")
            if (title.isBlank()) continue

            val eventDates = firstString(rec, "date")
            if (eventDates.isBlank() || CfpDateUtils.isEventDatePast(eventDates, today)) continue

            val rawSub = firstString(rec, "date_submission")
            var deadlineIso = ""
            if (rawSub.isNotBlank()) {
                val subDates = CfpDateUtils.extractDates(rawSub).map { it.second }
                if (subDates.isNotEmpty()) {
                    val future = subDates.filter { it >= today }.sorted()
                    if (future.isEmpty()) continue
                    deadlineIso = future.first()
                }
            }

            val place = firstString(rec, "conference_place")
            val url = stringList(rec, "identifier_url")
                .firstNotNullOfOrNull { CfpDateUtils.sanitizeHttpsUrl(it).ifBlank { null } }
                .orEmpty()
            val institutions = stringList(rec, "institution")
            val subjects = stringList(rec, "subject").distinct().take(8)
            val genres = stringList(rec, "type_genre").joinToString(" ")

            val noteParts = buildList {
                if (institutions.isNotEmpty()) add("Organised by ${institutions.take(2).joinToString("; ")}")
                if (deadlineIso.isBlank()) add("Deadline not listed")
            }
            val note = shortNote(noteParts.joinToString(". "))
            val econId = firstString(rec, "id")
            val key = when {
                econId.isNotBlank() -> "econbiz:$econId"
                url.isNotBlank() -> "econbiz:$url"
                else -> "econbiz:${title.lowercase(Locale.US)}|${eventDates.lowercase(Locale.US)}"
            }

            items += CfpCallEntity(
                id = CfpDateUtils.stableId(key),
                title = title,
                field = "econ",
                type = inferType(genres, title, note),
                deadline = deadlineIso,
                deadlineAuto = false,
                eventDates = eventDates,
                place = place,
                url = url,
                tagsJoined = subjects.joinToString("|"),
                note = note,
                source = "econbiz",
                sourceKeysJoined = "econbiz:$year"
            )
        }
        return items
    }
}
