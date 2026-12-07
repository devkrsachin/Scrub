package dev.krsachin.scrub.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.exifinterface.media.ExifInterface
import dev.krsachin.scrub.core.Finding
import dev.krsachin.scrub.core.Kind
import dev.krsachin.scrub.core.MetadataStripper
import dev.krsachin.scrub.core.StripOptions
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.ByteBuffer

/** A source image after scrubbing. [cleaned] is already written to the cache, ready to share. */
data class ScrubItem(
    val name: String,
    val originalSize: Long,
    val cleaned: File,
    val mime: String,
    val findings: List<Finding>,
    /** True when pixels were copied untouched; false when the image had to be re-encoded. */
    val lossless: Boolean,
)

class Scrubber(private val context: Context) {

    private val root = File(context.cacheDir, "scrub")

    /** Fresh output folder per run; previous runs are deleted. */
    fun newRunDir(): File {
        root.listFiles()?.forEach { it.deleteRecursively() }
        return File(root, System.nanoTime().toString()).apply { mkdirs() }
    }

    fun scrub(uri: Uri, index: Int, keepColorProfile: Boolean, dir: File): ScrubItem {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Can't open $uri")
        val name = displayName(uri) ?: "image_${index + 1}"
        val base = name.substringBeforeLast('.')
            .replace(Regex("[^\\p{L}\\p{N} ._-]"), "_")
            .take(60)
            .ifBlank { "image_${index + 1}" }

        // Fast path: lossless container surgery for JPEG / PNG / WebP.
        MetadataStripper.strip(bytes, StripOptions(keepColorProfile))?.let { r ->
            val out = unique(dir, base, r.format.ext).apply { writeBytes(r.bytes) }
            if (keepColorProfile) restoreOrientation(bytes, out)
            return ScrubItem(
                name,
                bytes.size.toLong(),
                out,
                r.format.mime,
                r.findings,
                lossless = true
            )
        }

        // Fallback (HEIC, AVIF, GIF first frame…): decode + re-encode. Output carries no metadata.
        val bitmap =
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(bytes))) { d, _, _ ->
                d.allocator =
                    ImageDecoder.ALLOCATOR_SOFTWARE // orientation is applied by the decoder
            }
        val png = bitmap.hasAlpha()
        val out = unique(dir, base, if (png) "png" else "jpg")
        out.outputStream().use {
            bitmap.compress(
                if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG,
                95,
                it
            )
        }
        bitmap.recycle()
        return ScrubItem(
            name = name,
            originalSize = bytes.size.toLong(),
            cleaned = out,
            mime = if (png) "image/png" else "image/jpeg",
            findings = listOf(Finding(Kind.OTHER, "All metadata (image re-saved)")),
            lossless = false,
        )
    }

    /** EXIF is removed wholesale, so put back only the rotation flag when the photo needs it. */
    private fun restoreOrientation(original: ByteArray, out: File) {
        val o = runCatching {
            ExifInterface(ByteArrayInputStream(original))
                .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        if (o == ExifInterface.ORIENTATION_NORMAL || o == ExifInterface.ORIENTATION_UNDEFINED) return
        runCatching {
            ExifInterface(out).apply {
                setAttribute(ExifInterface.TAG_ORIENTATION, o.toString())
                saveAttributes()
            }
        }.onFailure { Log.w(TAG, "Couldn't restore orientation", it) }
    }

    private fun displayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
    }.getOrNull()

    private fun unique(dir: File, base: String, ext: String): File {
        var f = File(dir, "$base.$ext")
        var n = 2
        while (f.exists()) f = File(dir, "${base}_${n++}.$ext")
        return f
    }

    private companion object {
        const val TAG = "Scrubber"
    }
}
