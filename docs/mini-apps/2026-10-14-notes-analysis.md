# Notes mini-app: APK analysis and design

Date: 2026-10-14. Branch: `notes-mini-app`.

## 1. The reference APK: "Notes" — `com.inotesapp.inotes` 2.1.4 (code 1078)

**Method.** Static analysis only, as for Qazo and Pomodoro:
- `aapt2` for the manifest, badging and resources;
- `dexdump` for the Kotlin/Java side;
- the Flutter asset files, which include the full UI text in 19 languages.

REA's decompilers (JADX, apktool) aren't configured on this Mac; both report "launcher not found".

**Limitation.** Like the Qazo APK, this file is only the base split of a split APK. `lib/<abi>/libapp.so`, the compiled Dart code, isn't in it, so:
- the app's logic could not be read;
- the app could not be run on the emulator.

Everything below comes from the 852 English UI strings, the asset files and the Android manifest. The strings include a complete in-app "User Guide" giving the where and how of every feature.

| Item | Finding |
|---|---|
| Framework | Flutter app. Data in ObjectBox, with sync, through `io.objectbox`. Native Kotlin is only `MainActivity`, `QuickNoteTileService` and ad classes. |
| Look | A copy of Apple Notes: yellow folder-tab app icon, grouped grey pages, white rounded cards, the Pretendard font, Cupertino icons, a yellow accent. |
| SDK | min 24, target 36 |
| Permissions | VIBRATE, RECORD_AUDIO, USE_BIOMETRIC / USE_FINGERPRINT, INTERNET, ACCESS_NETWORK_STATE, POST_NOTIFICATIONS, FOREGROUND_SERVICE (+SHORT_SERVICE), WAKE_LOCK, external storage (≤ API 29), **AD_ID + AdServices attribution and topics, BILLING** |
| SDKs | Google Mobile Ads, RevenueCat and Play Billing (and Amazon IAP), Firebase, Google Sign-In / Credentials, Google Drive, ML Kit document scanner, WorkManager, local_auth, image_picker, webview_flutter, url_launcher |
| Languages | 19 (ar, de, en, es, fi, fil, fr, id, it, ja, ko, ms, pt, ru, th, tr, uk, vi, zh). No Uzbek. |

### Features found in the UI text

| Area | What the reference app has |
|---|---|
| Folders | "Folders" home; All Notes, Pinned, **Quick Notes**; folders with an icon, emoji or colour; **subfolders** shown with a disclosure arrow; touch and hold or swipe left to edit, move or delete; folder names must be unique |
| Note lists | Date groups; swipe right to pin, swipe left to share, move or delete; touch and hold for Pin, Lock, Duplicate; Select Notes (move, delete, lock, export); Sort By date edited, date created or title (per folder or in Settings); search |
| Recently Deleted | Notes **and folders** wait 30 days, then go; recover or delete for good |
| Writing | First line is the title; "Notes Start With" setting; H1/H2/H3/Body; bold, italic, underline, strikethrough, highlight, text colour; bulleted, dashed and numbered lists; quote; code; divider; **nested lists by swiping a line**; checklists (Sort Checked Items: Manually or Automatically); undo and redo; Find & Replace with Match Case and Whole Words; Markdown paste and import; auto-save |
| Attachments | Take or choose photo (tap for full screen; touch and hold to share, copy, cut, save, delete); **scan documents** (ML Kit); **voice notes** (record, pause, Done; play; rename, share, save); drag an attachment to move it; share into Notes from other apps |
| Smart | **Math Results (beta)**: end a line with "=", suggest or insert, live recalculation; units, money rates, dates. **Note links** (">>", "/" for a heading). Link previews (web). **Note Overview** (offline summary). Tappable dates, phone numbers and emails |
| Appearance | Page cover (photo, GIF, image link, web page), background photo or colour with blur and darken, Font & Size (serif), Read Only |
| Privacy | **App Lock** (6-digit passcode, timeout, hide in recents, lock-screen background, biometrics, recovery e-mail); **Note Lock** (password; content and attachments protected; Lock Now; recovery e-mail; "other passwords" after sync) |
| Backup and sync | Google sign-in, sync across devices with device management, Google Drive backups (auto daily, weekly or monthly), local backup to a folder on a schedule, storage screen |
| Monetisation | Paywall (weekly, monthly, annual, lifetime; trials); **rewarded ads** gating folders, scans, recordings, export; daily ad limits; native ads in lists; ad-blocker detection |
| Other | Onboarding, What's New, User Guide, rate, share app, contact, language, theme (light, dark, system), colour theme |

