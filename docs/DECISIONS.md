# Decisions made during the overnight build (2026-10-13)

> **Update 2026-10-13 (afternoon):** at your request the app now uses **calendar days (midnight to midnight)**
> instead of Maghrib-to-Maghrib, weeks start on **Monday**, and Quick add follows Todoist's conventions
> ("next week" = next Monday, "next friday" = Friday of next week, "tonight", "in the morning", "tom", "ev",
> "until 31 oct", "for 3 weeks", "starting 2 nov"). Items 5, 8, 9 and 15 below are superseded by this.

Each line: what I decided · why · what it costs if it's wrong. Tell me any you want changed.

## Look and feel
1. **Fonts** — the phone's own system font plus system monospace, exactly like the original (it bundled no fonts) · cost: swap later if you want a specific font.
2. **Tapping a recognised word in Quick add** — you tap its chip under the text box (not the coloured word inside the box) to turn it back into plain text · tapping inside a text box is unreliable · cost: one glance down.
3. **Swipe left on a task = "Skip today"** (with Undo); **Delete** is inside the task editor with a confirm · prevents accidental deletes · cost: delete is 2 taps away.
4. **Drag to reorder** works only inside one prayer's "after prayer" tasks; fixed-time tasks keep their clock time.
5. **Calendar pop-up starts on Sunday, weekly day picker starts on Saturday** — both copied from the original.
6. **Default calculation method on a fresh install is MWL** — you used ISNA; pick it once in Settings.
7. **"Reset all data" also resets settings** (one-step Undo is offered).

## Smart task entry
8. **"tomorrow", "next week", dates** count from today's calendar date, then go to the right Islamic day (e.g. "tomorrow after Isha" = tomorrow evening).
9. **"next friday"** = the Friday after today; a bare "friday" = the coming one (today counts).
10. **No time typed** → after the next prayer; **no duration** → what you used last time for the same title, else 30 min.
11. **Enter on the keyboard logs the task** (found and fixed on the emulator).

## Planner rules
12. **Task times: first task 20 min after the prayer, then 10-min gaps** — as agreed. The original app put Night Dhikr at 19:27 after Isha 19:03 (24 min); its server logic can't be recovered.
13. **Editing one day of a repeating task ("This day only")** creates a one-off for that day and skips the routine's occurrence.
14. **Editing "All future"**: changing only title, duration or category edits in place (history and streaks kept); changing the schedule starts a new series from that day.
15. **Hijri date** uses the Umm al-Qura calendar with a −2…+2 day adjustment in Settings. The original showed 1 day earlier for today (local moon sighting) — set **−1** if you want to match it.

