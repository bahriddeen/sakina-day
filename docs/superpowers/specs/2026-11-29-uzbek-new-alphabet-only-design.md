# Uzbek in the new alphabet only

Date: 2026-11-29. Size: small change. Approved by the owner.

## Why

The owner asked to remove the old Uzbek alphabet (oʻ, gʻ, sh, ch) from the app completely. This reverses DECISIONS 112, which the owner confirmed.

## Goals

- One Uzbek option, "Özbekça". Menu: English, Özbekça, Русский.
- Uzbek text the app shows uses ö, ğ, ş, ç: its strings, the welcome note, built-in city names, the demo data, and the dates Android formats for it.
- Anyone on either old option, and phones set to Uzbek, see Özbekça after updating.

## Approaches

| | Trade-off |
|---|---|
| **Make the new alphabet the only Uzbek text (chosen)** | `values-uz` is edited directly; one copy, no script |
| Keep writing the old one and generate the new | The old alphabet stays in the project, against the request |
| Hide the menu option only | Phones set to Uzbek would still show the old alphabet |

## Decided

- The new-alphabet text moves into `values-uz`; `values-uz-rXN` and `tools/uz_new_alphabet.py` are deleted.
- Typing in the old spelling keeps working: Quick Add, category guess, city and icon search accept both.
- The user's own content (notes, tasks, habits, names, an already added welcome note) is not rewritten.

## Builder's calls (found after approval)

- Built-in city names change in every app language, so English shows "Toşkent" too. "Tashkent" and old spellings still find it.
- A saved city that exactly matches an old built-in name is shown with the new one; a stored language "uz-XN" reads as "uz".
- Weekday and month names that Android formats, and place names from the phone's geocoder, are converted when the app is in Uzbek.

## Not covered

- Android's Material date and time pickers (Qazo profile birth date and periods, task and Qazo reminder times): their built-in words come from the library.
- System screens such as permission dialogs and the share sheet, which follow the phone.
- Earlier entries in `docs/`, which record what was true then.

## Checks

- No old-alphabet spelling is left in `values-uz`; `values-uz`, `uz-rUZ` and `uz-rXN` all resolve to the new one.
- Old-spelling Quick Add and search tests still pass.
- Full tests, lint, release build, and a look at the Uzbek screens on an emulator.
