# Notes mini-app QA (2026-10-14, emulator API 37, release build)

Not exhaustive: see "Not tested" at the end. Coverage is one device, English only, default text scale unless stated.

## Fixed in this pass (uncommitted)
| ID | Issue | Severity | Fix | Verified |
|---|---|---|---|---|
| NOTES-001 | Checklist circle sat ~2.5–3dp below the text centre, and the 24dp circle nearly touched the rows above and below | Low/Med (visual) | `BlockViews.kt`: circle lifted 3dp (scaled by text scale), diameter 22dp | Pixel-measured: circle centre within 1.5px of text cap-height centre; gaps visible in zoomed screenshots |
| NOTES-003 | Bullet, dash and number markers sat ~3dp (8px) below their text; "1." was visibly off baseline | Low/Med (visual) | `BlockViews.kt`: same 3dp lift on the marker box | Pixel-measured: bullet 335.5 vs 336, dash 408 vs 407.5, numbers identical |
| NOTES-002 | Editing toolbar flashed off for 50–100ms after every Enter | Medium (visual, every Enter) | `NoteEditorViewModel.kt` pending-focus guard (details below) | Unit test fails before / passes after; on-device after-fix check incomplete |
| NOTES-004 | Note Options sheet: the Read Only caption ran right up against the switch | Low (visual) | `EditorSheets.kt`: 12dp end padding on the caption column | Screenshot of installed build: wraps with a clear gap |

Not covered: larger text scale / serif font / ticked-circle alignment re-check; no automated pixel tests.

## NOTES-002: toolbar flashes on every Enter (reported as "glitching / re-rendering everything") — FIXED in code, on-device confirmation incomplete
- **Reported on:** Redmi Note 14 (not a slow phone), so hardware speed is not the cause.
- **Not visible with adb key events** (`input keyevent 66`): 60-line note stayed smooth (4.6% janky frames).
- **Visible with a real keyboard Enter:** screen-recorded at 60fps (601 frames) while tapping the keyboard's Enter key 5 times. After every press the editing toolbar (Undo/Redo/Done in the top bar and the formatting bar at the bottom) disappeared for 3–6 frames (about 50–100ms) and came back, so the whole top and bottom bars flipped to their non-editing layout and back. Frame stats in that run: 52% janky frames, 90th percentile 57ms, 99th 113ms. Run was against the build **before** the fix.
- **Root cause (reproduced in a unit test):** Enter creates a new line and the view model marks it as focused. When the new text field first appears, Compose's `onFocusChanged` reports "not focused" before focus has actually moved to it. `NoteEditorViewModel.onFocus(id, false)` saw `focused == id` and set `focused = null`, so `editing` turned false until focus really arrived a few frames later (longer on a real keyboard, which restarts its input connection on a focus change).
- **Fix:** `NoteEditorViewModel.kt`: a line the screen was asked to focus but doesn't yet have focus is "pending", and its first "not focused" report is ignored. A line that really had focus and loses it still ends editing. `clearFocus()` clears the pending line.
- **Tests:** two new tests in `NoteEditorViewModelTest`: `aNewLineReportingNoFocusBeforeItGetsFocusKeepsTheEditorInEditingMode` (failed before the fix with `expected: 2 but was: null`, passes after) and `aLineThatHadFocusAndLosesItEndsEditing` (passes before and after, guards the other direction). Full suite after fix: 486 tests pass, lint 0 errors.
- **Not confirmed on a device after the fix:** the emulator was restarted and then hung on a System UI "not responding" dialog, so later recordings are invalid (14–108 frames captured, up to 100% janky, 0 frames rendered in some runs). Both the "before" and "after" re-measurements under the same conditions failed for that reason. The 5-for-5 flashes before the fix, the failing-then-passing test, and the code path are the evidence; the on-device after-fix check is still to do, ideally on the Redmi.
- **Edge case to know about:** if the screen's focus request ever fails, the line stays "pending", so the toolbars would show as editing with no focused field until the user taps a line or Done. `requestFocus` is already wrapped in `runCatching`, and tapping a line or Done clears it.
- **Other observations:** the page also shifts a few pixels when Enter adds a line near the bottom; very fast injected input (about 10 keys/s) drops characters (known limit in CLAUDE.md).

## Fixed after this pass (branch qa-open-items)
| ID | Fix | Check |
|---|---|---|
| A11Y-1 | The checklist circle is a toggle named after its item ("Milk, checkbox, checked"); the fallback label is "Checklist item", not "Done" | Code; TalkBack not run |
| A11Y-2 | Background swatches are named radio buttons ("Default", "Amber" …) that report which is selected; the shared colour grid reports its selected colour; the text-size slider is labelled "Text size" | Code; TalkBack not run |
| UX-1 | Edit Folder puts the caret at the end of the current name, as New Folder does | Emulator |
| UX-2 | In the Link sheet, the keyboard's Enter links the web address, links the note with exactly that title, or creates it | Code |
| UX-3 | The text-size slider sits above the sample text, so the sample growing can't move it | Emulator |
| UX-4 | With "Sort Checked Items: Automatically", items ticked before it was turned on show below the others when a note opens (`DocEditor.sortCheckedRuns`) | Unit tests |
| TEST-1 | `MoreViewModelTest` waits for the final status, not the first "2 left"; 10/10 reruns pass | 10 reruns |
| OBS-1 | Not a bug: Appearance defaults to Light (decision 75); choosing System follows the phone's dark mode (`isSystemInDarkTheme`) | Code |