## Location & prayer times
16. **Your old app used Tashkent coordinates (41.31°N 69.28°E), not Andijon.** Andijon prayer times are ~12 min earlier (e.g. Maghrib 17:35 vs 17:47). The new app uses real Andijon coordinates when you pick Andijon or tap "Use current location".
17. **Offline city list** (17 Uzbek cities + 12 world cities) plus the phone's geocoder for others; no internet permission needed.
18. **High-latitude "None"** option dropped (the prayer library always applies a rule; irrelevant at Uzbekistan's latitude).

## Notifications
19. **Exact alarms are auto-allowed** (`USE_EXACT_ALARM`, meant for alarm/prayer-type apps) — you won't be asked for that permission.
20. **Adhan sounds** are the two recordings from your original app, compressed from 23 MB to 0.7 MB (30 s each). Choose per prayer: Adhan · Qassas / Adhan · Yarrahi / vibrate only.
21. **Task reminders are on by default**, with "✓ Done" and "Snooze 10 min" buttons.
22. **The next 48 hours of alarms** are kept scheduled and refreshed after reboot, time/zone change, app update, any edit, and every 12 h.

## Data & backup
23. **Automatic backup** to your Google account (Android Auto Backup) covers all tasks, prayer log, books and settings; **Export/Import** in Settings writes/reads a JSON file you choose.
24. **App id is `so.mindful.app`**, so it installs *next to* the old mindful.so app — you can compare them, then uninstall the old one.

## Release
25. **Signing key** created at `~/.android/mindful-release.jks`, password in `~/.gradle/gradle.properties`. **Back both up** (e.g. to a USB drive or password manager). Every future update must be signed with this key; without it you'd have to uninstall and restore from backup.

## Fixed on 2026-10-13 (follow-up)
- Snoozed reminders are saved, so they ring after a reboot (if the snooze was missed while off, it rings right away, up to 30 min late).
- Drag-reorder keeps your new order on screen until it's saved — no flash back.
- Travelling: in "current location" mode the app re-locates when the phone's timezone changes; with a manually picked city, Today shows a card asking you to update.
- Deleting a task (in the editor) returns to Today with "Task deleted · Undo"; Undo works even if tapped instantly. The old confirm dialog is gone.
- Found while fixing: two fast "+1" taps on a book could count as one — page changes are now atomic.

## Still open
- Quick add accepts a fixed time that already passed today without warning.

## More hub, Qazo, Pomodoro (2026-10-13)
26. **The Settings tab became "More"** (grid icon). Settings is inside it, and the gear on Today still opens it directly. The Qazo tracker and Pomodoro are cards on the same screen.
27. **Adding a mini-app later** means writing one new module that registers itself. The bottom bar, navigation, backup and boot handling don't change.
28. **Qazo estimate is our own formula, shown line by line.** The reference app's calculation code wasn't in the APK you sent; that file is only part of a split APK. We follow its stated limits: hayz 3–10 days, nifas at most 40, Witr included. The screen says it's an estimate, not a fatwa, and every counter can be set by hand.
29. **Puberty age range is 9–18** (the reference allowed 7). The default is 15, and the hint says why: the common Hanafi age when no earlier signs appeared.
30. **Women's section** (usual hayz, nifas per birth, irregular hayz) appears only when Female is selected. Pregnancy months aren't handled automatically; set a counter by hand if needed.
31. **Changing your details asks how to recalculate**: keep progress, start from scratch, or keep the current counts (the same three choices as the reference).
32. **No account, cloud sync or Hilol Imzo sign-in.** Everything is on the phone and in your backups, like the rest of the app.
33. **Qazo reminders stay quiet** once today's goal is met or nothing is left.
34. **Pomodoro defaults are 25 / 5 / 15 min**, with a long break after 4 and a goal of 8 a day, the same as the reference.
35. **No background service.** The timer is saved timestamps plus an exact alarm at the end, and the notification counts down by itself. It survives sleep, the app being closed or killed, and a reboot.
36. **"Skip" was added** (the reference only had "start next"). A skipped or reset session counts as "stopped after N min" and not towards the goal. Stops under 1 minute leave no record.
37. **Session-end sound uses the phone's notification sound and volume.** The reference can ring through Silent and Do Not Disturb like an alarm clock. We respect the phone's mode and kept only sound on/off and vibrate on/off.
38. **No colour themes, quotes, ads or analytics** from the reference Pomodoro.
39. **Light theme only**, as you chose for the whole app.
40. **Importing an older backup keeps Qazo and Pomodoro data**, because older files don't contain it. "Reset all" clears it.

## Still open (mini-apps)
- No home-screen widget for Qazo yet (the reference has 1×4 and 4×2 widgets).
- The month calendar in the date picker starts on Sunday or Monday depending on the phone's language.
- **Fixed:** coming back to the app (icon, notification or recent apps) returns to the screen you left, such as a running Pomodoro. Before, a notification tap or the icon could stack a new copy of the app on Today. MainActivity is now `singleTask`, and the screen is also restored after Android frees memory.

## Habits: stop, restart, order · Week start (2026-10-13)
41. **Stop habit** (on the habit's page and in the editor) ends a habit and keeps its history in Statistics, streaks and the heatmap. **Delete** still removes everything. If today's occurrence is already done, the habit stops *after today* and the page offers **Keep it going** to undo. Otherwise it stops at once.
42. **Stopped habits** are listed under "Stopped" at the bottom of Habits. **Restart** continues the same habit as a new part, so the days it was stopped don't count as missed.
43. **Habit order:** the ⇅ button in Habits opens "Order of habits", where you drag ≡ to move. The order has its own field (database v5), so it doesn't change the order of tasks on Today. New habits go to the end.
44. **Week starts on** (Settings › App): Monday (default), Saturday or Sunday. It changes the Today calendar, habit week rings, the heatmap rows, the weekday chart, the weekday picker, and "next week" / "next Friday" in quick add (as Todoist does). The Qazo and Pomodoro "last 7 days" charts are rolling and don't change. The system date pickers (Qazo birth date) follow the phone's language.
45. **Fixed:** on pages without the bottom bar (habit page, Qazo, Pomodoro, Settings, …) the last row could sit under the gesture bar and be hard to tap. Lists now scroll clear of it.

## Habits and books: look, notes, calendar, quit (2026-10-13)
46. **New habit** (+ in Habits): icon (≈90 icons in 10 groups, or ≈80 emoji, with search), name, description, one of 21 colours, Build or Quit. Advanced options: days, after which prayer, length, category and streak goal. Habits made from Today or quick add still work as before.
47. **Edit habit** (✎ on its page) changes the look (name, icon, colour, description, category, goal) on every part of the habit. Schedule, time and length open the existing task editor, which already handles "this day only" and "all future".
48. **Build or Quit is chosen when a habit is created.** Switching later would turn its history upside down.
49. **Quit habits:** tap the days you slipped; every other day is clean. The streak counts clean days. They never appear on Today, in reminders, on the widget, in Today's ring or in Statistics. Slips show in brown on the strip, heatmap and calendar.
50. **Habit page:** icon and description header; chips for streak, best, this week and streak goal (7, 21, 30, 40, 66 or 100 days); coloured heatmap and charts; a **month calendar** (tap = mark, press and hold = note); and **notes** listed below. One note per day. Clearing the text deletes it. Notes follow the habit through schedule changes and are deleted with it (Undo brings them back).
51. **Existing habits keep their black look**, with a default icon for their category, until you give them a colour or icon.
52. **Books:** each book has an icon, a colour and a description (author). Tap a book to open its page: progress with +1/+5/+10/+20, reading streak, days read, average pages a day, a reading-days heatmap, a month calendar and notes (tap a day to add or read one).
53. **Pages per day are recorded from now on**; past reading days weren't stored, so the heatmap starts today. Going back pages corrects that day.
54. **Database v6** adds only columns and tables. Backups now include notes and pages per day; older backup files still import.
55. **Fixed before release:** a date call that only exists on Android 14+ would have crashed the app on older phones when reading a book. Lint caught it.

## Completion sound (2026-10-14)
56. **A short chime plays when you mark something done**, as Todoist does: ticking a task on Today (tap or swipe), marking a prayer as prayed, and ticking a habit day (Habits list or habit page). Unticking, skipping and quit-habit slips stay silent. The notification "Done" button and the widget are silent too, because they act in the background.
57. **The sound is our own** (`res/raw/task_done.m4a`, a quick rising two-note chime made for this app). Todoist's file belongs to Todoist, so it isn't copied. It plays as a UI sound, so the phone's silent and vibrate modes mute it.
58. **Settings › App › Completion sound** turns it off. It is on by default.

## Notes mini-app (2026-10-14)
59. **Notes is a fourth mini-app in More**, rebuilt from the "Notes" APK (an Apple Notes copy). It keeps that app's look: grouped grey pages, white cards, large titles, yellow accent. The rest of the app is unchanged. Analysis and the full kept/left-out list: `docs/mini-apps/2026-10-14-notes-analysis.md`.
60. **Left out:** paywall, purchases and ads; sign-in, sync and Google Drive; document scanning (needs Google ML Kit); note and app locks, passcodes, biometrics and recovery e-mail; page covers, background photos and link previews; units, exchange rates and dates in Math Results; links to a heading; ZIP import; the onboarding and user guide. Everything stays on the phone.
61. **No note lock and no passwords**, as you asked. The reference app's Note Lock and App Lock are left out completely. A note locked in an earlier test build becomes an ordinary note again when the app starts or a backup is imported.
62. **Folders** can hold subfolders. Names must differ only among folders in the same place. Deleting a folder sends it, its subfolders and their notes to Recently Deleted together. Recovering it brings back only what was deleted with it.
63. **Recently Deleted keeps notes and folders for 30 days**, then removes them, along with their pictures and recordings.
64. **Quick Notes** are notes made from the Quick Settings tile or shared from another app. Moving one into a folder makes it an ordinary note.
65. **Nesting lists** uses the indent and outdent buttons in the Aa panel (and Backspace at the start of a line lifts it). The reference app's "swipe the line right" wasn't copied, because it fights with text selection.
66. **Math Results** default to "Suggest Result": end a sum with "=" and the answer appears in grey, and Enter keeps it. Written answers update when the numbers above them change. It understands +, −, ×, ÷, ^, brackets, %, sqrt/round/sin…, pi, variables (`rent = 400`), list totals (`total =`) and currency symbols.
67. **Pictures** are saved at most 2048 px on the long side (JPEG). Recordings are AAC (.m4a). Both go into the JSON backup with the notes, so a backup with many pictures is larger.
68. **A new note that's left empty is thrown away**; leaving a note always saves it.
69. **Sharing into Notes** accepts text only (not pictures). It adds the text to the end of a note you pick, or starts a Quick Note.
70. **Database v7** adds three tables only. Older backup files still import and leave existing notes as they are.
71. **Known limit:** each line of a note is its own text field, which is what makes checkboxes, numbering and pictures simple. When Enter starts a new line, keys pressed within the same instant (about 1–2 screen frames) can be dropped while the keyboard moves to the new line. Normal typing, even fast, is fine. Machine-speed input on the emulator showed it.

## Colour themes and dark mode (2026-10-14)
72. **Settings › App › Theme** offers nine colour themes, each in light and dark: Ink (the original black-on-cream look, default), Raspberry, Lavender, Blueberry, Kale, Tangerine and Moonstone (named after Todoist's themes), plus Lagoon (teal) and Clay (terracotta). **Appearance** is System, Light or Dark. A pick applies at once and is saved, including in backups.
73. **All theme colours are our own.** Todoist doesn't publish its theme hex values, so ours are approximations that borrow the names. Nothing is copied from Todoist's branding, and every theme is free. Sources and the full palette are in `docs/THEMES.md`.
74. **The accent changes only actions and progress:** add buttons, primary buttons, selected chips and tabs, switches, ticks, rings, habit strips and heatmaps. Text and surfaces stay neutral. Prayer-dial colours, category colours, the gold "now" sun and the streak flame keep their meaning in every theme.
75. **Appearance defaults to Light**, so nothing changes for existing users until they choose otherwise. Dark mode uses warm near-blacks rather than Material's blue-grey.
76. **Grey text is darker in every theme, including Ink.** The original greys measured 2.8:1 and 2.2:1 against white, below the WCAG AA minimum. They're now 5.0:1 and 3.4:1, which slightly changes the look of every screen.
77. **Habits and books without a colour follow the theme's accent**, and the "ink" colour follows the text colour, so both stay visible in dark mode. The other 20 habit colours are fixed.
78. **The home-screen widget stays light** for now. Notifications follow the system style.
79. **Notes follows the theme too:** light and dark versions of its own Apple-Notes-style palette. With Ink it keeps its yellow accent; with a colour theme (Kale, Blueberry, …) it uses that theme's accent. Text coloured "ink" in a note follows the text colour, so it stays readable in dark mode.
72. **Notes now follows the reference app's layout, button for button**, from your screenshots:
    - **Folders:** "Edit" at the top right (a red minus deletes a folder, tapping it edits name, icon and colour). The first card holds All Notes and the folders; the second holds Pinned, Recently Deleted and Settings.
    - **Lists:** a circled ••• menu with Select Notes, Sort By › and Settings. Pinned folds away. Swipe buttons are icons only. Touch and hold shows the note with Share · Move · Delete and Pin / Duplicate.
    - **Recently Deleted:** "Edit" selects notes to recover or delete; with nothing selected it offers Recover All and Delete All.
    - **Editor:** undo, redo, share, ••• and Done at the top. The bar above the keyboard has ≡ (lists row), Aa (H1 H2 H3 Aa, then B I S U and highlight), checklist, attach and hide keyboard, so the keyboard stays open while you format.
    - **••• menu:** Find · Pin · Duplicate on top, then Move Note, Summarize, Note Options ›, Math Results ›, Import Markdown and Delete. Scan and Lock are left out.
73. **Share Note works like the reference app's:** Share, Share Screenshot (the whole note as a picture), Copy, Copy Markdown, and Export Markdown, PDF or HTML (pictures included). **Import Markdown** adds a .md file to the end of the note.
74. **Notes uses the reference app's font, Pretendard** (SIL Open Font License; `docs/licenses/Pretendard-OFL.txt`). The rest of the app keeps the system font. It adds 0.9 MB to the app.

80. **"Sort Checked Items: Automatically" also applies to items ticked earlier:** when a note opens, ticked items show below the unticked ones in each checklist, each group keeping its order. Opening a note doesn't change its edit date; the new order is saved the next time the note is edited.
81. **In the Link sheet, Enter does what the first row offers:** it links a web address, links the note with exactly that title, or creates a note with that title.

## Owner feedback, 14 Oct evening
82. **Uzbek countdown is compact like the English one:** "7s 44d" (soat, daqiqa), matching "7h 44m".
83. **On any day other than today the dial shows that day's Fajr time, with Maghrib below, not a countdown.** It used to count down to midnight at the end of the viewed day, which showed 44 hours and more when looking at tomorrow.
84. **Moving between screens slides, iOS style:** a new screen comes in from the right over the old one, which drifts left and dims a little; Back reverses it and follows the back gesture as it's dragged. Switching bottom tabs only cross-fades.
85. **Notes uses the reference app's icon set:** Apple-style glyphs from Flutter's Cupertino Icons font (MIT), converted to vectors in `notes/ui/CupertinoIcons.kt`, and Material *Rounded* for the bold, italic, underline, strikethrough, highlighter, code and colour keys, as the reference does. The checklist key is drawn to match, since the font has no checklist glyph.
86. **Folders › Edit works like the reference:** All Notes, Pinned, Recently Deleted and Settings dim; each folder gets a ••• button with Edit Folder, Move and Delete. The red minus buttons are gone.
87. **The indent and outdent keys are removed** from the lists bar, as asked. Nested lists from imported Markdown still show nested.
88. **Text styles open a colour row above the style bar, as in the reference:** no colour, text colour (lit while the text has one; tapping it again removes the colour or puts the last one back), then ten colours with the current one ringed. A highlight takes the colour of the text under it (see-through); uncoloured text keeps the yellow marker.

## Owner feedback, 14 Oct night
89. **The whole app uses the iOS icon family** (Cupertino glyphs), not just Notes: tab bar, top bars, settings, the dial, Pomodoro, Qazo and the icon picker. Habit-picker icons the family has no glyph for (mosque, running, swimming, football, food, laundry and about 30 more) stay as outlined Material icons rather than becoming misleading look-alikes; the reference app does the same for such icons. Tabs: Today (calendar), Habits (flame, chosen by the owner), Stats (bar chart), Books (book), More (grid).
90. **Back plays the slide too:** the back gesture and the Back button now use the same slide as the arrow, following the finger while the gesture is dragged.
91. **The dial's "now" marker is a moon from Maghrib until sunrise**, a sun the rest of the day. The prayer marks are sun-haze (Fajr), sunrise, sun (Dhuhr), low sun (Asr), sunset (Maghrib) and moon (Isha).
92. **Notes menus are narrower** (250 instead of 290 points).
93. **The colour row loses its "no colour" key:** the A key already takes a colour off.
94. **Checklist circles and list markers line up with the text's real first baseline**, so they stay level on any phone, font or text size (they used a fixed 3-point nudge).
95. **Backspace at the start of a line joins it into the line above without moving the keyboard to another field.** A held Backspace still stops at each line start: Android restarts the keyboard whenever an app changes a text field's text, which cancels a held key, and joining lines is such a change while each line is its own field. Removing that limit needs the editor rebuilt as one text field for the whole note.

## Rename (14 Oct night)
96. **The app is now "Sakina Day", package `uz.sakina.app`** (code package `uz.sakina`), in both languages, because "Mindful" was taken. Other apps are called "Sakina", so "Day" sets this one apart. The new package installs as a separate app: move data across with Settings › Export backup in the old app, then Import in the new one (backups don't record the app's name, so old ones import fine). Backups are now saved as `sakina-day-backup-<date>.json`. Internal names (`MindfulDatabase`, `MindfulApp`, the `mindful.db` file, the repository name) are unchanged; renaming them would change nothing you can see.
97. **New icon for Sakina Day:** a white crescent inside a faint ring (the prayer dial) with a gold sun on the ring, on a night-blue gradient. It's a vector adaptive icon with a themed (monochrome) layer, so it stays sharp at every size; the splash screen uses it too. `docs/store/icon-512.png` is the 512 px version for a store listing.

## Owner feedback, 15 Oct morning
98. **One snackbar for the whole app** (`ui/components/AppSnackbar`): a rounded floating bar in the theme's colour with the theme's matching text colour (contrast-tested in every theme), the action on a soft pill. The old one drew its message in the body text's ink colour on its own dark bar, so messages like "Turn on location" and "Dhuhr made up" showed as an empty black bar. Screens without the tab bar lift it clear of the navigation bar.
99. **Quick Add is a panel in the app's own window, not a separate bottom-sheet window**, so it slides up with the keyboard frame by frame instead of jumping. Tap outside or press Back to close.
100. **Icon picker:** scrolling the icons puts the keyboard away, and reaching the top or bottom of the grid no longer drags the sheet around.
101. **Pomodoro never shows more than the session's length:** starting used to show 25:01 for a moment (the screen's last tick was from just before Start).
102. **The Habits tab icon is a flame** (streaks), picked by the owner from a preview. The "smoking" picker icon is the cigarette again; the iOS "smoke" glyph looked like a cloud.
103. **Drag handles are six dots** (two columns of three) on Today's tasks and in Reorder Habits, as the owner asked, instead of three lines.
104. **Messages with Undo stay 3 seconds**, as the owner asked (Material's were 4 and 10). TalkBack users get the same 3 seconds.

## Architecture review fixes (15 Oct)
105. **Editing a habit's schedule, time or length keeps the habit whole.** Saving in the task editor (habit page › Edit › Schedule, time and length, or tapping the task on Today) used to build a fresh task, so it reset the habit's icon, colour, description and streak goal, put it back at the end of the Habits list, turned a Quit habit into a Build habit (which then showed on Today), and, for a habit that had been restarted or rescheduled before, cut it off from its earlier history. Those now carry over. "This day only" still makes a plain one-off task for that day.
106. **A city found through the phone's place search takes the phone's time zone.** The search gives coordinates but no time zone, and the app used to keep the old one. A traveller who picked their new city that way (for example Paris, while the saved city was Tashkent) got Paris prayer times shown on Tashkent's clock, three hours off, the day changing at the wrong midnight, and the "you have travelled" card that never went away. At home the phone's zone is the same as before, so nothing changes there. Cities from the built-in list keep their own zone.
107. **An unknown time zone id falls back to the phone's zone instead of crashing.** A backup made on a phone with a newer time zone list could hold a zone this phone doesn't know, and every screen crashed on it.
108. **TalkBack on Today and Habits.** Today's tick boxes now say what they tick and whether they're ticked ("Maghrib, checkbox, checked"; "Night Dhikr, checkbox, not checked"); before, each was an unnamed box with no state. "Skip today" is also offered as a TalkBack action on each task, since swiping a row isn't possible with TalkBack. Each day in a habit's strip is read as "Morning Dhikr, Tuesday 13 October" with "Done", "Not done", "Slipped", "Clean" or "Not scheduled". Nothing changes on screen.

## Owner answers to the review, 15 Oct
109. **Above 48° north or south the night rule defaults to "one-seventh of the night".** With "middle of the night", Isha in Moscow or London in June falls after midnight, on the same minute as the next Fajr; with one-seventh it is about 22:15 in Moscow. Below 48° (all of Uzbekistan) nothing changes. A rule picked in Settings › High latitudes is always kept, at any latitude, and Settings shows the rule in use. Settings saved by 1.0.1 can't tell a hand-picked "middle of the night" from the old default, so a user above 48° who had picked it by hand gets one-seventh until they pick it again; any other rule picked before is kept.
110. **Tap targets on Today and Habits stay as they are; the bottom tabs now tell TalkBack which is selected** ("Habits, tab, selected"). Checking on the emulator showed that Compose already gives every small control a 48 dp touch area without changing how it looks: tick boxes, prayer circles and the + buttons report 48 × 48 dp, and each day of a habit's strip takes the whole gap to its neighbours (16 × 48 dp). The review's finding that these were 13–28 dp judged by the drawn size and was wrong. New tests keep the 48 dp touch areas from regressing. Before-and-after screenshots of Today and Habits are pixel-identical apart from the status-bar clock.
111. **One "today" for the whole app: the date in the saved city's time zone.** Books (pages read from the list), the More cards for Qazo and Pomodoro, the Qazo and Pomodoro screens, the Pomodoro "today" count in its notification, the Qazo reminder's "goal already met" check, the Notes "Today / Yesterday" sections, the times in Quick add's preview and the backup file's date used the phone's date instead. That only differed while travelling with a manually chosen city, but then two screens could disagree about which day it was. All of them now take the date from the same place as Today, and screens or cards left open move to the new day at midnight. The reminder clock times themselves (a Qazo reminder at 20:00, Pomodoro's "ends at") stay on the phone's clock, since they are read next to it. The alarm planner's window of watched days also follows today, so a process that stays alive for days keeps re-planning reminders after ticks and skips.

## Uzbek alphabet (16 Oct 2026)
112. **Two Uzbek options in Settings › Language: "Oʻzbekcha" (the current alphabet) and "Özbekça" (the 2026 alphabet the Senate approved on 10 September 2026: ş, ç, ö, ğ for sh, ch, oʻ, gʻ; "ng" and the glottal-stop apostrophe stay).** The owner tried the app fully switched to the new alphabet, didn't like it, and chose to keep the current alphabet as normal Uzbek with the new one as an extra choice. Oʻzbekcha is `values-uz` (language code "uz", what everyone who picked Uzbek before keeps); Özbekça is `values-uz-rXN`, generated from it by `tools/uz_new_alphabet.py` (code "uz-XN"; XN is a private-use region, so a phone set to Uzbek never lands on it by accident).
113. **Typing works in either alphabet:** Quick Add ("peşindan keyin", "har çorşanba", "iş kunlari"), the automatic category guess, and city and icon search accept the old and the new spellings, since people will type both for years. Built-in city names and Notes' text search are unchanged.

## Owner feedback, 20 Oct
114. **The More cards show only the title and the live status**; the one-line descriptions (and the Settings card's) are gone. Settings also drops the explanations under Task reminders, Week starts on and Completion sound.
115. **Today's header date is spelled out in Uzbek** ("Bugun · Payshanba, 15-oktabr"); English keeps "Thu 15 Oct". A header title that's too long shrinks a little (down to 17 sp) instead of being cut off.
116. **The prayer dial's labels sit outside their markers by their own size**, so long names (Bomdod, Xufton) no longer overlap the ring.
117. **"Show N done" has a chevron** that points down while done tasks are hidden and turns up when they're shown.
118. **Pomodoro redraws on the timer's own seconds**, so 25:00 turns to 24:59 exactly one second after Start (it could take up to about two seconds when the screen followed the phone clock's seconds).
119. **Quick Add closes by dragging it down** (by its grab bar or anywhere on it); a short pull springs back.
120. **Statistics follow the theme colour:** the category line charts (with a soft fill under them) and the radar's shape use the theme's main colour instead of ink. The three summary figures sit in one card with word-wrapping labels, values that shrink to fit, and units in the app's language ("4s 26d", "133s" in Uzbek). The "noticeable changes" rows put "vs the previous N days" on its own line.

## First-run setup (20 Oct)
121. **New installs open on a four-step setup** modelled on the owner's references but in Sakina Day's own look:
   - **Welcome**, in the app's light style: the crescent icon, "Welcome to Sakina Day", "A calm day, built around your prayers", a preview of the prayer dial on a sample afternoon, and a language picker (English, Oʻzbekcha, Özbekça) that switches in place.
   - **Location**, over the owner's photo of the Prophet's Mosque in Madinah (a minaret framed by the courtyard umbrellas; Yasmine Arfaoui on Unsplash), darkened at the top and bottom for the text: why the app asks, "Locate me" and "Skip". The city and permission steps use the same photo.
   - **City**, after Skip or when locating fails: search plus Uzbekistan's cities suggested.
   - **Permissions**: notifications (Allow, then a green "Allowed"; "Open settings" once Android stops asking) and battery optimisation (Turn off, then "Done"), with the chosen city shown at the top, then Continue.
   Every step can be skipped. The setup replaces the app's old first-launch notification and battery prompts for new installs.
122. **Who sees it:** anyone who has no city yet and hasn't finished the setup. People updating from an older version already have a city and go straight to Today. Someone who once skipped choosing a city on an older version sees it once. The decision is made once per launch, so choosing a city during the setup doesn't end it before the permissions step.

## Moon icon and name (21 Oct)
123. **The launcher name is just "Sakina"**, in every language. Only the label under the icon changed; the package name and signing are the same, so updates install over the old app.
124. **The owner's moon icon replaces the crescent-and-sun icon**: a cream crescent and cloud with small stars, from the owner's icon kit, in nine colours (one per theme). Ink, on a near-black tile, is the default and what the welcome screen shows.
125. **Settings › App › App icon picks the colour, separately from the theme.** The owner chose this over an icon that follows the theme, because changing the icon makes Pixel and some other launchers take it off the home screen, which shouldn't happen just from trying themes. The picker says so. The choice is saved in settings, so backups carry it, and it is put back on the launcher at every app start.
   - **Where it shows:** the home screen and app list, recents, the share-sheet entry on phones whose share sheet uses it, and the tint of the notification moon (Android 12–15).
   - **Where it can't:** Android draws some things with the app-wide icon, which apps can't change at runtime: Settings › Apps › App info, Pixel's share sheet, and notifications on Android 16 and later, which show the app icon instead of the tinted moon. Those stay Ink.
   - The first update to this version moves the launcher entry once, so a home-screen shortcut from an older version may need adding again.
126. **Notifications use the kit's moon silhouette**, tinted with the chosen app icon's colour (near-black for Ink, green for Kale, and so on).
127. **Each colour also has a light icon** (21 Oct, from the owner's second icon kit): the moon in the theme's colour and a frosted cloud on a pale tile. Settings › App icon shows two groups, Dark and Light, nine each. Light icons are stored as `<theme>_light`, read "Kale · Light" in Settings, and tint notifications like their dark twin. Android doesn't switch launcher icons with dark mode, so light and dark are simply two more choices.
128. **The app is called just "Sakina" everywhere you read it** (22 Oct): the setup's welcome and battery text, the backup import errors, and backup files (`sakina-backup-<date>.json`). The launcher label was already "Sakina". This replaces the "Day" suffix from 96. The setup's photo pages also lost the navy tint and gold accents: black glass rows and a white Continue button.
129. **Two home-screen widgets, after the owner's mock-ups** (22 Oct). This replaces 78 (the widget stays light): both follow the phone's dark mode, in neutral ink and cream rather than the app theme, since the launcher draws them.
    - **Today** (4×3, the old habits widget's slot, so placed widgets carry over): "Isha now · Fajr in 8h 36m · 05:07" with the prayer's glyph on a disc in its sky colour, a + that opens Quick Add after the current prayer, and that prayer's tasks with tick boxes and planned times, open ones first. If the current prayer has nothing, it shows the next prayer's tasks; if that is empty too (always the case after Isha, as the next prayer is tomorrow's), the whole day's. The footer counts the whole day and only shows when the widget is tall enough. Between sunrise and Dhuhr the header reads "Morning"; before Fajr it is still Isha.
    - **Next prayer** (2×2): the countdown inside a ring that fills clockwise from the current prayer's time to the next one's, in a gradient from one prayer's sky colour to the next (night blue to dawn after Isha, gold to sunset after Asr). The mock-up's ring looked full; a filling ring says how far through the wait you are.
    - Both redraw at the start of every minute while placed, with an alarm that doesn't wake the phone. Widget picker previews (Android 15 and later) use the mock-ups' sample evening.
130. **A Pomodoro widget** (22 Oct, from the owner's references, drawn like the Today widget). One widget that changes with its size: 4×2 shows the round ("Focus · 1 of 4"), the task (or "Pick a task in the app"; in a break, a hint to stretch or rest), round dots, a big countdown with when it ends, Pause and Skip (Resume and Stop when paused, Start before a session) and a progress bar; 2×2 a ring of the time still to go with the mode, the countdown and one button; 4×1 a strip with today's goal ring ("3/8"), the focus time today and "▶ 25 min". Ink for focus, green for a break, grey for the ring and bar while paused. Start from the widget has no task, as there is no typing on a widget. The countdown is a system chronometer, so it ticks each second without the widget redrawing; the ring and bar move each minute. Buttons go through the same controller as the screen and the notification, so all three always agree.
131. **Settings › Widgets** (22 Oct) replaces "Add Today widget to home screen". The row now reads "Add widget to home screen" and opens a page showing every widget (Today, Next prayer, Pomodoro) as it will look: each preview is drawn by the widget's own code with the picker's sample evening, on pure black as a stand-in wallpaper (like the setup's photo pages; a theme colour could match a widget in the phone's dark mode), and follows the phone's dark mode like the widget. Tapping a card or its "Add to home screen" opens the launcher's own placing dialog. A preview's buttons don't work, so a stray tap can't tick a real task. Launchers that can't place widgets for an app get the steps to add one by hand instead of the buttons. On Android 11 and older the Today preview's task rows stay empty (the list needs a launcher to fill it).
132. **Every widget has a preview image** (22 Oct) for the widget picker and the "Add to home screen" dialog: the widget drawn by its own code with the sample evening, in English. Android 15 and later show a preview published by the app instead, in the app's language, once the system accepts it (it allows only a few an hour, so a refused one waits an hour).
133. **The widgets follow the app's theme and Appearance setting** (22 Oct, the owner's request). This replaces the "neutral ink and cream, system dark mode" part of 129 and 130.
    - The theme's accent colours the Today widget's + button and ticked boxes, and the Pomodoro widget's buttons, badge, round dots, ring and bar; a break stays green and a paused session grey, as in the app. The card, text, lines and tracks are the app's own light or dark neutrals.
    - Appearance works as in the app: Light and Dark keep the widgets light or dark whatever the phone says, System switches with the phone. As the app defaults to Light, a phone in dark mode shows light widgets until System or Dark is picked.
    - The prayer badges and the Next prayer ring keep their sky colours in every theme: they mean the time of day, not the accent.
    - On Android 11 and older the rings can't be tinted and keep neutral colours; everything else follows the theme. Settings › Widgets draws its previews in the current theme; the widget picker's previews use the default (Ink, light), as the picker can't know the user's choice.
134. **When the home screen shows nothing after "Add to home screen"** (22 Oct, the owner's phone): Android reports the request as sent even when the launcher then ignores it (Xiaomi, Redmi and POCO do until the app may add home-screen shortcuts). If no Add window has appeared two seconds after a tap, Settings › Widgets shows how to allow it, with a button to the app's settings, and the manual way to add a widget.
135. **Adding a widget from Settings › Widgets asks first and confirms after** (22 Oct, the owner's request). On Xiaomi, Redmi and POCO phones the page checks MIUI's "Home screen shortcuts" permission before asking the launcher; without it, a dialog explains and opens MIUI's permission page, and on coming back with it allowed the widget picked is added straight away. Once the launcher has placed a widget, a short message says "Pomodoro widget added to your home screen", and each card shows when its widget is already there ("On your home screen", with "Add another"). The permission is read through a MIUI-only setting; if a phone won't say, the Add window is simply tried, and the "nothing appeared" help (134) still covers it.
136. **Prayer sounds can be heard before they are picked, and the phone's own sound is a choice** (22 Oct, the owner's request). In a prayer's reminder sheet each sound has a play button (adhan, the phone's sound, or one vibration); it plays at the notification volume, as the reminder will, one at a time, and stops when the sheet closes or the app is left. "Phone's sound" uses the phone's default notification sound and follows it if it changes later; the alarm sound was not used, as it rings until dismissed.

## Russian (22 Oct)
137. **Russian is the fourth language** (the owner's request), in Settings › Language and the setup's picker as "Русский"; a phone set to Russian gets it without choosing.
    - **Prayer names** are the ones Russian-speaking Muslims read in print: Фаджр, Восход, Зухр, Аср, Магриб, Иша. After a preposition the text says "после намаза Иша" rather than declining the name ("после Иши"), so one string fits every prayer.
    - **Qazo** is "Мои каза-намазы", with хайд, нифас, истихада and витр as Russian Hanafi texts write them.
    - **Today's date** reads "Четверг, 15 октября", full names like Uzbek. Short counts use "ч" and "м" ("4ч 26м") where space is tight and "мин" elsewhere.
    - **Quick Add** understands Russian as well as English and Uzbek: "читать 20 мин после иши", "каждый вт и чт", "по будням", "в 7 утра", "завтра в 19:30", "до 31 декабря", "в течение 3 недель", "#учёба". "Через день" means every other day, not "in a day". Without "в", "3 дня" is three days, not 3 pm.
    - **Typing in Russian finds things:** the category guess, the habit icon and emoji search, and the offline city list (a city typed in Russian, "Ташкент", is saved under that name). The Notes total words "итого" and "всего" already worked.
    - **"1st Mon" in the entry editor** was English in every language; it is now translated (Uzbek "Birinchi Dsh", Russian "Первый Пн").
138. **Settings choices open a bottom sheet, not a dropdown** (owner's request, 24 Oct). Language, Week starts on, Method, Madhhab, High latitudes and Hijri date are `ChoiceRow`s: the row shows the value and a chevron, and tapping it opens `ChoiceSheet`, a list of radio options. A tap only moves the selection inside the sheet. Done saves it, and Cancel or a swipe down leaves the setting as it was. The sheets show what each choice does: Madhhab lists each option's Asr time today, Method and High latitudes show "Today: Fajr … · Isha …" for the option being considered. The language options have no description line (owner: not needed). On the rows, ⌄ marks a row that opens a list of choices and › one that opens another screen. Language now uses the two-bubbles icon, so it no longer shares Timezone's globe.
139. **Main screens have no tagline under the title** (owner, 24 Oct): Settings ("preferences"), More, Habits, Stats and Books show only their title. Today keeps its line because it is information (the Hijri date and the city), and inner screens keep subtitles that tell you what to do ("drag ≡ to move").

## Qazo look (24 Oct)
140. **A prayer's count is changed in a sheet, not with a + button on the row** (owner's mock). Each Prayers row is name, count chip and ✓. Tapping the chip opens a sheet: the number between − and +, a dashed "Missed one today" (adds one and logs it in Recent, like the old +), then Cancel and Save. Saving a typed number sets the count without touching history. The sheet opens without the keyboard; tapping the number brings it up with the number selected, so typing replaces it.
141. **Qazo periods are picked in our own sheet, not Material's DateRangePicker** (owner: its header wrapped "Feb 4, / 2028" and it allowed future dates). From and To tiles on top (the active one outlined), the day count under them, then one month in the user's week order with a year list behind the month title, so a period years back is a few taps away. Days after today and before the birth date can't be picked. The first tap sets From, the next sets To; tapping before From moves From.
142. **Destructive confirms use a filled red pill** (owner's mock for "Delete all Qazo data?"): `ConfirmDialog` in `ui/components`, Cancel as bold text and the action as a pill. The row that opens it is a bordered card with a red trash icon and label, as in Settings › Reset.
143. **Your details follows the owner's mock:** bold sentence-case section titles (also in Qazo settings and on the Qazo cards), Male/Female as a segmented control, add rows with a leading +. The "Prayers counted" (Witr) section left this screen; the estimate says which prayers are counted and that Witr is changed in Qazo settings. The estimate lists From puberty and Until regular prayer as month · age, the days and what is taken off, Each prayer and a large Total. Missing details are listed plainly ("Add these to see your estimate:"); impossible values stay red sentences.
144. **Last 7 days shows the goal as a dashed line** with "goal N a day" beside the title; every day shows its number, 0 included, and today's day name is bold.

## Books look (24 Oct)

145. **Add a book is a sheet, opened from a + in the Books header** (owner's mock and "like Today's"). Title, Author (optional) and Pages as outlined fields whose label and outline turn ink while focused, then icon and colour, the hint "Add the number of pages to continue…" until the book can be added, and Cancel / Add. The author goes into the existing "Author or description" field, so no database change. Icons: five book-ish ones in the chosen colour plus a tile for the full picker (a key picked there joins the row). Colours: the whole palette as dots, all in view, so the default (plum) is visibly picked.
146. **An empty Books tab shows "What are you reading?"** with one line on what the tab does and a full-width "+ Add a book" pill (owner's mock). Once any book exists, reading or finished, the usual Currently reading card returns.
147. **Edit book has Delete book** (owner), a red trash row under Colour with the red-pill confirm (142). It deletes the book with its reading days and notes, with no Undo (the confirm says so), and goes back past the book's page to Books. Swipe-to-delete with Undo on the Books list stays.

## Stats cards (24 Oct)

148. **Each category card draws its trend in the category's own colour** (owner's reference), with a light wash of that colour under it, and the line is a smooth monotone curve rather than straight segments (owner: "the edges are too sharp"); monotone so it never dips below zero or peaks above a real day. The card reads dot + name with the total on the right, then the curve, then "Score 3.9 / 10" and the change. A change within ±5% reads "about the same"; an empty window shows a flat line, "Score —" and no change. The period pills are written in full in every language (owner): "7 days / 30 days / 90 days", "7 kun …", "7 дней …". They stay in the header (owner), slimmer than other pills (8dp side padding, 6dp apart) so "Статистика" still fits beside them.
149. **No "Notable shifts" list under the balance chart** (owner: the cards already give this). Each category card shows its own change against the prior period, so the four-row list repeated it.
150. **The balance chart has no title and no legend line** (owner): "5-axis balance · 30d" and "solid = current · dashed = prior period" are gone; the period is in the pills above and the dashed outline still shows the prior period. The title stays as the chart's TalkBack label.

## Habit strip (24 Oct)

151. **The habit strip is squares and dots** (owner's reference): a scheduled day is a rounded square, in the habit's colour once done and beige while open; a day off is a small grey dot; today has an ink ring around its square. The gaps stretch so a whole number of days fits the card, with no half day at the left edge. The legend reads "filled = done · dot = not scheduled".
152. **A habit's icon tint fills the inside of its week ring** (owner): a circle 2dp inside the ring instead of a small rounded square.
153. **A day off can be ticked** (owner: "I might do it even if it's not scheduled"). Tapping a dot fills it in the habit's colour; tapping again clears it. It shows as done but never counts toward the streak, best or rate, which follow the schedule, so doing extra never moves the goalposts. A gap while the habit was stopped still can't be ticked.
154. **An empty Habits tab shows "Build your first habit"** (owner's mock): a line on what a habit is here, a full-width "+ New habit" pill (as on empty Books, 146), and "Or try one" with four dashed suggestions. A tap adds the habit at once, every detail filled, daily from today: Morning adhkar after Fajr (10 min, teal), Read Quran after Isha (15 min, green), Walk after Asr (20 min, orange, Physical) and No phone at night after Isha (a quit habit, violet), each with a one-line note, named in the app's language. On a 360dp phone the suggestions stack; wider phones fit two a row. The old "Open Today" button is gone.

## Today prayers (24 Oct)

155. **Each prayer is one card with its tasks inside** (owner's references). The header has the tick circle, the name with its time beside it, a "Now" pill (amber dot) on the current prayer, how its tasks stand ("1 left", or "4 of 4 done" once all are done) and a + that adds a task after that prayer. That + replaces the dashed "+ add task after …" rows and the bullets down the left. The current prayer's card has a border in the theme's colour. Tasks sit under the header, divided by hairlines: tick box, title (grey once done, no strike-through), then "16:07 · 20 min · ● Educational".
156. **Done tasks fold away once a prayer's time has passed**: behind "1 done ⌄" at the bottom of the card while some are still open, or into the header's "4 of 4 done ⌄" once all are; a tap shows them, the chevron turning up. The current and later prayers show all their tasks. Night (fixed-time tasks before Fajr) is a card like the others, with a moon instead of a tick circle and no +.
157. **Today has no drag and drop** (owner). Tasks keep the order they are planned in; swiping right still marks done and left skips. The "Marked done" snackbar now names the task: "Night Dhikr done · Undo".
158. **The dial's prayer markers show whether each prayer is ticked** (owner's reference): an empty white circle with a bold ink ring until it's prayed, then a filled ink circle with a bold white tick, matching the tick circles in the list. The old gold dot is gone. Sunrise isn't prayed, so it stays a small plain ring.
159. **An empty day shows "Plan what comes after each prayer"** (owner's reference), from today on whenever there are prayer times: "Tap + on a prayer, or start with one of these:" and three rows, each with a round +: Morning adhkar (after Fajr, 10 min, Spiritual), Read Quran (after Maghrib, 15 min, Spiritual) and Plan tomorrow (after Isha, 5 min, Financial). A tap adds that one-time task to the day shown, and the card gives way to the list. A past empty day still says "Nothing was scheduled this day."; without a location the old line stays. Uzbek "after Fajr" is now "Bomdoddan keyin" (was "Bomdod dan keyin"), here and in the habit editor.
160. **The dial's markers are ink, not the theme's colour** (owner): near-black in light themes, off-white in dark ones. The ring has its own sky colours, and a raspberry or blue marker fought them. The tick circles and boxes in the list keep the theme's colour.
161. **Any prayer folds once all its tasks are done, the current one too** (owner: "I can't close the section even if all the tasks are done"): "3 of 3 done ⌄" folds and unfolds it. A passed prayer still also folds its done tasks behind "1 done ⌄" while others are open; the current prayer shows them all until the last is done.
162. **Quick add in the owner's style**: no "QUICK ADD" label; a field with an ink outline where recognised words get a soft tint and stay ink; chips below say what was understood ("Tomorrow", "18:00", "15 min", "after Isha", "weekly · Tue Thu Sat") with the category as an outlined chip with its dot, shown even when it was guessed from the title (tappable only when typed, to turn the "#tag" off). Under them, plainly: "Fri 16 Oct, 18:00 · once". Then two equal pill buttons, "Edit details" and "Add" (was "Log ↵").
163. **The calendar is a "Choose a day" bottom sheet** (owner's reference), not a dialog: month name between ‹ › arrows, the week in the user's order, the shown day as a filled circle, today in bold, always six rows so the sheet doesn't jump between months, and an outlined "Today" pill at the bottom right (owner: "Today", not "Go to today"). No done/partly dots under the days (owner).

## Task and habit editor (25 Oct)

164. **One editor for tasks and habits** (owner's references and answers). Habits' + opens it as "New habit" with "Track as a habit" on and Daily picked; a habit's Edit opens it as "Edit habit"; Today and Quick add's "Edit details" open it as "New task" / "Edit task". The old habit editor is gone. Top to bottom: × · title · Save; Name; When (prayer chips and "Set time", which adds "Starts at 08:00 ›"; Length with − / + through 5 min … 8 h); Repeat (Once adds a Date row that opens the Choose a day sheet; Weekly adds square day toggles in the user's week order; Monthly and Custom keep their options) ending in "→ Next: tomorrow after Fajr · 16 more this month"; Area (dot chips, picked one filled with its dot ringed; until one is picked, the guess from the title shows picked and is what's saved); then the habit card; then, when editing, "Stop repeating" and "Delete task".
165. **"Track as a habit" is opt-in** (owner). A repeating task shows on the Habits tab only when it's on; tasks from before (schema v8) all stay tracked, so nothing moves on upgrade. New tasks, Quick add repeats and Today's suggestions start untracked; the Habits tab's suggestions and its + start tracked. A one-time task can't be a habit (the switch is off and says so). Turning it off hides the habit but keeps its history; on again brings it back.
166. **The habit card**, when tracked: Build a habit / Quit a habit (fixed once the habit exists, since its history means done days or slips), "Icon and colour ›" (a sheet with the colours as circles, then the icons to search or browse; picks apply on Done), a streak goal (None, 7 … 100 days) and an optional note. A quit habit hides When and Repeat: it is every day and marked only on slips; once saved it stays a tracked quit habit (the switch is locked), since untracked it would become a daily task on Today. Look, kind, goal, note and tracking apply to every part of a habit; "Only this day" still applies a new look and tracking to the whole habit, and turns that day into a plain one-time task. The streak goal is kept while untracked, so it returns with tracking.
167. **"Change only this day?"** is asked only when a repeating task's schedule changes (name, time, length, repeat or area) and says which: "\"Family dinner\" repeats. You changed its length." with "Only Thu 15 Oct", "This and all future days" and "Keep editing". A look-only edit saves without asking. Deleting a habit from its page returns to the Habits list. The icon picker everywhere shows plain grey squares, the picked one washed and outlined in the chosen colour.
168. **When an area guess ties, Spiritual wins** (seen while checking the editor: "Read Quran" was guessed Educational). One word voting Educational ("read") and one Spiritual ("Quran") now gives Spiritual, in every language ("Qur'on o'qish" too), since a faith word names what the task is about. Other ties keep the first word's area.
