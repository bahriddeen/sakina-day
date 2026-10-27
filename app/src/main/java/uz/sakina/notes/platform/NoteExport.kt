package uz.sakina.notes.platform

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import java.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uz.sakina.notes.data.NoteFiles
import uz.sakina.notes.doc.BlockType
import uz.sakina.notes.doc.Markdown
import uz.sakina.notes.doc.NoteDoc
import uz.sakina.notes.doc.NoteHtml
import uz.sakina.notes.doc.NoteText

/** "Share Note" exports, like the reference app: Markdown, HTML and PDF files, and a picture of the note. */
object NoteExport {
    /**
     * Exports from earlier days go first: the app a file was shared to has read it by then, and HTML and PDF ones
     * with pictures can be megabytes each. Called on the IO dispatcher.
     */
    private fun exportDir(context: Context) = File(context.cacheDir, "exports").apply {
        mkdirs()
        val cutoff = System.currentTimeMillis() - KEEP_MS
        listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.delete() }
    }

    private const val KEEP_MS = 24 * 60 * 60 * 1000L

    /** A file name from the note's title, without characters other apps choke on. */
    fun fileName(title: String, extension: String): String {
        val base = title.replace(Regex("""[\\/:*?"<>|\n\r\t]"""), " ").trim().take(60).ifBlank { "Note" }
        return "$base.$extension"
    }

    private fun shareFile(context: Context, file: File, mime: String, title: String) {
        val uri = FileProvider.getUriForFile(context, NoteMedia.authority(context), file)
        val send = Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri).putExtra(Intent.EXTRA_SUBJECT, title)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri(title, uri)
        context.startActivity(Intent.createChooser(send, title))
    }

    /**
     * Writes the export with [write] and offers it to other apps. False when it couldn't be written: the phone is full,
     * or a long note's pictures didn't fit in memory (the HTML holds them all in one string).
     */
    private suspend fun export(context: Context, title: String, extension: String, mime: String, write: (File) -> Unit): Boolean {
        val file = withContext(Dispatchers.IO) {
            val out = File(exportDir(context), fileName(title, extension))
            try {
                out.also(write)
            } catch (e: IOException) {
                out.delete()
                null
            } catch (e: OutOfMemoryError) {
                out.delete()
                null
            }
        } ?: return false
        shareFile(context, file, mime, title)
        return true
    }

    suspend fun shareMarkdown(context: Context, doc: NoteDoc, title: String): Boolean =
        export(context, title, "md", "text/markdown") { it.writeText(Markdown.export(doc)) }

    suspend fun shareHtml(context: Context, doc: NoteDoc, title: String, files: NoteFiles): Boolean =
        export(context, title, "html", "text/html") { file ->
            val enc = Base64.getEncoder()
            val html = NoteHtml.render(doc, title) { a ->
                files.file(a.id).takeIf { it.exists() }?.let { "data:image/jpeg;base64," + enc.encodeToString(it.readBytes()) }
            }
            file.writeText(html)
        }

    suspend fun sharePdf(context: Context, doc: NoteDoc, title: String, files: NoteFiles): Boolean =
        export(context, title, "pdf", "application/pdf") { writePdf(doc, files, it) }

    suspend fun shareImage(context: Context, bitmap: Bitmap, title: String): Boolean =
        export(context, title, "png", "image/png") { file -> file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) } }

    /** A4 pages: each line in its style (headings larger, code monospaced), list markers, pictures fitted to width. */
    fun writePdf(doc: NoteDoc, files: NoteFiles, out: File) {
        val pageW = 595
        val pageH = 842
        val margin = 48f
        val width = (pageW - 2 * margin).toInt()
        val pdf = PdfDocument()
        var pageNo = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNo).create())
        var y = margin
        fun newPage() {
            pdf.finishPage(page)
            page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, ++pageNo).create())
            y = margin
        }
        val numbers = NoteText.listNumbers(doc)
        for (b in doc.blocks) {
            if (b.type == BlockType.IMAGE) {
                val f = b.attachment?.let { files.file(it.id) }?.takeIf { it.exists() } ?: continue
                val bmp = BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = 2 }) ?: continue
                val h = width * bmp.height.toFloat() / bmp.width
                if (y + h > pageH - margin) newPage()
                page.canvas.drawBitmap(bmp, null, RectF(margin, y, margin + width, y + h), Paint(Paint.FILTER_BITMAP_FLAG))
                y += h + 10
                continue
            }
            if (b.type == BlockType.DIVIDER) {
                if (y + 14 > pageH - margin) newPage()
                page.canvas.drawLine(margin, y + 6, margin + width, y + 6, Paint().apply { color = 0xFFBBBBBB.toInt(); strokeWidth = 1f })
                y += 14
                continue
            }
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (b.type == BlockType.CHECK && b.checked) 0xFF888888.toInt() else 0xFF1C1C1E.toInt()
                textSize = when (b.type) { BlockType.TITLE -> 22f; BlockType.HEADING -> 17f; BlockType.SUBHEADING -> 14.5f; BlockType.MONO -> 10.5f; else -> 12f }
                typeface = when (b.type) {
                    BlockType.TITLE, BlockType.HEADING, BlockType.SUBHEADING -> Typeface.DEFAULT_BOLD
                    BlockType.MONO -> Typeface.MONOSPACE
                    else -> Typeface.DEFAULT
                }
            }
            val indent = 18 * (if (b.type.canIndent) b.indent else 0)
            val marker = when (b.type) {
                BlockType.BULLET -> "•  "; BlockType.DASHED -> "–  "; BlockType.NUMBERED -> "${numbers[b.id]}.  "
                BlockType.CHECK -> if (b.checked) "☑  " else "☐  "; BlockType.QUOTE -> "│  "
                BlockType.AUDIO -> "🎙  "
                else -> ""
            }
            val text = marker + (if (b.type == BlockType.AUDIO) b.attachment?.name ?: "Recording" else b.text)
            val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width - indent)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(0f, 1.25f).build()
            val gapBefore = if (b.type.isHeading) 6f else 0f
            // A paragraph taller than what's left of the page goes on, line by line, onto the next pages.
            var line = 0
            y += gapBefore
            while (line < layout.lineCount) {
                if (y + (layout.getLineBottom(line) - layout.getLineTop(line)) > pageH - margin) newPage()
                val top = layout.getLineTop(line)
                var last = line
                while (last + 1 < layout.lineCount && y + (layout.getLineBottom(last + 1) - top) <= pageH - margin) last++
                val c: Canvas = page.canvas
                c.save()
                c.translate(margin + indent, y - top)
                c.clipRect(0f, top.toFloat(), (width - indent).toFloat(), layout.getLineBottom(last).toFloat())
                layout.draw(c)
                c.restore()
                y += layout.getLineBottom(last) - top
                line = last + 1
            }
            y += 4
        }
        pdf.finishPage(page)
        try {
            out.outputStream().use { pdf.writeTo(it) }
        } finally {
            pdf.close()
        }
    }
}