## Open observations (not fixed)
- **A11Y-1:** The checklist circle's accessibility label is "Done", the same as the top-bar Done button, and its ticked state is not exposed.
- **A11Y-2:** The note background swatches are unlabeled radio buttons, and the selected one is not reported as checked. The Notes font-size slider has no label either.
- **UX-1:** Edit Folder does not focus its name field (New Folder does).
- **UX-2:** In the Link sheet, pressing the keyboard Enter after typing the URL does nothing; the link only inserts when the "Link to …" row is tapped.
- **UX-3:** The font-size slider shifts down ~84px when the preview paragraph wraps to two lines, so a drag can drift off the track.
- **UX-4:** With "Sort Checked Items = Automatically", items ticked earlier stay put; only items toggled afterwards move to the bottom. May be intended.
- **ENV-1:** A floating round "≡" button appears over the screen while Gboard is active. It belongs to the InputMethod window (emulator Gboard), not the app.
- **TEST-1 (flaky, pre-existing):** `so.mindful.more.MoreViewModelTest.cardsShowLiveStatus` fails intermittently: 3/10 reruns without my changes, 2/10 with them. Asserts `[2, 1, 5]`, gets `[2, 0, 5]`; looks like awaiting an intermediate flow value.

## Test results
| ID | Test | Status |
|---|---|---|
| NOTES-T01 | Folders screen, All Notes list and counts | PASS |
| NOTES-T02 | Folders Edit mode (delete handles) | PASS (opened, not deleted) |
| NOTES-T03 | New Folder sheet: name, colour grid, Icons/Emoji | PASS |
| NOTES-T04 | Create folder, empty-folder state, create note inside | PASS |
| NOTES-T05 | List More menu: Select Notes, Sort By (Date Edited/Created/Title, Newest/Oldest), Settings, Add/Edit/Delete Folder | PASS (menus open; Sort by Title applied) |
| NOTES-T06 | Select Notes, then Move to another folder | PASS |
| NOTES-T07 | Edit Folder rename | PASS |
| NOTES-T08 | Delete Folder confirmation text | PASS (cancelled, not deleted) |
| NOTES-T09 | Notes Settings: Start With, Sort By, Order, Sort Checked, Math Results, Font dropdowns, font slider | PASS |
| NOTES-T10 | Global search | PASS ("1 Note Found" for "pear") |
| NOTES-T11 | Editor: new note via deep link, Enter creates lines, title style | PASS |
| NOTES-T12 | Find: highlight, N of M, Next/Previous wrap, Match Case, Whole Words, no-match state | PASS |
| NOTES-T13 | Replace one, Replace All | PASS |
| NOTES-T14 | Math: "2+3*4=" offers 14, Enter keeps it | PASS |
| NOTES-T15 | Bulleted/Dashed/Numbered lists, Block Quote, Monostyled, Divider; Enter twice exits a list | PASS |
| NOTES-T16 | H1/H2/H3, Bold, Italic, Strikethrough | PASS |
| NOTES-T17 | Checklist: add, wrap long item, tick/untick, Enter on empty item exits list | PASS |
| NOTES-T18 | Sort Checked Items: Automatically | PASS (see UX-4); setting reverted to Manually |
| NOTES-T19 | Undo, Redo | PASS |
| NOTES-T20 | Add Link (web), Open/Remove Link chips | PASS (see UX-2); Open Link not tapped |
| NOTES-T21 | Share sheet: Share, Share Screenshot, Export Markdown/PDF/HTML open the chooser with the right payload | PASS |
| NOTES-T22 | Copy, Copy Markdown | NOT RUN (clipboard not inspected) |
| NOTES-T23 | Note menu: Pin, Duplicate-menu entry, Move, Delete, Recover from Recently Deleted | PASS (Duplicate not executed) |
| NOTES-T24 | Summarize: word/char counts | PASS (14 words / 64 characters, hand-verified) |
| NOTES-T25 | Note Options: Background (pink), Read Only blocks typing and keyboard | PASS |
| NOTES-T26 | Math Results per-note options | NOT RUN (opened only) |
| NOTES-T27 | Voice Note: permission prompt, denial dialog, grant, record, pause, save, play | PASS |
| NOTES-T28 | Take Photo, Choose Photo | NOT RUN |
| NOTES-T29 | Import Markdown | NOT RUN (file picker) |
| NOTES-T30 | Uzbek strings: key and placeholder parity | PASS (197/197 keys, 0 mismatches, static check) |
| NOTES-T31 | Uzbek UI rendering | NOT RUN |
| NOTES-T32 | Deep links: notes/quick, notes/share/<text>, bogus note id | PASS |
| NOTES-T33 | Quick Settings tile, text shared in from another app | NOT RUN |
| NOTES-T34 | Recently Deleted: Edit / delete forever / recover all | NOT RUN |
| NOTES-T35 | Swipe actions on note rows, long-press menu on folders | NOT RUN |
| NOTES-T36 | Full JVM suite + lint after changes | PASS (484 tests, lint 0 errors); one earlier run hit flaky TEST-1 |

## Not tested
Take/Choose Photo and image viewer, Import Markdown, Copy/Copy Markdown contents, Math Results per-note modes, indentation, selecting text and applying styles to a selection, text colour and highlight, Duplicate result, Recently Deleted bulk actions, row swipe actions, Quick Settings tile, share-in from other apps, Uzbek rendering, other themes and dark mode for Notes, larger text scale, TalkBack, very large notes, process death during editing.
