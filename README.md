# CFP desk

Personal, zero-cost tracker for open calls for papers (CFPs), conferences, workshops, journal special issues, edited volumes, seminars, and prizes in **Philosophy** and **Economics**, worldwide.

- Runs daily at **06:00 India Standard Time (00:30 UTC)** via GitHub Actions (plus a manual **Run workflow** button).
- Uses Python standard library only (`scripts/update.py`) — zero paid APIs, zero third-party packages.
- Publishes `docs/data.json` and an RFC 5545 calendar feed (`docs/deadlines.ics`) to GitHub Pages.
- Installs on Android and iPhone home screens as an offline-capable Progressive Web App (PWA).

---

## Files in this repository

- `docs/index.html` — Phone-first PWA (deep indigo `#1d2b6b`, vermilion `#e4572e`, Source Serif 4 + IBM Plex Sans, dark mode)
- `docs/manifest.webmanifest` — Web App Manifest
- `docs/sw.js` — Offline Service Worker
- `docs/icon-192.png`, `docs/icon-512.png` — Home screen PNG icons (regenerable via `python3 scripts/make_icons.py`)
- `docs/data.json` — Generated CFP data (updated daily by GitHub Actions)
- `docs/deadlines.ics` — Generated iCalendar feed of all deadlines
- `scripts/update.py` — Daily fetcher (PhilEvents 12 topic RSS feeds + EconBiz v1 API + `data/manual.json`)
- `scripts/make_icons.py` — Pure-Python stdlib icon generator
- `scripts/test_update.py` — Unit tests for `scripts/update.py`
- `.github/workflows/update.yml` — Scheduled daily + manual GitHub Actions workflow
- `data/manual.json` — Shared list of hand-added calls (auto-pruned once deadlines pass)

---

## Data sources & caveats

1. **PhilEvents RSS**: 12 topic feeds (`573, 601, 631, 626, 622, 613, 608, 640, 581, 584, 600, 590`). Deadlines are extracted heuristically from `<content:encoded>` HTML after words like *deadline*, *due*, *submit*, *submission*; always confirm on the call page.
2. **EconBiz v1 API**: `type:event AND date:<YEAR>*` for this year and next (`size=200`). Events without `date_submission` show *"Deadline not listed"*. Note: EconBiz lists many economics events without explicit submission deadlines.
3. **INOMICS**: Linked directly in the header/footer (`https://inomics.com/top/calls-for-papers`); its RSS feed is not scraped because it lists degree programmes rather than CFPs.
4. **Manual shared list**: Add calls to `data/manual.json` to share them across devices; calls added via the app's **+ Add a call** button are stored only in that browser's `localStorage`.

---

## Phone-only setup guide (no computer needed)

You can set everything up from your phone's browser (Chrome on Android or Safari on iPhone).

### 1. Create the repository
1. Open **github.com** in your mobile browser and sign in.
2. Tap **+** (top right) → **New repository**.
3. Repository name: `cfp-desk`.
4. Set visibility to **Public** (free GitHub Pages requires a public repo on the free tier).
5. Check **Add a README file**, then tap **Create repository**.

### 2. Add the files (creating folders on a phone)
GitHub's mobile website cannot upload whole folders at once, so create each file with `/` in the filename box — GitHub automatically creates the folder when you type `/`:

1. On your `cfp-desk` repo page, tap **Add file** → **Create new file**.
2. In the **Name your file...** box, type the exact path below, paste the file contents, then tap **Commit changes...** → **Commit changes**:
   - `data/manual.json` (paste `[]`)
   - `scripts/update.py`
   - `scripts/make_icons.py`
   - `.github/workflows/update.yml` *(typing `.github/` then `workflows/` creates both folders)*
   - `docs/index.html`
   - `docs/sw.js`
   - `docs/manifest.webmanifest`
   - `docs/data.json`
   - `docs/deadlines.ics`
3. For the two PNG icons (`docs/icon-192.png` and `docs/icon-512.png`):
   - **Option A (upload PNGs directly on phone):** Navigate into the `docs` folder in GitHub, tap **Add file** → **Upload files**, select `icon-192.png` and `icon-512.png` from your phone, and tap **Commit changes**.
   - **Option B (generate them in GitHub Actions):** You can run `python3 scripts/make_icons.py` once on any machine or temporarily add `python3 scripts/make_icons.py` and `git add docs/icon-192.png docs/icon-512.png` to the workflow.

### 3. Allow GitHub Actions to commit updates
1. In your repo, tap **Settings** (you may need to scroll the top tab bar horizontally to see it).
2. Tap **Actions** → **General**.
3. Scroll to **Workflow permissions**, select **Read and write permissions**, and tap **Save**.

### 4. Turn on GitHub Pages (`/docs` on `main`)
1. Stay in **Settings** → tap **Pages** in the menu.
2. Under **Build and deployment → Source**, choose **Deploy from a branch**.
3. Under **Branch**, select `main` and folder `/docs`, then tap **Save**.
4. Wait 1–2 minutes; your app URL will appear at the top: `https://<your-username>.github.io/cfp-desk/`.

### 5. Run the first update
1. Tap the **Actions** tab in your repo.
2. Tap **Update CFP desk** on the left.
3. Tap **Run workflow** → green **Run workflow** button.
4. Wait about 45–60 seconds (the script waits 2 seconds between each feed request). When the green check appears, refresh your GitHub Pages URL.

> **Note about GitHub Actions scheduling:** GitHub does not guarantee exact minute timing for `schedule` crons (free runners can run 5–45 minutes after `00:30 UTC`), and GitHub automatically disables scheduled workflows on public repos with no commit activity for 60 consecutive days (re-enabling takes one tap on the Actions tab).

### 6. Install to your home screen
- **Android (Chrome):** Open `https://<your-username>.github.io/cfp-desk/` → tap the **⋮** menu → **Add to Home screen** (or **Install app**) → **Install**.
- **iPhone (Safari):** Open `https://<your-username>.github.io/cfp-desk/` in Safari (not Chrome) → tap the **Share** icon (square with arrow up) → **Add to Home Screen** → **Add**.

### 7. Subscribe to deadlines in Google Calendar
1. Open **CFP desk** and scroll to **Subscribe in Google Calendar**.
2. Tap **Copy URL** (it looks like `https://<your-username>.github.io/cfp-desk/deadlines.ics`).
3. Open **calendar.google.com** in your mobile browser (if it redirects to the app, tap the browser menu and enable **Desktop site** — Google Calendar's mobile app does not have an "Add by URL" button).
4. In the left sidebar, tap **+** next to **Other calendars** → **From URL** → paste the `.ics` URL → **Add calendar**.
5. The subscribed calendar will sync to the Google Calendar app on your phone automatically (note: Google Calendar refreshes subscribed `.ics` URLs on its own schedule, typically every 12–24 hours).

---

## Adding shared calls via `data/manual.json`

Edit `data/manual.json` directly on GitHub on your phone. Example entry:

```json
[
  {
    "title": "Conference on Social Justice and Political Economy",
    "field": "both",
    "type": "Conference",
    "deadline": "2027-03-15",
    "event_dates": "2027-07-10 - 2027-07-12",
    "place": "New Delhi, India",
    "url": "https://example.org/cfp",
    "tags": ["justice", "political economy", "PPE"],
    "note": "500-word abstracts."
  }
]
```

Run the **Update CFP desk** workflow (or wait for the next 06:00 IST run) to publish your manual additions. Expired manual calls are dropped automatically once their deadline passes.