## 2. What was built, and what was left out

Built as the More hub's fourth mini-app (`so.mindful.notes`), in the reference app's look, inside our light theme.

| Kept | How |
|---|---|
| Folders home, lists, Recently Deleted, subfolders, Pinned, Quick Notes, search, sort, swipe actions, long-press menus, select | `ui/FoldersScreen`, `ui/NoteListScreen`, `NoteLists` (pure) |
| Editor: line styles, inline styles, colour, lists, nesting (toolbar indent buttons), checklists (+ sort checked), quote, code, divider, undo/redo, find & replace, Markdown paste and copy | `doc/DocEditor`, `doc/Spans`, `doc/Markdown` (pure, unit-tested), `ui/editor/*` |
| Math Results: suggest or insert, live updates, variables, list totals, %, functions, currency symbols | `doc/NoteMath` |
| Note links with ">>" and the link button; web links | spans `NOTE_LINK` / `URL`, chip to open |
| Note Overview | `doc/NoteOverview`: counts, tasks, headings, links, attachments |
| Photos (camera or picker), voice notes (record, pause, play, rename), share, move up/down, delete | `platform/NoteMedia` |
| Note Lock with the phone's screen lock (fingerprint, face, PIN, pattern or password) instead of a notes password; hidden when the phone has no screen lock; Lock Now; timeout | `platform/DeviceLock`, `data/NoteLockSession` |
| Note Options: page colour, Read Only, per-note Math Results | `notes_note` columns |
| Font & Size (serif, size) | Notes settings |
| Quick Note tile; share text into a note | `platform/QuickNoteTileService`, `AddToNoteScreen`, `MiniApp.deepLink` |
| Backup | `NotesBackup`: notes, folders, settings and attachment files (Base64) in the app's JSON backup |

| Left out | Why |
|---|---|
| Paywall, purchases, ads, ad gates | Asked to remove; personal app |
| Sign-in, sync, devices, Google Drive and local scheduled backups, storage screen | The app is offline-only; its own backup (Google Auto Backup and JSON export) covers notes |
| Document scanning | Needs Google ML Kit / Play services |
| App Lock (passcode for the whole app), a separate notes password, recovery e-mail | Note Lock uses the phone's own screen lock instead, so there is no password to forget |
| Page covers (GIF, web page), background photos, link previews | Need the network or add little; a page colour is kept |
| Units, exchange rates and dates in Math Results | Large for a beta feature; arithmetic, %, variables, totals and currency symbols are kept |
| "/" links to a heading, tappable dates, phones and e-mails | Small value for the effort; web links and note links are kept |
| Export to PDF/HTML, export many notes, Markdown/ZIP file import | Share (text) and Copy Markdown cover moving notes out |
| Onboarding, What's New, user guide, rate, language, theme | The app has its own; Math Examples is kept as a help page |

## 3. Design notes

- **Storage.** Database v7 adds `notes_folder`, `notes_note` and `notes_settings` tables only. A note's content is a JSON `NoteDoc`: blocks with inline spans. Title, preview, search text and thumbnail are kept beside it for lists. Attachment files live in `files/notes/`, named by id.
- **Locked notes.** They open after the phone's screen lock (`androidx.biometric`, weak biometrics or device credential). The title stays visible; the preview and search text are emptied. The content isn't encrypted, so backups restore it on any phone.
- **Editor.** The editor is a column of fields, one per line, rather than a single text field. That makes checkboxes, numbering, nesting, pictures and recordings straightforward. Two technical details:
  - Each field starts with an invisible character, so Backspace at the start of a line reaches the app and can join lines.
  - Keys typed in the frame after a line is rewritten are replayed onto the line that has the caret.
- **Leaving a note saves it.** A new note that was left empty is thrown away.
