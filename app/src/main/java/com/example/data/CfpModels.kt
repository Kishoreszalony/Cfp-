package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Entity(tableName = "cfp_calls")
data class CfpCallEntity(
    @PrimaryKey val id: String,
    val title: String,
    val field: String, // "phil", "econ", "both"
    val type: String, // Conference, Workshop, Journal issue, Edited volume, Prize, Seminar
    val deadline: String, // YYYY-MM-DD or ""
    val deadlineAuto: Boolean,
    val eventDates: String,
    val place: String,
    val url: String, // https://... or ""
    val tagsJoined: String, // pipe-delimited tags
    val note: String,
    val source: String, // "philevents", "econbiz", "local"
    val sourceKeysJoined: String, // pipe-delimited keys for failure retention
    val isStarred: Boolean = false,
    val isSubmitted: Boolean = false,
    val isHidden: Boolean = false
) {
    fun tagsList(): List<String> =
        tagsJoined.split("|").map { it.trim() }.filter { it.isNotEmpty() }

    fun sourceKeysSet(): Set<String> =
        sourceKeysJoined.split("|").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
}

enum class FieldTab(val key: String) {
    ALL("all"),
    PHIL("phil"),
    ECON("econ");

    companion object {
        fun fromKey(key: String): FieldTab = entries.firstOrNull { it.key == key } ?: ALL
    }
}

enum class ViewFilter(val key: String, val label: String) {
    OPEN("open", "Open"),
    WITH_DEADLINE("deadline", "With a deadline"),
    STARRED("starred", "Starred"),
    SUBMITTED("submitted", "Submitted"),
    HIDDEN("hidden", "Hidden");

    companion object {
        fun fromKey(key: String): ViewFilter = entries.firstOrNull { it.key == key } ?: OPEN
    }
}

object CfpConstants {
    val CALL_TYPES = listOf(
        "Conference",
        "Workshop",
        "Journal issue",
        "Edited volume",
        "Prize",
        "Seminar"
    )

    val PHILEVENTS_TOPICS: List<Pair<Int, String>> = listOf(
        573 to "metaphysics and epistemology",
        601 to "value theory",
        631 to "science/logic/mathematics",
        626 to "history of Western philosophy",
        622 to "philosophical traditions",
        613 to "social and political",
        608 to "applied ethics",
        640 to "gender/race/sexuality",
        581 to "Asian philosophy",
        584 to "Africana philosophy",
        600 to "philosophy of law",
        590 to "continental"
    )

    val FOCUS_KEYWORDS = listOf(
        "caste", "dalit", "adivasi", "ambedkar", "injustice", "justice",
        "exclusion", "inclusion", "social and political", "feminist",
        "gender", "race", "asian", "indian", "buddhist", "africana",
        "development", "labour", "inequality", "poverty", "welfare",
        "social policy", "ppe", "political economy"
    )

    const val INOMICS_URL = "https://inomics.com/top/calls-for-papers"
}

object CfpDateUtils {
    private val isoRegex = Regex("""\b(20\d{2})-(0?[1-9]|1[0-2])-(0?[1-9]|[12]\d|3[01])\b""")
    private val months = mapOf(
        "jan" to 1, "january" to 1,
        "feb" to 2, "february" to 2,
        "mar" to 3, "march" to 3,
        "apr" to 4, "april" to 4,
        "may" to 5,
        "jun" to 6, "june" to 6,
        "jul" to 7, "july" to 7,
        "aug" to 8, "august" to 8,
        "sep" to 9, "sept" to 9, "september" to 9,
        "oct" to 10, "october" to 10,
        "nov" to 11, "november" to 11,
        "dec" to 12, "december" to 12
    )
    private const val MONTH_PAT =
        """(?:Jan(?:uary)?|Feb(?:ruary)?|Mar(?:ch)?|Apr(?:il)?|May|Jun(?:e)?|Jul(?:y)?|Aug(?:ust)?|Sep(?:t(?:ember)?)?|Oct(?:ober)?|Nov(?:ember)?|Dec(?:ember)?)"""

    private val mdyRegex = Regex(
        """\b($MONTH_PAT)\.?\s+([0-3]?\d)(?:st|nd|rd|th)?,?\s+(20\d{2})\b""",
        RegexOption.IGNORE_CASE
    )
    private val dmyRegex = Regex(
        """\b([0-3]?\d)(?:st|nd|rd|th)?\.?\s+(?:of\s+)?($MONTH_PAT)\.?,?\s+(20\d{2})\b""",
        RegexOption.IGNORE_CASE
    )
    private val slashRegex = Regex("""\b([0-3]?\d)[/.]([0-3]?\d)[/.](20\d{2})\b""")

