package dev.krsachin.scrub.data

import android.content.ContentValues
import android.content.Context
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.edit
import java.io.File

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var skipReview: Boolean
        get() = sp.getBoolean("skip_review", false)
        set(v) = sp.edit { putBoolean("skip_review", v) }

    var keepColorProfile: Boolean
        get() = sp.getBoolean("keep_color_profile", true)
        set(v) = sp.edit { putBoolean("keep_color_profile", v) }
}

/** Last [MAX] scrubbed images, kept in app storage so they can be re-shared from Home. */
class RecentStore(context: Context) {

    data class Entry(
        val file: File,
        val name: String,
        val tags: Int,
        val time: Long,
        val mime: String
    )

    private val dir = File(context.filesDir, "recent").apply { mkdirs() }
    private val index = File(dir, "index.tsv")

    @Synchronized
    fun list(): List<Entry> {
        if (!index.exists()) return emptyList()
        return index.readLines().mapNotNull { line ->
            val p = line.split('\t')
            if (p.size != 5) return@mapNotNull null
            Entry(File(dir, p[0]), p[1], p[2].toIntOrNull() ?: 0, p[3].toLongOrNull() ?: 0, p[4])
        }.filter { it.file.exists() }
    }

    @Synchronized
    fun add(items: List<ScrubItem>) {
        val now = System.currentTimeMillis()
        val added = items.map { item ->
            val dest = File(dir, "${now}_${item.cleaned.name}")
            item.cleaned.copyTo(dest, overwrite = true)
            Entry(dest, item.name.replace('\t', ' '), item.findings.size, now, item.mime)
        }
        val all = added + list()
        val keep = all.take(MAX)
        all.drop(MAX).forEach { it.file.delete() }
        index.writeText(keep.joinToString("\n") { "${it.file.name}\t${it.name}\t${it.tags}\t${it.time}\t${it.mime}" })
    }

    private companion object {
        const val MAX = 12
    }
}

/** Saves copies to Pictures/Scrub. Returns how many were saved. */
fun saveToGallery(context: Context, items: List<ScrubItem>): Int {
    val resolver = context.contentResolver
    var saved = 0
    for (item in items) {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, item.cleaned.name)
            put(MediaStore.Images.Media.MIME_TYPE, item.mime)
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Scrub")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: continue
        val ok = runCatching {
            resolver.openOutputStream(uri)!!
                .use { out -> item.cleaned.inputStream().use { it.copyTo(out) } }
        }.isSuccess
        if (ok) {
            resolver.update(
                uri,
                ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) },
                null,
                null
            )
            saved++
        } else {
            resolver.delete(uri, null, null)
        }
    }
    return saved
}
