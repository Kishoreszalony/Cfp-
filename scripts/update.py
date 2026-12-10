#!/usr/bin/env python3
"""
CFP desk updater (Python standard library only).

Fetches open calls for papers, conferences, workshops, journal special issues,
edited volumes, seminars, and prizes in Philosophy and Economics from:
  1. PhilEvents topic RSS feeds (12 topics)
  2. EconBiz v1 search API (current year and next year)
  3. data/manual.json (user-maintained shared list)

Writes:
  - docs/data.json
  - docs/deadlines.ics (RFC 5545 all-day events with 75-octet UTF-8 line folding)
"""

from __future__ import annotations

import datetime as dt
import hashlib
import html
import json
import re
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
import xml.etree.ElementTree as ET
from pathlib import Path
from typing import Any

USER_AGENT = (
    "CFP-desk/1.0 (+https://github.com/cfp-desk; personal academic CFP tracker)"
)
REQUEST_TIMEOUT_SEC = 25
POLITE_DELAY_SEC = 2.0

PHILEVENTS_TOPICS: list[tuple[int, str]] = [
    (573, "metaphysics and epistemology"),
    (601, "value theory"),
    (631, "science/logic/mathematics"),
    (626, "history of Western philosophy"),
    (622, "philosophical traditions"),
    (613, "social and political"),
    (608, "applied ethics"),
    (640, "gender/race/sexuality"),
    (581, "Asian philosophy"),
    (584, "Africana philosophy"),
    (600, "philosophy of law"),
    (590, "continental"),
]

VALID_FIELDS = {"phil", "econ", "both"}
VALID_TYPES = {
    "Conference",
    "Workshop",
    "Journal issue",
    "Edited volume",
    "Prize",
    "Seminar",
}

MONTHS: dict[str, int] = {
    "jan": 1,
    "january": 1,
    "feb": 2,
    "february": 2,
    "mar": 3,
    "march": 3,
    "apr": 4,
    "april": 4,
    "may": 5,
    "jun": 6,
    "june": 6,
    "jul": 7,
    "july": 7,
    "aug": 8,
    "august": 8,
    "sep": 9,
    "sept": 9,
    "september": 9,
    "oct": 10,
    "october": 10,
    "nov": 11,
    "november": 11,
    "dec": 12,
    "december": 12,
}

MONTH_PATTERN = (
    r"(?:Jan(?:uary)?|Feb(?:ruary)?|Mar(?:ch)?|Apr(?:il)?|May|Jun(?:e)?|"
    r"Jul(?:y)?|Aug(?:ust)?|Sep(?:t(?:ember)?)?|Oct(?:ober)?|"
    r"Nov(?:ember)?|Dec(?:ember)?)"
)

CALL_KEYWORDS_RE = re.compile(
    r"\b("
    r"call\s+for\s+(?:papers|abstracts|proposals|contributions|submissions|"
    r"chapters|essays|manuscripts|presentations|posters|nominations|panels)|"
    r"cfp|cfa|special\s+issue|edited\s+volume|submission\s+deadline|"
    r"abstract(?:s)?\s+(?:due|deadline)|paper(?:s)?\s+(?:due|deadline)|"
    r"deadline\s*(?:for|:)|submit\s+(?:an?\s+)?(?:abstract|paper|proposal|manuscript)|"
    r"prize|award\s+nominations|essay\s+competition"
    r")\b",
    re.IGNORECASE,
)

DEADLINE_CUE_RE = re.compile(
    r"\b("
    r"deadline(?:s)?|due(?:\s+by|\s+date|\s+on)?|submit(?:ted|ting)?|"
    r"submission(?:s)?(?:\s+deadline|\s+due|\s+by|\s+closes?)?|"
    r"closing\s+date|no\s+later\s+than|applications?\s+due|"
    r"nominations?\s+due|send\s+(?:abstracts?|papers?|proposals?)\s+by"
    r")\b",
    re.IGNORECASE,
)

DATE_ISO_RE = re.compile(r"\b(20\d{2})-(0?[1-9]|1[0-2])-(0?[1-9]|[12]\d|3[01])\b")
DATE_MDY_RE = re.compile(
    rf"\b({MONTH_PATTERN})\.?\s+([0-3]?\d)(?:st|nd|rd|th)?,?\s+(20\d{{2}})\b",
    re.IGNORECASE,
)
DATE_DMY_RE = re.compile(
    rf"\b([0-3]?\d)(?:st|nd|rd|th)?\.?\s+(?:of\s+)?({MONTH_PATTERN})\.?,?\s+(20\d{{2}})\b",
    re.IGNORECASE,
)
DATE_SLASH_RE = re.compile(
    r"\b([0-3]?\d)[/.]([0-3]?\d)[/.](20\d{2})\b"
)