    private val deadlineCueRegex = Regex(
        """\b(deadline(?:s)?|due(?:\s+by|\s+date|\s+on)?|submit(?:ted|ting)?|submission(?:s)?(?:\s+deadline|\s+due|\s+by|\s+closes?)?|closing\s+date|no\s+later\s+than|applications?\s+due|nominations?\s+due)\b""",
        RegexOption.IGNORE_CASE
    )

    fun todayIso(): String {
        val cal = Calendar.getInstance()
        return formatIso(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
    }

    fun currentYear(): Int = Calendar.getInstance().get(Calendar.YEAR)

    fun formatIso(year: Int, month: Int, day: Int): String =
        String.format(Locale.US, "%04d-%02d-%02d", year, month, day)

    fun isValidDate(year: Int, month: Int, day: Int): Boolean {
        if (month !in 1..12 || day !in 1..31) return false
        val cal = Calendar.getInstance()
        cal.isLenient = false
        return try {
            cal.set(year, month - 1, day, 0, 0, 0)
            cal.time
            true
        } catch (_: Exception) {
            false
        }
    }

    fun parseIsoToEpochDay(iso: String): Long? {
        val m = isoRegex.find(iso.trim()) ?: return null
        val y = m.groupValues[1].toIntOrNull() ?: return null
        val mo = m.groupValues[2].toIntOrNull() ?: return null
        val d = m.groupValues[3].toIntOrNull() ?: return null
        if (!isValidDate(y, mo, d)) return null
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(y, mo - 1, d, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis / 86_400_000L
    }

    fun daysLeft(deadlineIso: String): Int? {
        if (deadlineIso.isBlank()) return null
        val targetDay = parseIsoToEpochDay(deadlineIso) ?: return null
        val todayDay = parseIsoToEpochDay(todayIso()) ?: return null
        return (targetDay - todayDay).toInt()
    }

    fun formatDisplayDate(deadlineIso: String): String {
        if (deadlineIso.isBlank()) return ""
        return try {
            val inFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val outFmt = SimpleDateFormat("d MMM yyyy", Locale.getDefault())
            val date: Date = inFmt.parse(deadlineIso) ?: return deadlineIso
            outFmt.format(date)
        } catch (_: Exception) {
            deadlineIso
        }
    }

    fun extractDates(text: String): List<Pair<Int, String>> {
        val results = mutableListOf<Pair<Int, String>>()
        val seenRanges = mutableListOf<IntRange>()

        for (m in isoRegex.findAll(text)) {
            val y = m.groupValues[1].toInt()
            val mo = m.groupValues[2].toInt()
            val d = m.groupValues[3].toInt()
            if (isValidDate(y, mo, d)) {
                results += m.range.first to formatIso(y, mo, d)
                seenRanges += m.range
            }
        }
        for (m in mdyRegex.findAll(text)) {
            val mo = months[m.groupValues[1].lowercase(Locale.US)] ?: continue
            val d = m.groupValues[2].toInt()
            val y = m.groupValues[3].toInt()
            if (isValidDate(y, mo, d)) {
                results += m.range.first to formatIso(y, mo, d)
                seenRanges += m.range
            }
        }
        for (m in dmyRegex.findAll(text)) {
            val d = m.groupValues[1].toInt()
            val mo = months[m.groupValues[2].lowercase(Locale.US)] ?: continue
            val y = m.groupValues[3].toInt()
            if (isValidDate(y, mo, d)) {
                results += m.range.first to formatIso(y, mo, d)
                seenRanges += m.range
            }
        }
        for (m in slashRegex.findAll(text)) {
            if (seenRanges.any { m.range.first in it }) continue
            val a = m.groupValues[1].toInt()
            val b = m.groupValues[2].toInt()
            val y = m.groupValues[3].toInt()
            val pair = when {
                a > 12 && b in 1..12 -> b to a
                b > 12 && a in 1..12 -> a to b
                b in 1..12 && a in 1..31 -> b to a
                else -> null
            } ?: continue
            if (isValidDate(y, pair.first, pair.second)) {
                results += m.range.first to formatIso(y, pair.first, pair.second)
            }
        }
        return results.sortedBy { it.first }
    }

    data class DeadlineExtraction(
        val deadlineIso: String,
        val foundAny: Boolean,
        val allPassed: Boolean
    )

    fun extractDeadline(text: String, todayIso: String = todayIso()): DeadlineExtraction {
        val candidates = mutableListOf<String>()
        for (cue in deadlineCueRegex.findAll(text)) {
            val startAfter = (cue.range.last + 1).coerceAtMost(text.length)
            val endAfter = (startAfter + 140).coerceAtMost(text.length)
            val afterDates = extractDates(text.substring(startAfter, endAfter))
            if (afterDates.isNotEmpty()) {
                afterDates.take(2).forEach { candidates += it.second }
            } else {
                val lineStart = text.lastIndexOf('\n', cue.range.first).let { if (it < 0) 0 else it + 1 }
                val startBefore = maxOf(lineStart, cue.range.first - 40)
                val beforeDates = extractDates(text.substring(startBefore, cue.range.first))
                if (beforeDates.isNotEmpty()) {
                    candidates += beforeDates.last().second
                }
            }
        }
        if (candidates.isEmpty()) return DeadlineExtraction("", false, false)
        val future = candidates.filter { it >= todayIso }.sorted()
        return if (future.isNotEmpty()) {
            DeadlineExtraction(future.first(), true, false)
        } else {
            DeadlineExtraction("", true, true)
        }
    }

    fun isEventDatePast(eventDates: String, todayIso: String = todayIso()): Boolean {
        if (eventDates.isBlank()) return false
        val dates = extractDates(eventDates).map { it.second }
        if (dates.isNotEmpty()) return dates.max() < todayIso
        val years = Regex("""\b(20\d{2})\b""").findAll(eventDates)
            .mapNotNull { it.groupValues[1].toIntOrNull() }.toList()
        if (years.isNotEmpty()) return "${years.max()}-12-31" < todayIso
        return false
    }

    fun matchesFocusTopics(call: CfpCallEntity): Boolean {
        val hay = "${call.title} ${call.tagsJoined}".lowercase(Locale.US)
        return CfpConstants.FOCUS_KEYWORDS.any { hay.contains(it) }
    }

    fun sanitizeHttpsUrl(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.startsWith("https://")) trimmed else ""
    }

    fun stableId(key: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray(Charsets.UTF_8))
        return digest.take(8).joinToString("") { "%02x".format(it) }
    }

