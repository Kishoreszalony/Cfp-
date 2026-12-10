#!/usr/bin/env python3
"""
Tests scripts/update.py against realistic sample PhilEvents RSS XML,
EconBiz v1 JSON, and data/manual.json.
"""

from __future__ import annotations

import datetime as dt
import json
import tempfile
import unittest
from pathlib import Path

import update

TODAY = dt.date(2026, 12, 10)

SAMPLE_PHILEVENTS_613 = b"""<?xml version="1.0" encoding="UTF-8"?>
<rss version="2.0" xmlns:content="http://purl.org/rss/1.0/modules/content/">
  <channel>
    <title>PhilEvents: Social and Political Philosophy</title>
    <item>
      <title>[ March 29, 2027 - March 31, 2027] Conference or similar: Caste, Justice, and Democratic Inclusion</title>
      <link>https://philevents.org/event/show/100001</link>
      <content:encoded><![CDATA[
        <p>Call for Papers: We invite abstracts of 500 words on caste, Dalit political thought, Ambedkar, and social justice.</p>
        <p>Location: New Delhi, India</p>
        <p>Submission deadline: January 15, 2027. Decisions by February 10, 2027.</p>
      ]]></content:encoded>
    </item>
    <item>
      <title>[ January 20, 2027 - January 22, 2027] Workshop: Expired Call Test</title>
      <link>https://philevents.org/event/show/100002</link>
      <content:encoded><![CDATA[
        <p>Call for abstracts on political theory. Abstracts due: November 1, 2026.</p>
      ]]></content:encoded>
    </item>
    <item>
      <title>[ May 4, 2027 - May 5, 2027] Lecture: Invited Talk Without Any Call</title>
      <link>https://philevents.org/event/show/100003</link>
      <content:encoded><![CDATA[
        <p>Public lecture series featuring invited speakers only. Registration is free and open to the public.</p>
      ]]></content:encoded>
    </item>
  </channel>
</rss>
"""

SAMPLE_PHILEVENTS_581 = b"""<?xml version="1.0" encoding="UTF-8"?>
<rss version="2.0" xmlns:content="http://purl.org/rss/1.0/modules/content/">
  <channel>
    <title>PhilEvents: Asian Philosophy</title>
    <item>
      <title>[ March 29, 2027 - March 31, 2027] Conference or similar: Caste, Justice, and Democratic Inclusion</title>
      <link>https://philevents.org/event/show/100001</link>
      <content:encoded><![CDATA[
        <p>Call for Papers: We invite abstracts of 500 words on caste, Dalit political thought, Ambedkar, and social justice.</p>
        <p>Submission deadline: January 15, 2027.</p>
      ]]></content:encoded>
    </item>
    <item>
      <title>[ July 12, 2027 - July 14, 2027] Special Issue: Buddhist Ethics and Epistemology</title>
      <link>https://philevents.org/event/show/100004</link>
      <content:encoded><![CDATA[
        <p>Call for papers for a Journal Special Issue on Indian and Buddhist philosophy.</p>
        <p>Please submit manuscripts no later than 2026-12-16 (early round) or 15 February 2027.</p>
      ]]></content:encoded>
    </item>
  </channel>
</rss>
"""

SAMPLE_ECONBIZ_2027 = json.dumps(
    {
        "hits": {
            "total": 3,
            "hits": [
                {
                    "id": "eb-2027-1",
                    "title": "Annual Conference on Development, Labour Markets, and Inequality",
                    "date": "2027-06-10 - 2027-06-12",
                    "conference_place": "Geneva, Switzerland",
                    "identifier_url": ["https://example.org/econ-dev-2027"],
                    "institution": ["Institute of Development Economics"],
                    "subject": ["development", "labour", "inequality"],
                    "type_genre": ["Conference"],
                    "date_submission": "2027-02-01",
                },
                {
                    "id": "eb-2027-2",
                    "title": "Workshop on Political Economy and Social Policy",
                    "date": "2027-09-02 - 2027-09-03",
                    "conference_place": "Berlin, Germany",
                    "identifier_url": ["http://insecure.example.org/ignored"],
                    "institution": ["Berlin Policy Lab"],
                    "subject": ["political economy", "social policy"],
                    "type_genre": ["Workshop"],
                },
                {
                    "id": "eb-2026-past",
                    "title": "Past Conference Should Be Dropped",
                    "date": "2026-05-01 - 2026-05-03",
                    "conference_place": "Paris, France",
                    "identifier_url": ["https://example.org/past"],
                    "subject": ["poverty"],
                    "type_genre": ["Conference"],
                },
            ],
        }
    }
).encode("utf-8")

EMPTY_RSS = b"""<?xml version="1.0" encoding="UTF-8"?><rss version="2.0"><channel></channel></rss>"""
EMPTY_ECONBIZ = json.dumps({"hits": {"total": 0, "hits": []}}).encode("utf-8")