PHILEVENTS_TITLE_RE = re.compile(
    r"^\s*\[\s*([^\]]+?)\s*\]\s*(?:([^:]{2,45}):\s*)?(.+?)\s*$"
)

TAG_STRIP_RE = re.compile(r"<[^>]+>")
WHITESPACE_RE = re.compile(r"\s+")


def clean_html(raw: str) -> str:
    if not raw:
        return ""
    text = re.sub(r"(?i)<\s*(?:br|p|div|li|tr|h[1-6])\b[^>]*>", "\n", raw)
    text = TAG_STRIP_RE.sub(" ", text)
    text = html.unescape(text)
    lines = [WHITESPACE_RE.sub(" ", line).strip() for line in text.splitlines()]
    return "\n".join(line for line in lines if line)


def collapse_ws(text: str) -> str:
    return WHITESPACE_RE.sub(" ", (text or "").strip())


def sanitize_https_url(url: str) -> str:
    candidate = (url or "").strip()
    if candidate.startswith("https://"):
        return candidate
    return ""


def make_stable_id(key: str) -> str:
    return hashlib.sha256(key.encode("utf-8")).hexdigest()[:16]


def parse_iso_date(value: str) -> dt.date | None:
    if not value:
        return None
    m = DATE_ISO_RE.search(value.strip())
    if not m:
        return None
    try:
        return dt.date(int(m.group(1)), int(m.group(2)), int(m.group(3)))
    except ValueError:
        return None


def extract_dates_from_text(text: str) -> list[tuple[int, dt.date]]:
    """Return list of (start_char_index, date) found in text."""
    found: list[tuple[int, dt.date]] = []
    seen_spans: set[tuple[int, int]] = set()

    for m in DATE_ISO_RE.finditer(text):
        try:
            d = dt.date(int(m.group(1)), int(m.group(2)), int(m.group(3)))
            found.append((m.start(), d))
            seen_spans.add(m.span())
        except ValueError:
            pass

    for m in DATE_MDY_RE.finditer(text):
        month_num = MONTHS.get(m.group(1).lower())
        if month_num:
            try:
                d = dt.date(int(m.group(3)), month_num, int(m.group(2)))
                found.append((m.start(), d))
                seen_spans.add(m.span())
            except ValueError:
                pass

    for m in DATE_DMY_RE.finditer(text):
        month_num = MONTHS.get(m.group(2).lower())
        if month_num:
            try:
                d = dt.date(int(m.group(3)), month_num, int(m.group(1)))
                found.append((m.start(), d))
                seen_spans.add(m.span())
            except ValueError:
                pass

    for m in DATE_SLASH_RE.finditer(text):
        if any(s <= m.start() < e for s, e in seen_spans):
            continue
        a, b, y = int(m.group(1)), int(m.group(2)), int(m.group(3))
        # Unambiguous slash/dot dates: if a > 12 it is DD/MM/YYYY; if b > 12 it is MM/DD/YYYY;
        # otherwise default to DD/MM/YYYY (common in international academic CFPs).
        try:
            if a > 12 and 1 <= b <= 12:
                d = dt.date(y, b, a)
            elif b > 12 and 1 <= a <= 12:
                d = dt.date(y, a, b)
            elif 1 <= b <= 12 and 1 <= a <= 31:
                d = dt.date(y, b, a)
            else:
                continue
            found.append((m.start(), d))
        except ValueError:
            pass

    found.sort(key=lambda pair: pair[0])
    return found


