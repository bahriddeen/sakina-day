# Notes Welcome Note Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Someone with no notes finds one short "try it" note the first time they open Notes.

**Architecture:** A pure builder (`notes/doc`) turns translated strings and a photo attachment into a `NoteDoc`. A singleton (`NotesWelcome`) creates it at most once, remembered by its own DataStore key. The Notes folders screen asks for it when it opens.

**Tech Stack:** Kotlin, Jetpack Compose, Room, DataStore, Hilt; JUnit + Robolectric + Truth; Roborazzi.

**Spec:** `docs/superpowers/specs/2026-11-28-notes-welcome-note-design.md`. Its "The note (English)" table is the exact copy and line order.

## Global Constraints

- Work in `/Users/bahriddin/personal-projects/mindful-android-welcome`, branch `feature/notes-welcome-note`. Another session uses the main checkout: don't touch it.
- Before Gradle: `export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"`. Once: `cp ../mindful-android/local.properties .` (gitignored; don't commit).
- minSdk 26. No database version bump (a new `@Query` is fine).
- New strings go in `strings_notes.xml` under `values`, `values-uz`, `values-ru`; then run `tools/uz_new_alphabet.py`. Never edit `values-uz-rXN` by hand.
- Button names in the text stay as on screen: `Aa`, `•••`.
- Don't mention tables, scanning, file attachments, widgets, locks, cloud backup, covers, background photos, link previews, swipe to indent or nested lists.
- Stage files by name. Commit messages end with `Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>`.

## Review Focus

- Math Results is Off or Insert in settings: the note's "press Enter" step must still work, so the note sets its own mode to Suggest (Task 2).
- Notes opened twice in quick succession: exactly one welcome note (Task 2).
- App settings replaced by a backup import after the note was deleted: it stays gone (Task 2).
- A translated math name the parser can't read (for example one containing `‘`): the written answer and the offered 480 must work in all four languages (Task 1).
- The photo can't be saved: the note is added without it, no crash (Task 1 for the builder; `welcomePhoto` returns null on any failure).

---

### Task 1: The note itself (builder and four languages)

**Files:**
- Create: `app/src/main/java/uz/sakina/notes/doc/WelcomeNote.kt`
- Create: `app/src/main/java/uz/sakina/notes/ui/WelcomeTexts.kt`
- Modify: `app/src/main/res/values{,-uz,-ru}/strings_notes.xml`, regenerate `values-uz-rXN`
- Test: `app/src/test/java/uz/sakina/notes/WelcomeNoteTest.kt`

**Interfaces:**
- Produces: `data class WelcomeTexts` (all `String`, in this order): `title, intro, checklists, checkOpen, checkTick, checkAdd, style, styleHow, bold, italic, underline, strike, highlight, colour, lists, listsHow, bulleted, numbered, quote, maths, mathsHow, bread, milk, mathsEnter, media, mediaHow, mediaPhoto, tidy, tidySwipe, tidyFolders, tidyMore`
- Produces: `object WelcomeNote { fun build(t: WelcomeTexts, photo: Attachment?): NoteDoc }`
- Produces: `fun welcomeTexts(res: Resources): WelcomeTexts` (package `uz.sakina.notes.ui`)

**String keys:** reuse `notes_bold`, `notes_italic`, `notes_underline`, `notes_strike`, `notes_highlight`, `notes_math_bread`, `notes_math_milk`. Add `notes_welcome_` + `title, intro, checklists, check_open, check_tick, check_add, style, style_how, colour, lists, lists_how, bullet, numbered, quote, maths, maths_how, maths_enter, media, media_how, media_photo, tidy, tidy_swipe, tidy_folders, tidy_more`.

- [ ] **Step 1: Write the failing test**

```kotlin
@RunWith(AndroidJUnit4::class)
class WelcomeNoteTest {
    private val res get() = ApplicationProvider.getApplicationContext<Context>().resources
    private val photo = Attachment("welcome.jpg", AttachmentKind.IMAGE, width = 1080, height = 720)

    private fun check() {
        val t = welcomeTexts(res)
        val doc = WelcomeNote.build(t, photo)
        // The written answer is what Math Results computes, and stays so after a refresh.
        val written = doc.blocks.single { b -> b.spans.any { it.kind == SpanKind.MATH } }
        assertThat(written.text).isEqualTo("${t.bread} * 2 + ${t.milk} =105")
        assertThat(NoteMath.refresh(doc, MathMode.SUGGEST)).isSameInstanceAs(doc)
        val open = doc.blocks.single { it.text == "120 × 4 =" }
        assertThat(NoteMath.suggestion(doc, open.id)).isEqualTo("480")
        // Each style covers exactly its own word.
        val styled = doc.blocks.single { b -> b.spans.any { it.kind == SpanKind.BOLD } }
        assertThat(styled.spans.associate { it.kind to styled.text.substring(it.start, it.end) }).containsExactly(
            SpanKind.BOLD, t.bold, SpanKind.ITALIC, t.italic, SpanKind.UNDERLINE, t.underline,
            SpanKind.STRIKE, t.strike, SpanKind.HIGHLIGHT, t.highlight, SpanKind.COLOR, t.colour,
        )
        assertThat(styled.spans.single { it.kind == SpanKind.COLOR }.value).isEqualTo("violet")
        assertThat(doc.blocks.map { it.id }.distinct()).hasSize(doc.blocks.size)
    }

    @Test fun english() = check()
    @Test @Config(qualifiers = "uz") fun ozbekcha() = check()
    @Test @Config(qualifiers = "uz-rXN") fun ozbekca() = check()
    @Test @Config(qualifiers = "ru-rRU") fun russian() = check()

    @Test fun linesFollowTheDesign() {
        val doc = WelcomeNote.build(welcomeTexts(res), photo)
        assertThat(doc.blocks.map { it.type }).containsExactly(
            TITLE, BODY,
            BODY, HEADING, CHECK, CHECK, CHECK,
            BODY, HEADING, BODY, BODY,
            BODY, HEADING, BODY, BULLET, NUMBERED, QUOTE,
            BODY, HEADING, BODY, BODY, BODY, BODY, BODY, BODY,
            BODY, HEADING, BODY, BODY, IMAGE,
            BODY, HEADING, BULLET, BULLET, BULLET,
        ).inOrder()
        assertThat(doc.blocks.filter { it.type == CHECK }.map { it.checked }).containsExactly(true, false, false).inOrder()
        assertThat(doc.blocks.single { it.type == IMAGE }.attachment).isEqualTo(photo)
        assertThat(NoteText.summary(doc).title).isEqualTo("Welcome to Notes 👋")
    }

    @Test fun withoutThePhotoTheRestIsThere() {
        val t = welcomeTexts(res)
        val doc = WelcomeNote.build(t, null)
        assertThat(doc.attachments).isEmpty()
        assertThat(doc.blocks.map { it.text }).contains(t.mediaHow)
        assertThat(doc.blocks.map { it.text }).doesNotContain(t.mediaPhoto)
    }
}
```

(`TITLE`, `BODY`, … are imports of `uz.sakina.notes.doc.BlockType.*`.)

- [ ] **Step 2: Run it and see it fail**

Run: `./gradlew testDebugUnitTest --tests 'uz.sakina.notes.WelcomeNoteTest'`
Expected: compilation fails on `welcomeTexts` / `WelcomeNote`.

- [ ] **Step 3: Add the strings, `WelcomeTexts`, `welcomeTexts` and `WelcomeNote.build`**

- Blank separators are `BODY` blocks with empty text. Block ids count from 1.
- The styled line is the six words joined with `", "`.
- For the written sum, add the line ending in `=`, take its answer from `NoteMath.answers(doc)`, and replace it with `NoteMath.withAnswer(block, answer)`.
- `120 × 4 =` is a literal, not a string resource.
- With `photo == null`, leave out both the `mediaPhoto` line and the image block.
- Translate into Uzbek (matching the tone of the existing Notes strings) and Russian, then run `tools/uz_new_alphabet.py`.

- [ ] **Step 4: Run the new test and the language tests**

Run: `./gradlew testDebugUnitTest --tests 'uz.sakina.notes.WelcomeNoteTest' --tests 'uz.sakina.ui.RussianLanguageTest' --tests 'uz.sakina.ui.UzbekAlphabetsTest'`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 5: Commit** the files above: `feat: the Notes welcome note, in four languages`

---

### Task 2: Add it once, with the photo

**Files:**
- Create: `app/src/main/java/uz/sakina/notes/data/NotesWelcome.kt`
- Modify: `app/src/main/java/uz/sakina/notes/platform/NoteMedia.kt`
- Modify: `app/src/main/java/uz/sakina/notes/data/NotesStore.kt` (DAO), `NotesRepository.kt`
- Modify: `app/src/test/java/uz/sakina/testing/TestEnv.kt` (expose the DataStore as `val store`)
- Test: `app/src/test/java/uz/sakina/notes/NotesWelcomeTest.kt`

**Interfaces:**
- Consumes: `WelcomeNote.build`, `WelcomeTexts`, `welcomeTexts` (Task 1)
- Produces: `suspend fun NoteMedia.welcomePhoto(context: Context, files: NoteFiles): Attachment?`
- Produces: `NotesDao.noteCount(): Int` (`SELECT COUNT(*) FROM notes_note`, so Recently Deleted counts); `NotesRepository.hasAnyNote(): Boolean`
- Produces: `NotesRepository.createNote(doc, folderId, quick = false, math: MathMode? = null)`
- Produces: `@Singleton class NotesWelcome @Inject constructor(repo: NotesRepository, store: DataStore<Preferences>, @ApplicationContext context: Context) { suspend fun addOnce(texts: WelcomeTexts) }`

- [ ] **Step 1: Write the failing test**

```kotlin
@RunWith(AndroidJUnit4::class)
class NotesWelcomeTest {
    private val env = TestEnv()
    private val repo = env.notebook
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val texts = welcomeTexts(context.resources)
    private val welcome = NotesWelcome(repo, env.store, context)

    @After fun tearDown() = env.close()

    @Test fun someoneWithNoNotesGetsOneOrdinaryNote(): Unit = runBlocking {
        welcome.addOnce(texts)
        val row = repo.rows.first().single()
        assertThat(row.title).isEqualTo(texts.title)
        assertThat(row.pinned).isFalse()
        assertThat(row.folderId).isNull()
        val note = repo.note(row.id)!!
        assertThat(note.quick).isFalse()
        assertThat(note.math).isEqualTo(MathMode.SUGGEST)
        val photo = repo.docOf(note)!!.attachments.single()
        assertThat(repo.files.file(photo.id).length()).isGreaterThan(0)
        assertThat(photo.width.toFloat() / photo.height).isWithin(0.01f).of(1.5f)
    }

    @Test fun openingTwiceAtOnceAddsOne(): Unit = runBlocking {
        List(2) { async(Dispatchers.IO) { welcome.addOnce(texts) } }.awaitAll()
        assertThat(repo.rows.first()).hasSize(1)
    }

    @Test fun deletedForGoodItStaysGoneEvenAfterSettingsAreReplaced(): Unit = runBlocking {
        welcome.addOnce(texts)
        repo.deleteForever(listOf(repo.rows.first().single().id))
        env.settings.replace(AppSettings())
        NotesWelcome(repo, env.store, context).addOnce(texts)
        assertThat(repo.rows.first()).isEmpty()
    }

    @Test fun someoneWithANoteNeverGetsIt(): Unit = runBlocking {
        val mine = repo.createNote(NoteDoc.ofText("Mine"), folderId = null)
        welcome.addOnce(texts)
        assertThat(repo.rows.first().map { it.id }).containsExactly(mine)
        repo.deleteForever(listOf(mine))
        welcome.addOnce(texts)
        assertThat(repo.rows.first()).isEmpty()
    }

    @Test fun aNoteInRecentlyDeletedCounts(): Unit = runBlocking {
        repo.trash(listOf(repo.createNote(NoteDoc.ofText("Old"), folderId = null)))
        welcome.addOnce(texts)
        assertThat(repo.rows.first()).isEmpty()
    }
}
```

- [ ] **Step 2: Run it and see it fail**

Run: `./gradlew testDebugUnitTest --tests 'uz.sakina.notes.NotesWelcomeTest'`
Expected: compilation fails on `NotesWelcome` and `env.store`.

- [ ] **Step 3: Implement**

- `welcomePhoto`: on `Dispatchers.IO`, inside `runCatching`, decode `R.drawable.onboarding_mosque` with `inScaled = false`; crop to full width, height `width * 2 / 3`, top at 20% of the source height (clamped to fit), which frames the minaret and umbrellas; save as JPEG 85 under `files.newId("jpg")`; return the `Attachment` with the cropped size, or null.
- `NotesWelcome.addOnce`: under a `Mutex`; return if `booleanPreferencesKey("notes_welcome_done")` is true. If `!repo.hasAnyNote()`, create the note with `math = MathMode.SUGGEST`. Set the key in both cases, after creating.

- [ ] **Step 4: Run the Notes tests**

Run: `./gradlew testDebugUnitTest --tests 'uz.sakina.notes.*'`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 5: Commit**: `feat: add the welcome note once, with the mosque photo`

---

### Task 3: Show it, record it, check it on a device

**Files:**
- Modify: `app/src/main/java/uz/sakina/notes/ui/FoldersScreen.kt`
- Modify: `app/src/test/java/uz/sakina/OneTodayTest.kt:113` (new constructor argument)
- Modify: `app/src/test/java/uz/sakina/ui/NotesScreenshotTest.kt`
- Modify: `docs/DECISIONS.md`, `docs/licenses/onboarding-photo.txt`

**Interfaces:**
- Consumes: `NotesWelcome.addOnce`, `welcomeTexts`
- Produces: `FoldersViewModel(repo, clock, dayState, welcome: NotesWelcome)` with `fun addWelcomeNote(texts: WelcomeTexts)` (launches `addOnce` in `viewModelScope`)

- [ ] **Step 1: Wire it up**

In `FoldersScreen` (not `FoldersContent`): read `welcomeTexts(LocalContext.current.resources)` and call `vm.addWelcomeNote(texts)` from `LaunchedEffect(Unit)`. Update `OneTodayTest` to pass `NotesWelcome(env.notebook, env.store, context)`.

- [ ] **Step 2: Add a screenshot scene**

`@Test fun welcomeNote() = snap("notes_welcome")`: a `Column` on `NotesColors.Page` with 20 dp side padding that draws `WelcomeNote.build(welcomeTexts(LocalContext.current.resources), null)` using `TextBlock` (read-only, `number` from `NoteText.listNumbers`, empty callbacks) for text lines. Give the class's `h1100dp` more height for this test with a method-level `@Config(qualifiers = "w360dp-h1600dp-xxhdpi")`.

Run: `./gradlew recordRoborazziDebug --tests 'uz.sakina.ui.NotesScreenshotTest'`
Expected: `app/screenshots/notes_welcome.png` exists. Open it: nothing clipped, each style visible. Keep only the new screenshot files; restore any others that changed.

- [ ] **Step 3: Docs**

Append to `docs/DECISIONS.md`, with the next free number (also check `feature/duha-tahajjud` so the two don't collide): a welcome note is added the first time Notes is opened if there are no notes (Recently Deleted counts), once ever, in the language of that moment; it shows the setup's mosque photo, no GIF or recording; its Math Results mode is Suggest. In `onboarding-photo.txt`, add that a cropped copy is placed in the Notes welcome note.

- [ ] **Step 4: Full suite, lint, release build**

Run: `./gradlew testDebugUnitTest lintDebug assembleRelease`
Expected: BUILD SUCCESSFUL, no new lint errors.

- [ ] **Step 5: Check on the emulator** (`Medium_Phone_API_37.0`)

`adb install -r app/build/outputs/apk/release/app-release.apk`, then open `notes`. The note appears only if the app has no notes and a clean state may be needed: **ask the owner before clearing the emulator app's data**. Then try every instruction: tick a circle, Enter adds an item, Aa styles, list button, change a price, Enter on `120 × 4 =`, paperclip, tap and touch-and-hold the photo, swipe the note in the list, new folder, `•••` Find, share → Export PDF. If the app behaves differently from a sentence, fix the sentence in all languages and rerun Step 4. Delete the note, reopen Notes: it stays gone.

- [ ] **Step 6: Commit**: `feat: show the welcome note on first opening Notes`