class UpdateScriptTests(unittest.TestCase):
    def test_full_pipeline_and_dedup_and_ics_folding(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            (root / "data").mkdir()
            (root / "data" / "manual.json").write_text(
                json.dumps(
                    [
                        {
                            "title": "Ambedkar & Political Economy Prize 2027 — Very Long Multilingual Title to Verify Strict RFC 5545 UTF-8 75-Octet Line Folding Across Characters",
                            "field": "both",
                            "type": "Prize",
                            "deadline": "2027-01-05",
                            "event_dates": "2027-04-14",
                            "place": "Mumbai, India",
                            "url": "https://example.org/ambedkar-prize",
                            "tags": ["Ambedkar", "PPE", "caste"],
                            "note": "Annual essay prize in philosophy and economics.",
                        },
                        {
                            "title": "Expired Manual Call",
                            "field": "phil",
                            "type": "Conference",
                            "deadline": "2026-11-30",
                            "url": "https://example.org/expired-manual",
                        },
                    ]
                ),
                encoding="utf-8",
            )

            def fake_fetcher(url: str) -> bytes:
                if "topic/613" in url:
                    return SAMPLE_PHILEVENTS_613
                if "topic/581" in url:
                    return SAMPLE_PHILEVENTS_581
                if "philevents.org" in url:
                    return EMPTY_RSS
                if "date%3A2027" in url:
                    return SAMPLE_ECONBIZ_2027
                if "api.econbiz.de" in url:
                    return EMPTY_ECONBIZ
                raise RuntimeError(f"Unexpected URL: {url}")

            rc = update.run_update(
                repo_root=root,
                today=TODAY,
                now_utc=dt.datetime(2026, 12, 10, 0, 30, tzinfo=dt.timezone.utc),
                fetcher=fake_fetcher,
                sleep_fn=lambda _: None,
            )
            self.assertEqual(rc, 0)

            data = json.loads((root / "docs" / "data.json").read_text(encoding="utf-8"))
            self.assertEqual(data["failed_sources"], [])
            titles = [item["title"] for item in data["items"]]

            # Expired PhilEvents call, non-call lecture, past EconBiz event, and expired manual call must be excluded
            self.assertNotIn("Expired Call Test", titles)
            self.assertNotIn("Invited Talk Without Any Call", titles)
            self.assertNotIn("Past Conference Should Be Dropped", titles)
            self.assertNotIn("Expired Manual Call", titles)

            # Should have 5 active merged calls
            self.assertEqual(len(data["items"]), 5)

            # Check deduplication across topics 613 and 581
            merged_caste = next(
                i for i in data["items"] if "Caste, Justice" in i["title"]
            )
            self.assertEqual(
                set(merged_caste["tags"]),
                {"social and political", "Asian philosophy"},
            )
            self.assertEqual(merged_caste["deadline"], "2027-01-15")
            self.assertTrue(merged_caste["deadline_auto"])
            self.assertEqual(merged_caste["place"], "New Delhi, India")

            # Check earliest future deadline picked (2026-12-16 over 2027-02-15)
            buddhist = next(i for i in data["items"] if "Buddhist Ethics" in i["title"])
            self.assertEqual(buddhist["deadline"], "2026-12-16")
            self.assertEqual(buddhist["type"], "Journal issue")

            # Check EconBiz with no submission date and http:// URL stripped
            berlin = next(i for i in data["items"] if "Berlin" in i["place"])
            self.assertEqual(berlin["deadline"], "")
            self.assertEqual(berlin["url"], "")
            self.assertIn("Deadline not listed", berlin["note"])

            # Check sort order: nearest deadline first, undated last
            deadlines = [i["deadline"] for i in data["items"]]
            self.assertEqual(
                deadlines,
                ["2026-12-16", "2027-01-05", "2027-01-15", "2027-02-01", ""],
            )

            # Check RFC 5545 ICS line folding (<= 75 UTF-8 octets per line, CRLF endings)
            ics_raw = (root / "docs" / "deadlines.ics").read_bytes()
            self.assertIn(b"\r\n", ics_raw)
            for raw_line in ics_raw.split(b"\r\n"):
                self.assertLessEqual(
                    len(raw_line),
                    75,
                    f"Line exceeded 75 octets: {raw_line!r}",
                )
            self.assertEqual(ics_raw.count(b"BEGIN:VEVENT"), 4)

    def test_partial_failure_retains_previous_and_total_failure_exits_nonzero(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            (root / "data").mkdir()
            (root / "data" / "manual.json").write_text("[]", encoding="utf-8")

            # Initial successful run
            def fetcher_ok(url: str) -> bytes:
                if "topic/613" in url:
                    return SAMPLE_PHILEVENTS_613
                if "philevents.org" in url:
                    return EMPTY_RSS
                if "date%3A2027" in url:
                    return SAMPLE_ECONBIZ_2027
                return EMPTY_ECONBIZ

            self.assertEqual(
                update.run_update(root, today=TODAY, fetcher=fetcher_ok, sleep_fn=lambda _: None),
                0,
            )

            # Second run where PhilEvents 613 fails, others succeed -> previous 613 item retained
            def fetcher_partial_fail(url: str) -> bytes:
                if "topic/613" in url:
                    raise OSError("Simulated network timeout")
                return fetcher_ok(url)

            rc = update.run_update(
                root, today=TODAY, fetcher=fetcher_partial_fail, sleep_fn=lambda _: None
            )
            self.assertEqual(rc, 0)
            data = json.loads((root / "docs" / "data.json").read_text(encoding="utf-8"))
            self.assertIn("PhilEvents (social and political)", data["failed_sources"])
            self.assertTrue(
                any("Caste, Justice" in i["title"] for i in data["items"]),
                "Item from failed source must be retained from previous data.json",
            )

            # Third run where EVERY remote source fails -> exit code 1
            def fetcher_all_fail(url: str) -> bytes:
                raise OSError("Total outage")

            rc_fail = update.run_update(
                root, today=TODAY, fetcher=fetcher_all_fail, sleep_fn=lambda _: None
            )
            self.assertEqual(rc_fail, 1)


if __name__ == "__main__":
    unittest.main()
