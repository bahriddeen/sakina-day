package uz.sakina.notes.platform

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uz.sakina.R
import uz.sakina.notes.data.NoteFiles
import uz.sakina.notes.doc.Attachment
import uz.sakina.notes.doc.AttachmentKind

/** Pictures and recordings for notes: import, record, play and share. */
object NoteMedia {
    private const val MAX_SIDE = 2048

    fun authority(context: Context) = "${context.packageName}.notes.files"

    /** A file Uri the camera app can write a photo to. */
    fun cameraTarget(context: Context): Uri {
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        val file = File(dir, "shot.jpg").apply { delete() }
        return FileProvider.getUriForFile(context, authority(context), file)
    }

    /**
     * Copies a picture into the notes folder as a JPEG at most 2048 px on its long side, upright (camera rotation
     * applied). Null when it can't be read.
     */
    suspend fun importImage(context: Context, uri: Uri, files: NoteFiles): Attachment? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0) return@runCatching null
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2
            val raw = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
                ?: return@runCatching null
            val rotation = resolver.openInputStream(uri)?.use { s ->
                when (ExifInterface(s).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
            val scale = minOf(1f, MAX_SIDE.toFloat() / maxOf(raw.width, raw.height))
            val m = Matrix().apply { postScale(scale, scale); postRotate(rotation) }
            val bmp = if (scale < 1f || rotation != 0f) Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true) else raw
            val id = files.newId("jpg")
            files.dir.mkdirs()
            files.file(id).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            Attachment(id, AttachmentKind.IMAGE, width = bmp.width, height = bmp.height)
        }.getOrNull()
    }

    /**
     * The welcome note's picture: a wide 3:2 strip of the first-run mosque photo, around the minaret and the
     * umbrellas, saved as an ordinary attachment. Null when it can't be saved.
     */
    suspend fun welcomePhoto(context: Context, files: NoteFiles): Attachment? = withContext(Dispatchers.IO) {
        runCatching {
            val options = BitmapFactory.Options().apply { inScaled = false }
            val full = BitmapFactory.decodeResource(context.resources, R.drawable.onboarding_mosque, options)
            val height = minOf(full.height, full.width * 2 / 3)
            val top = minOf(full.height / 5, full.height - height)
            val strip = Bitmap.createBitmap(full, 0, top, full.width, height)
            val id = files.newId("jpg")
            files.dir.mkdirs()
            files.file(id).outputStream().use { check(strip.compress(Bitmap.CompressFormat.JPEG, 85, it)) }
            Attachment(id, AttachmentKind.IMAGE, width = strip.width, height = strip.height)
        }.getOrNull()
    }

    /** Shares an attachment file with another app. */
    fun share(context: Context, file: File, kind: AttachmentKind, title: String?) {
        val uri = FileProvider.getUriForFile(context, authority(context), file)
        val send = Intent(Intent.ACTION_SEND)
            .setType(if (kind == AttachmentKind.IMAGE) "image/jpeg" else "audio/mp4")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri(title, uri)
        context.startActivity(Intent.createChooser(send, title))
    }
}

/** A voice note being recorded (AAC in an .m4a file); pause and resume like the reference app. */
class NoteRecorder(private val context: Context, private val files: NoteFiles) {
    private var recorder: MediaRecorder? = null
    var id: String? = null
        private set
    private var startedAt = 0L
    private var pausedAt = 0L
    private var pausedFor = 0L
    var paused = false
        private set

    fun start(): Boolean = runCatching {
        val newId = files.newId("m4a")
        files.dir.mkdirs()
        val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else @Suppress("DEPRECATION") MediaRecorder()
        r.setAudioSource(MediaRecorder.AudioSource.MIC)
        r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        r.setAudioSamplingRate(44_100)
        r.setAudioEncodingBitRate(96_000)
        r.setAudioChannels(1)
        r.setOutputFile(files.file(newId).path)
        r.prepare()
        r.start()
        recorder = r
        id = newId
        startedAt = System.currentTimeMillis()
        true
    }.getOrElse { release(); false }

    fun pause() {
        if (paused) return
        runCatching { recorder?.pause() }
        paused = true
        pausedAt = System.currentTimeMillis()
    }

    fun resume() {
        if (!paused) return
        runCatching { recorder?.resume() }
        paused = false
        pausedFor += System.currentTimeMillis() - pausedAt
    }

    fun elapsedMs(): Long {
        if (startedAt == 0L) return 0
        val end = if (paused) pausedAt else System.currentTimeMillis()
        return end - startedAt - pausedFor
    }

    /** 0..1 loudness since the last call, for the level bars. */
    fun level(): Float = runCatching { (recorder?.maxAmplitude ?: 0) / 32767f }.getOrDefault(0f).coerceIn(0f, 1f)

    /** Stops and returns the recording, or null when it failed or was too short to keep. */
    fun finish(name: String): Attachment? {
        val duration = elapsedMs()
        val ok = runCatching { recorder?.stop() }.isSuccess
        release()
        val fileId = id ?: return null
        if (!ok || duration < 500) { files.delete(listOf(fileId)); return null }
        return Attachment(fileId, AttachmentKind.AUDIO, name = name, durationMs = duration)
    }

    fun cancel() {
        runCatching { recorder?.stop() }
        release()
        id?.let { files.delete(listOf(it)) }
        id = null
    }

    private fun release() {
        runCatching { recorder?.release() }
        recorder = null
    }
}

/** Plays one recording at a time. */
class NotePlayer {
    private var player: MediaPlayer? = null
    var playingId: String? = null
        private set

    fun toggle(file: File, id: String, onEnd: () -> Unit) {
        if (playingId == id && player?.isPlaying == true) { player?.pause(); return }
        if (playingId == id && player != null) { player?.start(); return }
        stop()
        player = runCatching {
            MediaPlayer().apply {
                setDataSource(file.path)
                setOnCompletionListener { stop(); onEnd() }
                prepare()
                start()
            }
        }.getOrNull()
        playingId = if (player != null) id else null
    }

    val isPlaying: Boolean get() = runCatching { player?.isPlaying == true }.getOrDefault(false)
    val positionMs: Long get() = runCatching { player?.currentPosition?.toLong() ?: 0L }.getOrDefault(0L)

    fun seekTo(ms: Long) { runCatching { player?.seekTo(ms.toInt()) } }

    fun stop() {
        runCatching { player?.release() }
        player = null
        playingId = null
    }
}
