package uz.sakina.data.backup

import android.content.res.XmlResourceParser
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import uz.sakina.R

/** What Android's Auto Backup takes from the app: the rules are the only record of it. */
@RunWith(AndroidJUnit4::class)
class AutoBackupRulesTest {
    private val resources = ApplicationProvider.getApplicationContext<android.content.Context>().resources

    /** "domain:path" [tag]s ("include" or "exclude") by section ("cloud-backup", "device-transfer" or "full-backup-content"). */
    private fun rules(id: Int, tag: String): Map<String, Set<String>> {
        val parser = resources.getXml(id)
        val found = mutableMapOf<String, MutableSet<String>>()
        var section = ""
        while (parser.next() != XmlResourceParser.END_DOCUMENT) {
            if (parser.eventType != XmlResourceParser.START_TAG) continue
            when (parser.name) {
                "include", "exclude" -> if (parser.name == tag) found.getOrPut(section) { mutableSetOf() } +=
                    "${parser.getAttributeValue(null, "domain")}:${parser.getAttributeValue(null, "path")}"
                else -> section = parser.name
            }
        }
        return found
    }

    private fun includes(id: Int) = rules(id, "include")

    private val data = setOf("database:.", "file:datastore/", "sharedpref:.")

    @Test fun aPhoneToPhoneTransferBringsNotesPicturesAndRecordings() {
        val rules = includes(R.xml.data_extraction_rules)
        assertThat(rules.getValue("device-transfer")).containsExactlyElementsIn(data + "file:notes/")
        // Google's cloud backup holds 25 MB per app and skips the whole app above that, so attachments stay out of it.
        assertThat(rules.getValue("cloud-backup")).containsExactlyElementsIn(data)
    }

    @Test fun android11AndOlderBackUpTheDataAlone() {
        // That format has no separate phone-to-phone section to put the attachments in.
        assertThat(includes(R.xml.backup_rules).getValue("full-backup-content")).containsExactlyElementsIn(data)
    }

    @Test fun aNewPhoneDoesntTakeTheOldOnesPerPhoneState() {
        // "Already asked for notifications and battery", "widget previews already published", "last backup ran at":
        // true of the old phone only. Restored, the new phone would never ask for the permissions reminders need.
        val local = setOf("sharedpref:first_run.xml", "sharedpref:widgets.xml", "sharedpref:backup_meta.xml")
        val modern = rules(R.xml.data_extraction_rules, "exclude")
        assertThat(modern["cloud-backup"].orEmpty()).containsExactlyElementsIn(local)
        assertThat(modern["device-transfer"].orEmpty()).containsExactlyElementsIn(local)
        assertThat(rules(R.xml.backup_rules, "exclude")["full-backup-content"].orEmpty()).containsExactlyElementsIn(local)
    }
}
