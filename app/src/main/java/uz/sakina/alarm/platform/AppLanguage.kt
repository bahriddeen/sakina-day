package uz.sakina.alarm.platform

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import java.util.Locale

/**
 * The language picked for the app. Android applies it to the app's own screens, but not to a service or a receiver on
 * older phones, and not before the first unlock, so ringing keeps it in its copy and asks for it by name.
 */
object AppLanguage {
    /** Its tag; "" when the app follows the phone; null when it can't be known from here (no screen has been open). */
    fun current(context: Context): String? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return context.getSystemService(LocaleManager::class.java)?.applicationLocales?.toLanguageTags()
        }
        return AppCompatDelegate.getApplicationLocales().toLanguageTags().ifEmpty { null }
    }

    /** [context] speaking [language]; itself when that is "". */
    fun of(context: Context, language: String): Context {
        val tag = language.substringBefore(',')
        if (tag.isEmpty()) return context
        val config = Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag(tag)) }
        return context.createConfigurationContext(config)
    }
}
