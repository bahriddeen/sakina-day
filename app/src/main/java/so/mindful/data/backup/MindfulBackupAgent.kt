package so.mindful.data.backup

import android.app.backup.BackupAgent
import android.app.backup.BackupDataInput
import android.app.backup.BackupDataOutput
import android.app.backup.FullBackupDataOutput
import android.os.ParcelFileDescriptor

/** Auto Backup (full backup) with one addition: remember when the last backup ran, for the Settings card. */
class MindfulBackupAgent : BackupAgent() {
    override fun onFullBackup(data: FullBackupDataOutput) {
        super.onFullBackup(data)
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putLong(KEY_LAST, System.currentTimeMillis()).apply()
    }

    // Key/value backup is not used; Auto Backup handles everything through onFullBackup.
    override fun onBackup(oldState: ParcelFileDescriptor?, data: BackupDataOutput?, newState: ParcelFileDescriptor?) = Unit
    override fun onRestore(data: BackupDataInput?, appVersionCode: Int, newState: ParcelFileDescriptor?) = Unit

    companion object {
        const val PREFS = "backup_meta"
        const val KEY_LAST = "last_backup_ms"
    }
}
