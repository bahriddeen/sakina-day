package so.mindful.notes.ui

import kotlinx.serialization.Serializable

/** The Folders screen, the Notes mini-app's home. */
@Serializable data object NotesRoute

/** A note list; [scope] is a [so.mindful.notes.NoteScope] name, [folderId] set for a folder. */
@Serializable data class NoteListRoute(val scope: String, val folderId: Long? = null)

@Serializable data object NotesSettingsRoute

@Serializable data object MathGuideRoute

/** Text shared from another app, to be added to a note. */
@Serializable data class AddToNoteRoute(val text: String)
