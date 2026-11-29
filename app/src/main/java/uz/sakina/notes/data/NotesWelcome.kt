package uz.sakina.notes.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import uz.sakina.notes.doc.MathMode
import uz.sakina.notes.doc.WelcomeNote
import uz.sakina.notes.doc.WelcomeTexts
import uz.sakina.notes.platform.NoteMedia

/**
 * Adds the welcome note, once ever, to someone with no notes. The mark that it was dealt with is a key of its own,
 * outside the app's settings, so importing a backup doesn't bring a deleted welcome note back.
 */
@Singleton
class NotesWelcome @Inject constructor(
    private val repo: NotesRepository,
    private val store: DataStore<Preferences>,
    @ApplicationContext private val context: Context,
) {
    private val done = booleanPreferencesKey("notes_welcome_done")
    private val lock = Mutex()

    suspend fun addOnce(texts: WelcomeTexts) = lock.withLock {
        if (store.data.first()[done] == true) return@withLock
        if (!repo.hasAnyNote()) {
            val doc = WelcomeNote.build(texts, NoteMedia.welcomePhoto(context, repo.files))
            // Suggest, whatever the settings say: the note asks the reader to press Enter on an open sum.
            repo.createNote(doc, folderId = null, math = MathMode.SUGGEST)
        }
        store.edit { it[done] = true }
    }
}