    fun foldIcsLine(line: String, limitOctets: Int = 75): String {
        if (line.toByteArray(Charsets.UTF_8).size <= limitOctets) return line
        val out = StringBuilder()
        var currentBytes = 0
        var maxBytes = limitOctets
        for (ch in line) {
            val chBytes = ch.toString().toByteArray(Charsets.UTF_8).size
            if (currentBytes + chBytes > maxBytes && currentBytes > 0) {
                out.append("\r\n ")
                currentBytes = 0
                maxBytes = limitOctets - 1
            }
            out.append(ch)
            currentBytes += chBytes
        }
        return out.toString()
    }

    private fun escapeIcs(s: String): String = s
        .replace("\\", "\\\\")
        .replace(";", "\\;")
        .replace(",", "\\,")
        .replace("\r\n", "\\n")
        .replace("\n", "\\n")
        .replace("\r", "\\n")

    fun buildIcs(calls: List<CfpCallEntity>): String {
        val lines = mutableListOf(
            "BEGIN:VCALENDAR",
            "VERSION:2.0",
            "PRODID:-//CFP desk//Philosophy and Economics CFPs//EN",
            "CALSCALE:GREGORIAN",
            "METHOD:PUBLISH",
            "X-WR-CALNAME:CFP desk deadlines"
        )
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val outFmt = SimpleDateFormat("yyyyMMdd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        for (item in calls) {
            if (item.deadline.isBlank() || item.isHidden) continue
            val start = try { fmt.parse(item.deadline) } catch (_: Exception) { null } ?: continue
            val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                time = start
                add(Calendar.DAY_OF_MONTH, 1)
            }
            val dtStart = outFmt.format(start)
            val dtEnd = outFmt.format(cal.time)
            val desc = buildList {
                add("${item.field.uppercase(Locale.US)} — ${item.type}")
                if (item.eventDates.isNotBlank()) add("Event dates: ${item.eventDates}")
                if (item.place.isNotBlank()) add("Place: ${item.place}")
                if (item.note.isNotBlank()) add(item.note)
                if (item.deadlineAuto) add("Deadline read automatically; confirm on the call.")
                if (item.url.isNotBlank()) add("Call: ${item.url}")
            }.joinToString("\n")

            lines += "BEGIN:VEVENT"
            lines += "UID:${item.id}@cfp-desk"
            lines += "DTSTAMP:${dtStart}T000000Z"
            lines += "DTSTART;VALUE=DATE:$dtStart"
            lines += "DTEND;VALUE=DATE:$dtEnd"
            lines += "SUMMARY:${escapeIcs(item.title)} [CFP]"
            lines += "DESCRIPTION:${escapeIcs(desc)}"
            if (item.place.isNotBlank()) lines += "LOCATION:${escapeIcs(item.place)}"
            if (item.url.isNotBlank()) lines += "URL:${item.url}"
            lines += "END:VEVENT"
        }
        lines += "END:VCALENDAR"
        return lines.joinToString("\r\n") { foldIcsLine(it) } + "\r\n"
    }
}