def extract_deadline_from_text(
    text: str, today: dt.date
) -> tuple[str, bool, bool]:
    """
    Find deadline dates appearing shortly after cue words ('deadline', 'due',
    'submit', 'submission', etc.).

    Returns:
        (deadline_iso_or_empty, found_any_deadline_date, all_deadlines_passed)
    """
    candidates: list[dt.date] = []

    for cue in DEADLINE_CUE_RE.finditer(text):
        window_after = text[cue.end() : cue.end() + 140]
        dates_after = extract_dates_from_text(window_after)
        if dates_after:
            # Take dates appearing right after the cue (up to 2, e.g. abstract + full paper)
            for _, d in dates_after[:2]:
                candidates.append(d)
        else:
            # Also check immediately before the cue on the same line (e.g. "May 1, 2027 deadline")
            line_start = text.rfind("\n", 0, cue.start()) + 1
            window_before = text[max(line_start, cue.start() - 40) : cue.start()]
            dates_before = extract_dates_from_text(window_before)
            if dates_before:
                candidates.append(dates_before[-1][1])

    if not candidates:
        return "", False, False

    future = sorted(d for d in candidates if d >= today)
    if future:
        return future[0].isoformat(), True, False
    return "", True, True


def infer_event_type(raw_type: str, title: str, text: str) -> str:
    blob = f"{raw_type} {title}".lower()
    full_blob = f"{blob} {text[:400]}".lower()

    if any(k in blob for k in ("prize", "award", "essay competition", "medal")):
        return "Prize"
    if any(
        k in full_blob
        for k in ("special issue", "journal issue", "call for journal", "topical collection")
    ):
        return "Journal issue"
    if any(
        k in full_blob
        for k in ("edited volume", "book chapters", "call for chapters", "anthology", "handbook")
    ):
        return "Edited volume"
    if any(k in blob for k in ("workshop", "summer school", "winter school", "symposium", "colloquium")):
        return "Workshop"
    if any(k in blob for k in ("seminar", "lecture series", "reading group", "webinar")):
        return "Seminar"
    if any(k in full_blob for k in ("prize", "essay competition")):
        return "Prize"
    return "Conference"


def extract_place_from_text(text: str) -> str:
    m = re.search(
        r"(?im)^(?:location|venue|place|where)\s*:\s*(.{2,110})$", text
    )
    if m:
        return collapse_ws(m.group(1))
    return ""


def make_short_note(text: str, max_len: int = 240) -> str:
    cleaned = collapse_ws(text)
    if len(cleaned) <= max_len:
        return cleaned
    cut = cleaned[: max_len - 1].rsplit(" ", 1)[0]
    return (cut or cleaned[: max_len - 1]).rstrip(" ,;:-") + "…"


def event_date_is_past(event_dates: str, today: dt.date) -> bool:
    if not event_dates:
        return False
    dates = extract_dates_from_text(event_dates)
    if dates:
        latest = max(d for _, d in dates)
        return latest < today
    # Handle YYYY-MM or YYYY in EconBiz date strings
    ym = re.findall(r"\b(20\d{2})-(0[1-9]|1[0-2])\b", event_dates)
    if ym:
        y, m = max((int(a), int(b)) for a, b in ym)
        # Approximate end of month
        if m == 12:
            end_of_month = dt.date(y, 12, 31)
        else:
            end_of_month = dt.date(y, m + 1, 1) - dt.timedelta(days=1)
        return end_of_month < today
    years = [int(y) for y in re.findall(r"\b(20\d{2})\b", event_dates)]
    if years:
        return dt.date(max(years), 12, 31) < today
    return False


def parse_philevents_rss(
    xml_bytes: bytes, topic_id: int, topic_name: str, today: dt.date
) -> list[dict[str, Any]]:
    root = ET.fromstring(xml_bytes)
    content_ns = "{http://purl.org/rss/1.0/modules/content/}encoded"
    source_key = f"philevents:{topic_id}"
    items: list[dict[str, Any]] = []

    for item_el in root.findall(".//item"):
        raw_title = collapse_ws(item_el.findtext("title") or "")
        raw_link = (item_el.findtext("link") or "").strip()
        raw_guid = (item_el.findtext("guid") or "").strip()
        raw_encoded = item_el.findtext(content_ns) or ""
        raw_desc = item_el.findtext("description") or ""
        body_text = clean_html(raw_encoded or raw_desc)

        event_dates = ""
        type_prefix = ""
        title = raw_title
        m = PHILEVENTS_TITLE_RE.match(raw_title)
        if m:
            event_dates = collapse_ws(m.group(1))
            type_prefix = collapse_ws(m.group(2) or "")
            title = collapse_ws(m.group(3))

        combined_text = f"{title}\n{body_text}"
        deadline_iso, found_deadline, all_passed = extract_deadline_from_text(
            combined_text, today
        )

        # Keep only items that are calls (mention call for papers/abstracts/proposals or have a deadline)
        is_call = bool(CALL_KEYWORDS_RE.search(combined_text)) or found_deadline
        if not is_call:
            continue

        # Drop calls whose deadlines have all passed
        if found_deadline and all_passed:
            continue

        # If no deadline was found, drop if the event itself already ended
        if not deadline_iso and event_date_is_past(event_dates, today):
            continue

        url = sanitize_https_url(raw_link) or sanitize_https_url(raw_guid)
        canonical_key = (
            f"philevents:{url}"
            if url
            else f"philevents:{title.lower()}|{event_dates.lower()}"
        )

        items.append(
            {
                "id": make_stable_id(canonical_key),
                "title": title or raw_title,
                "field": "phil",
                "type": infer_event_type(type_prefix, title, body_text),
                "deadline": deadline_iso,
                "deadline_auto": bool(deadline_iso),
                "event_dates": event_dates,
                "place": extract_place_from_text(body_text),
                "url": url,
                "tags": [topic_name],
                "note": make_short_note(body_text),
                "source": "philevents",
                "source_keys": [source_key],
            }
        )

    return items


