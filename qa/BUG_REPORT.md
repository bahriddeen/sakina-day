# Mindful QA — Bug Report

**Base pass: no defects. Notes pass: four bugs found and fixed in code (NOTES-001, -002, -003, -004), plus a pre-existing flaky test; see `qa/NOTES_QA.md`.**

Open observations (not bugs, not confirmed):
- **OBS-1 (NEEDS REVIEW):** With system night mode on, the app stayed in the light Ink theme. This is probably the intended in-app theme preference (themes are chosen in Settings), but the setting was not inspected. Confirm that "follow system" works if the setting exists.
- **OBS-2 (Low, UX, not verified further):** At font scale 2.0 the bottom-bar labels nearly touch each other ("Today" / "Habits"). Still legible, no clipping.
- **OBS-3:** Lint reports 94 warnings that I did not triage.

Nothing was fixed because nothing was reproduced; no source files were changed.