def _first_str(val: Any) -> str:
    if isinstance(val, list):
        for v in val:
            s = collapse_ws(str(v))
            if s:
                return s
        return ""
    if val is None:
        return ""
    return collapse_ws(str(val))


def _str_list(val: Any) -> list[str]:
    if isinstance(val, list):
        out = []
        for v in val:
            s = collapse_ws(str(v))
            if s:
                out.append(s)
        return out
    if isinstance(val, str) and val.strip():
        return [collapse_ws(val)]
    return []


def parse_econbiz_json(
    payload: dict[str, Any], year: int, today: dt.date
) -> list[dict[str, Any]]:
    source_key = f"econbiz:{year}"
    hits_container = payload.get("hits", {})
    if isinstance(hits_container, dict):
        raw_hits = hits_container.get("hits", [])
    elif isinstance(hits_container, list):
        raw_hits = hits_container
    else:
        raw_hits = []

    items: list[dict[str, Any]] = []
    for hit in raw_hits:
        if not isinstance(hit, dict):
            continue
        rec = hit.get("_source") if isinstance(hit.get("_source"), dict) else hit

        title = _first_str(rec.get("title"))
        if not title:
            continue

        event_dates = _first_str(rec.get("date"))
        if not event_dates or event_date_is_past(event_dates, today):
            continue

        raw_sub = _first_str(rec.get("date_submission"))
        deadline_iso = ""
        if raw_sub:
            sub_dates = extract_dates_from_text(raw_sub)
            if sub_dates:
                future_sub = sorted(d for _, d in sub_dates if d >= today)
                if not future_sub:
                    # Submission deadline has passed
                    continue
                deadline_iso = future_sub[0].isoformat()

        place = _first_str(rec.get("conference_place"))
        urls = _str_list(rec.get("identifier_url"))
        url = ""
        for candidate in urls:
            safe = sanitize_https_url(candidate)
            if safe:
                url = safe
                break

        institutions = _str_list(rec.get("institution"))
        subjects = _str_list(rec.get("subject"))
        type_genres = _str_list(rec.get("type_genre"))

        raw_type = " ".join(type_genres)
        note_parts = []
        if institutions:
            note_parts.append("Organised by " + "; ".join(institutions[:2]))
        if not deadline_iso:
            note_parts.append("Deadline not listed")
        note = make_short_note(". ".join(note_parts))

        tags: list[str] = []
        for s in subjects[:8]:
            if s and s not in tags:
                tags.append(s)

        econbiz_id = _first_str(rec.get("id"))
        canonical_key = (
            f"econbiz:{econbiz_id}"
            if econbiz_id
            else (f"econbiz:{url}" if url else f"econbiz:{title.lower()}|{event_dates.lower()}")
        )

        items.append(
            {
                "id": make_stable_id(canonical_key),
                "title": title,
                "field": "econ",
                "type": infer_event_type(raw_type, title, note),
                "deadline": deadline_iso,
                "deadline_auto": False,
                "event_dates": event_dates,
                "place": place,
                "url": url,
                "tags": tags,
                "note": note,
                "source": "econbiz",
                "source_keys": [source_key],
            }
        )

    return items


def load_manual_items(manual_path: Path, today: dt.date) -> list[dict[str, Any]]:
    if not manual_path.exists():
        return []
    try:
        raw = json.loads(manual_path.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as exc:
        print(f"Warning: could not read {manual_path}: {exc}", file=sys.stderr)
        return []

    if not isinstance(raw, list):
        return []

    items: list[dict[str, Any]] = []
    for idx, entry in enumerate(raw):
        if not isinstance(entry, dict):
            continue
        title = collapse_ws(str(entry.get("title", "")))
        if not title:
            continue

        deadline_raw = collapse_ws(str(entry.get("deadline", "")))
        deadline_iso = ""
        if deadline_raw:
            parsed = parse_iso_date(deadline_raw)
            if parsed is not None:
                if parsed < today:
                    # Drop automatically once deadline passes
                    continue
                deadline_iso = parsed.isoformat()

        field = str(entry.get("field", "phil")).strip().lower()
        if field not in VALID_FIELDS:
            field = "phil"

        item_type = collapse_ws(str(entry.get("type", "Conference")))
        if item_type not in VALID_TYPES:
            item_type = infer_event_type(item_type, title, "")

        url = sanitize_https_url(str(entry.get("url", "")))
        event_dates = collapse_ws(
            str(entry.get("event_dates") or entry.get("event dates") or "")
        )
        place = collapse_ws(str(entry.get("place", "")))
        note = make_short_note(str(entry.get("note") or entry.get("short note") or ""))
        tags = _str_list(entry.get("tags"))

        item_id = collapse_ws(str(entry.get("id", ""))) or make_stable_id(
            f"manual:{url or title.lower()}:{deadline_iso}:{idx}"
        )

        items.append(
            {
                "id": item_id,
                "title": title,
                "field": field,
                "type": item_type,
                "deadline": deadline_iso,
                "deadline_auto": False,
                "event_dates": event_dates,
                "place": place,
                "url": url,
                "tags": tags,
                "note": note,
                "source": "manual",
                "source_keys": ["manual"],
            }
        )

    return items


def merge_items(items: list[dict[str, Any]]) -> list[dict[str, Any]]:
    """Merge duplicates across topics or feeds while preserving tags and earliest deadline."""
    merged_by_key: dict[str, dict[str, Any]] = {}

    for item in items:
        norm_url = item.get("url", "").strip().rstrip("/").lower()
        norm_title = re.sub(r"[^a-z0-9]+", " ", item.get("title", "").lower()).strip()
        dedup_key = norm_url if norm_url else f"{norm_title}|{item.get('event_dates', '').lower()}"

        if dedup_key not in merged_by_key:
            copy = dict(item)
            copy["tags"] = list(dict.fromkeys(item.get("tags", [])))
            copy["source_keys"] = list(dict.fromkeys(item.get("source_keys", [])))
            merged_by_key[dedup_key] = copy
            continue

        existing = merged_by_key[dedup_key]
        # Merge field
        if existing["field"] != item["field"]:
            existing["field"] = "both"

        # Merge tags
        for tag in item.get("tags", []):
            if tag and tag not in existing["tags"]:
                existing["tags"].append(tag)

        # Merge source_keys
        for sk in item.get("source_keys", []):
            if sk and sk not in existing["source_keys"]:
                existing["source_keys"].append(sk)

        # Keep earliest non-empty deadline
        d1, d2 = existing.get("deadline", ""), item.get("deadline", "")
        if d2 and (not d1 or d2 < d1):
            existing["deadline"] = d2
            existing["deadline_auto"] = item.get("deadline_auto", False)

        # Fill missing metadata
        for attr in ("place", "event_dates", "note", "url"):
            if not existing.get(attr) and item.get(attr):
                existing[attr] = item[attr]

        # Manual entry takes priority for source label & non-auto deadline
        if item.get("source") == "manual":
            existing["source"] = "manual"
            if item.get("deadline"):
                existing["deadline"] = item["deadline"]
                existing["deadline_auto"] = False

    def sort_key(x: dict[str, Any]) -> tuple[int, str, str]:
        d = x.get("deadline", "")
        return (0 if d else 1, d or "9999-99-99", x.get("title", "").lower())

    result = list(merged_by_key.values())
    result.sort(key=sort_key)
    return result


def filter_active_items(items: list[dict[str, Any]], today: dt.date) -> list[dict[str, Any]]:
    active: list[dict[str, Any]] = []
    for item in items:
        d = parse_iso_date(item.get("deadline", ""))
        if d is not None and d < today:
            continue
        if d is None and event_date_is_past(item.get("event_dates", ""), today):
            continue
        active.append(item)
    return active


def escape_ics_text(value: str) -> str:
    return (
        (value or "")
        .replace("\\", "\\\\")
        .replace(";", "\\;")
        .replace(",", "\\,")
        .replace("\r\n", "\\n")
        .replace("\n", "\\n")
        .replace("\r", "\\n")
    )


def fold_ics_line(line: str, limit_octets: int = 75) -> str:
    """Fold a single iCalendar content line per RFC 5545 section 3.1 (75 UTF-8 octets)."""
    encoded = line.encode("utf-8")
    if len(encoded) <= limit_octets:
        return line

    chunks: list[str] = []
    current_chars: list[str] = []
    current_bytes = 0
    max_bytes = limit_octets

    for ch in line:
        ch_len = len(ch.encode("utf-8"))
        if current_bytes + ch_len > max_bytes and current_chars:
            chunks.append("".join(current_chars))
            current_chars = [ch]
            current_bytes = ch_len
            # Continuation lines start with a single leading space (1 octet)
            max_bytes = limit_octets - 1
        else:
            current_chars.append(ch)
            current_bytes += ch_len

    if current_chars:
        chunks.append("".join(current_chars))

    return "\r\n ".join(chunks)


def build_ics(items: list[dict[str, Any]]) -> str:
    lines: list[str] = [
        "BEGIN:VCALENDAR",
        "VERSION:2.0",
        "PRODID:-//CFP desk//Philosophy and Economics CFPs//EN",
        "CALSCALE:GREGORIAN",
        "METHOD:PUBLISH",
        "X-WR-CALNAME:CFP desk deadlines",
        "X-WR-CALDESC:Upcoming call for papers deadlines in Philosophy and Economics",
    ]

    for item in items:
        d = parse_iso_date(item.get("deadline", ""))
        if d is None:
            continue
        d_next = d + dt.timedelta(days=1)
        dt_start = d.strftime("%Y%m%d")
        dt_end = d_next.strftime("%Y%m%d")
        dt_stamp = f"{dt_start}T000000Z"

        field_label = {
            "phil": "Philosophy",
            "econ": "Economics",
            "both": "Philosophy & Economics",
        }.get(item.get("field", ""), "Academic")

        desc_parts = [f"{field_label} — {item.get('type', 'Conference')}"]
        if item.get("event_dates"):
            desc_parts.append(f"Event dates: {item['event_dates']}")
        if item.get("place"):
            desc_parts.append(f"Place: {item['place']}")
        if item.get("note"):
            desc_parts.append(item["note"])
        if item.get("deadline_auto"):
            desc_parts.append("Deadline read automatically; confirm on the call.")
        if item.get("url"):
            desc_parts.append(f"Call: {item['url']}")

        lines.append("BEGIN:VEVENT")
        lines.append(f"UID:{item['id']}@cfp-desk")
        lines.append(f"DTSTAMP:{dt_stamp}")
        lines.append(f"DTSTART;VALUE=DATE:{dt_start}")
        lines.append(f"DTEND;VALUE=DATE:{dt_end}")
        lines.append(f"SUMMARY:{escape_ics_text(item['title'])} [CFP]")
        lines.append(f"DESCRIPTION:{escape_ics_text(chr(10).join(desc_parts))}")
        if item.get("place"):
            lines.append(f"LOCATION:{escape_ics_text(item['place'])}")
        if item.get("url"):
            lines.append(f"URL:{item['url']}")
        lines.append("END:VEVENT")

    lines.append("END:VCALENDAR")
    folded = [fold_ics_line(line) for line in lines]
    return "\r\n".join(folded) + "\r\n"


def fetch_url(url: str) -> bytes:
    req = urllib.request.Request(
        url,
        headers={
            "User-Agent": USER_AGENT,
            "Accept": "application/rss+xml, application/xml, application/json, text/xml;q=0.9, */*;q=0.8",
        },
    )
    with urllib.request.urlopen(req, timeout=REQUEST_TIMEOUT_SEC) as resp:
        return resp.read()


def load_previous_items(data_path: Path) -> list[dict[str, Any]]:
    if not data_path.exists():
        return []
    try:
        payload = json.loads(data_path.read_text(encoding="utf-8"))
        items = payload.get("items", [])
        return items if isinstance(items, list) else []
    except (OSError, json.JSONDecodeError):
        return []


def run_update(
    repo_root: Path,
    today: dt.date | None = None,
    now_utc: dt.datetime | None = None,
    fetcher=fetch_url,
    sleep_fn=time.sleep,
) -> int:
    today = today or dt.date.today()
    now_utc = now_utc or dt.datetime.now(dt.timezone.utc)

    docs_dir = repo_root / "docs"
    docs_dir.mkdir(parents=True, exist_ok=True)
    data_path = docs_dir / "data.json"
    ics_path = docs_dir / "deadlines.ics"
    manual_path = repo_root / "data" / "manual.json"

    previous_items = load_previous_items(data_path)
    collected: list[dict[str, Any]] = []
    failed_sources: list[str] = []
    failed_source_keys: set[str] = set()
    remote_attempts = 0
    remote_successes = 0
    first_request = True

    def polite_wait() -> None:
        nonlocal first_request
        if not first_request and POLITE_DELAY_SEC > 0:
            sleep_fn(POLITE_DELAY_SEC)
        first_request = False

    # 1. PhilEvents topic RSS feeds
    for topic_id, topic_name in PHILEVENTS_TOPICS:
        remote_attempts += 1
        source_key = f"philevents:{topic_id}"
        label = f"PhilEvents ({topic_name})"
        url = f"https://philevents.org/search/topic/{topic_id}?format=rss"
        polite_wait()
        try:
            raw_xml = fetcher(url)
            parsed = parse_philevents_rss(raw_xml, topic_id, topic_name, today)
            collected.extend(parsed)
            remote_successes += 1
        except Exception as exc:
            print(f"Source failed: {label} -> {exc}", file=sys.stderr)
            failed_sources.append(label)
            failed_source_keys.add(source_key)

    # 2. EconBiz v1 search API (this year and next)
    for year in (today.year, today.year + 1):
        remote_attempts += 1
        source_key = f"econbiz:{year}"
        label = f"EconBiz ({year})"
        params = urllib.parse.urlencode(
            {"q": f"type:event AND date:{year}*", "size": 200}
        )
        url = f"https://api.econbiz.de/v1/search?{params}"
        polite_wait()
        try:
            raw_json = fetcher(url)
            payload = json.loads(raw_json.decode("utf-8"))
            parsed = parse_econbiz_json(payload, year, today)
            collected.extend(parsed)
            remote_successes += 1
        except Exception as exc:
            print(f"Source failed: {label} -> {exc}", file=sys.stderr)
            failed_sources.append(label)
            failed_source_keys.add(source_key)

    # Retain previous items for any failed source so the app never goes empty
    if failed_source_keys and previous_items:
        for prev in previous_items:
            prev_keys = set(prev.get("source_keys") or [])
            if not prev_keys and prev.get("source"):
                # Backwards compatibility if source_keys wasn't stored
                if any(k.startswith(str(prev["source"])) for k in failed_source_keys):
                    collected.append(prev)
            elif prev_keys & failed_source_keys:
                collected.append(prev)

    # 3. Manual calls
    manual_items = load_manual_items(manual_path, today)
    collected.extend(manual_items)

    # Deduplicate, filter expired items, sort by nearest deadline
    final_items = filter_active_items(merge_items(collected), today)

    # Only update last_updated & write files if at least one remote source succeeded
    # OR if docs/data.json doesn't exist yet
    if remote_attempts > 0 and remote_successes == 0:
        print(
            "Error: every remote source failed; preserving previous data.json.",
            file=sys.stderr,
        )
        return 1

    output_payload = {
        "last_updated": now_utc.strftime("%Y-%m-%dT%H:%M:%SZ"),
        "failed_sources": failed_sources,
        "item_count": len(final_items),
        "items": final_items,
    }

    data_path.write_text(
        json.dumps(output_payload, indent=2, ensure_ascii=False) + "\n",
        encoding="utf-8",
    )
    ics_path.write_text(build_ics(final_items), encoding="utf-8", newline="")
    print(
        f"Updated {len(final_items)} calls "
        f"({remote_successes}/{remote_attempts} remote sources succeeded)."
    )
    return 0


def main() -> int:
    repo_root = Path(__file__).resolve().parent.parent
    return run_update(repo_root)


if __name__ == "__main__":
    raise SystemExit(main())
