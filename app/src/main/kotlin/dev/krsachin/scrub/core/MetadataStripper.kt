package dev.krsachin.scrub.core

import java.io.ByteArrayOutputStream

/**
 * Lossless metadata stripper. Only the container is rewritten — compressed pixel data is copied
 * byte-for-byte, so there is no re-compression and no quality loss.
 *
 * Pure Kotlin/JVM, no Android dependencies.
 */
object MetadataStripper {

    private val PNG_SIG = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
    private val PROMPT_KEYS = setOf(
        "parameters", "prompt", "workflow", "negative_prompt", "dream", "sd-metadata",
        "invokeai_metadata", "generation_data", "description",
    )

    fun detect(b: ByteArray): ImageFormat? = when {
        b.size > 3 && u8(b, 0) == 0xFF && u8(b, 1) == 0xD8 -> ImageFormat.JPEG
        b.size > 8 && b.copyOfRange(0, 8).contentEquals(PNG_SIG) -> ImageFormat.PNG
        b.size > 12 && ascii(b, 0, 4) == "RIFF" && ascii(b, 8, 4) == "WEBP" -> ImageFormat.WEBP
        else -> null
    }

    /** Returns null for formats it can't handle losslessly (HEIC, AVIF, GIF…). Throws on corrupt input. */
    fun strip(input: ByteArray, options: StripOptions = StripOptions()): StripResult? = when (detect(input)) {
        ImageFormat.JPEG -> stripJpeg(input, options)
        ImageFormat.PNG -> stripPng(input, options)
        ImageFormat.WEBP -> stripWebp(input, options)
        null -> null
    }

    // ------------------------------------------------------------------ JPEG

    private fun stripJpeg(b: ByteArray, opt: StripOptions): StripResult {
        val out = ByteArrayOutputStream(b.size)
        val found = Findings()
        out.write(b, 0, 2) // SOI
        var i = 2
        while (i + 1 < b.size) {
            require(u8(b, i) == 0xFF) { "Bad JPEG marker at $i" }
            while (i + 1 < b.size && u8(b, i + 1) == 0xFF) i++ // fill bytes
            val m = u8(b, i + 1)
            if (m == 0xD9) { out.write(b, i, 2); break } // EOI
            if (m in 0xD0..0xD7 || m == 0x01) { out.write(b, i, 2); i += 2; continue }

            val len = u16be(b, i + 2)
            val segEnd = i + 2 + len
            require(len >= 2 && segEnd <= b.size) { "Truncated JPEG segment at $i" }
            val payload = i + 4

            if (m == 0xDA) {
                // Start of scan: copy image data verbatim up to the first EOI, drop anything after it.
                val eoi = findEoi(b, segEnd)
                val end = if (eoi >= 0) eoi + 2 else b.size
                out.write(b, i, end - i)
                if (end < b.size) found.add(Kind.TRAILER, b.size - end)
                break
            }

            val isIcc = m == 0xE2 && startsWith(b, payload, "ICC_PROFILE\u0000")
            val keep = when {
                m == 0xE0 -> true                                 // JFIF
                isIcc -> opt.keepColorProfile
                m == 0xEE -> startsWith(b, payload, "Adobe")      // colour-transform flag
                m in 0xE1..0xEF || m == 0xFE -> false             // other APPn + COM
                else -> true                                      // DQT, DHT, SOFn, DRI…
            }
            if (keep) {
                out.write(b, i, segEnd - i)
            } else {
                val size = segEnd - payload
                when {
                    isIcc -> found.add(Kind.COLOR_PROFILE, size)
                    m == 0xE1 && startsWith(b, payload, "Exif") ->
                        found.add(Kind.EXIF, size, exifSoftware(b, payload, segEnd)?.let { "Software = \"$it\"" })
                    m == 0xE1 && startsWith(b, payload, "http://ns.adobe.com/x") ->
                        found.add(Kind.XMP, size, xmpHint(b, payload, segEnd))
                    m == 0xEB -> found.add(Kind.C2PA, size)
                    m == 0xED -> found.add(Kind.IPTC, size)
                    m == 0xFE -> found.add(Kind.COMMENT, size, preview(b, payload, segEnd))
                    else -> found.add(Kind.OTHER, size)
                }
            }
            i = segEnd
        }
        return StripResult(out.toByteArray(), ImageFormat.JPEG, found.build())
    }

    private fun findEoi(b: ByteArray, from: Int): Int {
        var j = from
        while (j + 1 < b.size) {
            if (u8(b, j) == 0xFF && u8(b, j + 1) == 0xD9) return j
            j++
        }
        return -1
    }

    /** Reads IFD0 tag 0x0131 (Software) from a TIFF block — e.g. "DALL·E", "Midjourney". */
    private fun exifSoftware(b: ByteArray, start: Int, end: Int): String? = runCatching {
        val tiff = if (startsWith(b, start, "Exif\u0000")) start + 6 else start
        val le = when (ascii(b, tiff, 2)) { "II" -> true; "MM" -> false; else -> return null }
        fun u16(p: Int) = if (le) u8(b, p) or (u8(b, p + 1) shl 8) else u16be(b, p)
        fun u32(p: Int) = (if (le) u32le(b, p) else u32be(b, p)).toInt()
        val ifd = tiff + u32(tiff + 4)
        val count = u16(ifd)
        for (e in 0 until count) {
            val p = ifd + 2 + e * 12
            if (p + 12 > end) break
            if (u16(p) == 0x0131 && u16(p + 2) == 2) {
                val n = u32(p + 4)
                val at = if (n <= 4) p + 8 else tiff + u32(p + 8)
                if (n <= 0 || at < 0 || at + n > end) return null
                return String(b, at, n, Charsets.UTF_8).trim('\u0000', ' ').take(40).ifEmpty { null }
            }
        }
        null
    }.getOrNull()

    // ------------------------------------------------------------------ PNG

    private fun stripPng(b: ByteArray, opt: StripOptions): StripResult {
        val out = ByteArrayOutputStream(b.size)
        val found = Findings()
        out.write(b, 0, 8)
        var i = 8
        while (i + 12 <= b.size) {
            val len = u32be(b, i)
            val type = ascii(b, i + 4, 4)
            val end = i.toLong() + 12 + len
            require(end <= b.size) { "Truncated PNG chunk $type" }
            val data = i + 8
            val dataEnd = data + len.toInt()
            val drop = when (type) {
                "caBX" -> { found.add(Kind.C2PA, len.toInt()); true }
                "eXIf" -> { found.add(Kind.EXIF, len.toInt(), exifSoftware(b, data, dataEnd)?.let { "Software = \"$it\"" }); true }
                "tIME" -> { found.add(Kind.TIMESTAMP, len.toInt(), ""); true }
                "iCCP" -> if (opt.keepColorProfile) false else { found.add(Kind.COLOR_PROFILE, len.toInt()); true }
                "tEXt", "zTXt", "iTXt" -> { addPngText(found, type, b, data, dataEnd); true }
                else -> false
            }
            if (!drop) out.write(b, i, (end - i).toInt())
            i = end.toInt()
            if (type == "IEND") break
        }
        return StripResult(out.toByteArray(), ImageFormat.PNG, found.build())
    }

    private fun addPngText(found: Findings, type: String, b: ByteArray, data: Int, end: Int) {
        var k = data
        while (k < minOf(end, data + 80) && b[k] != 0.toByte()) k++
        val key = String(b, data, k - data, Charsets.ISO_8859_1)
        val size = end - data
        when {
            key == "XML:com.adobe.xmp" -> found.add(Kind.XMP, size, xmpHint(b, data, end))
            key.lowercase() in PROMPT_KEYS -> {
                val value = if (type == "tEXt") preview(b, k + 1, end) else null
                found.add(Kind.PROMPT, size, value?.let { "$key: $it" } ?: key)
            }
            else -> found.add(Kind.TEXT, size, key)
        }
    }

    // ------------------------------------------------------------------ WebP

    private fun stripWebp(b: ByteArray, opt: StripOptions): StripResult {
        val body = ByteArrayOutputStream(b.size)
        val found = Findings()
        val riffEnd = minOf(b.size.toLong(), 8 + u32le(b, 4)).toInt()
        var vp8xFlags = -1
        var clear = 0
        var i = 12
        while (i + 8 <= riffEnd) {
            val type = ascii(b, i, 4)
            val size = u32le(b, i + 4)
            val end = minOf(i.toLong() + 8 + size + (size and 1), b.size.toLong()).toInt()
            val drop = when (type) {
                "C2PA" -> { found.add(Kind.C2PA, size.toInt()); true }
                "XMP " -> { clear = clear or 0x04; found.add(Kind.XMP, size.toInt(), xmpHint(b, i + 8, end)); true }
                "EXIF" -> { clear = clear or 0x08; found.add(Kind.EXIF, size.toInt(), exifSoftware(b, i + 8, end)?.let { "Software = \"$it\"" }); true }
                "ICCP" -> if (opt.keepColorProfile) false else { clear = clear or 0x20; found.add(Kind.COLOR_PROFILE, size.toInt()); true }
                else -> false
            }
            if (!drop) {
                if (type == "VP8X") vp8xFlags = body.size() + 8
                body.write(b, i, end - i)
            }
            i = end
        }
        val chunks = body.toByteArray()
        if (vp8xFlags >= 0) chunks[vp8xFlags] = (chunks[vp8xFlags].toInt() and clear.inv()).toByte()
        val out = ByteArrayOutputStream(chunks.size + 12)
        out.write("RIFF".toByteArray(Charsets.US_ASCII))
        out.write(le32(chunks.size + 4))
        out.write("WEBP".toByteArray(Charsets.US_ASCII))
        out.write(chunks)
        return StripResult(out.toByteArray(), ImageFormat.WEBP, found.build())
    }

    // ------------------------------------------------------------------ findings

    /** Merges repeated segments of the same kind (e.g. a C2PA manifest split over several APP11s). */
    private class Findings {
        private class Acc(var bytes: Long, var detail: String?)
        private val map = LinkedHashMap<Kind, Acc>()

        fun add(kind: Kind, bytes: Int, detail: String? = null) {
            val acc = map.getOrPut(kind) { Acc(0, null) }
            acc.bytes += bytes
            if (acc.detail == null && detail != null) acc.detail = detail
        }

        fun build() = map.map { (kind, acc) -> Finding(kind, acc.detail?.takeIf { it.isNotEmpty() } ?: sizeLabel(acc.bytes)) }
    }

    private fun xmpHint(b: ByteArray, from: Int, to: Int): String? {
        val text = String(b, from, (to - from).coerceAtMost(64 * 1024), Charsets.ISO_8859_1)
        return when {
            "compositeWithTrainedAlgorithmicMedia" in text -> "Source: composite with AI"
            "trainedAlgorithmicMedia" in text -> "Source: trainedAlgorithmicMedia"
            "algorithmicMedia" in text -> "Source: algorithmicMedia"
            else -> null
        }
    }

    private fun preview(b: ByteArray, from: Int, to: Int): String? {
        if (from >= to) return null
        val s = String(b, from, (to - from).coerceAtMost(200), Charsets.UTF_8)
            .replace(Regex("\\s+"), " ").trim()
        return if (s.isEmpty()) null else if (s.length > 32) "\"${s.take(32)}…\"" else "\"$s\""
    }

    private fun sizeLabel(bytes: Long) = when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> "${bytes / 1024} KB"
        else -> "%.1f MB".format(bytes / 1048576.0)
    }

    // ------------------------------------------------------------------ byte helpers

    private fun u8(b: ByteArray, i: Int) = b[i].toInt() and 0xFF
    private fun u16be(b: ByteArray, i: Int) = (u8(b, i) shl 8) or u8(b, i + 1)
    private fun u32be(b: ByteArray, i: Int): Long =
        (u8(b, i).toLong() shl 24) or (u8(b, i + 1).toLong() shl 16) or (u8(b, i + 2).toLong() shl 8) or u8(b, i + 3).toLong()
    private fun u32le(b: ByteArray, i: Int): Long =
        u8(b, i).toLong() or (u8(b, i + 1).toLong() shl 8) or (u8(b, i + 2).toLong() shl 16) or (u8(b, i + 3).toLong() shl 24)
    private fun le32(v: Int) = byteArrayOf(v.toByte(), (v shr 8).toByte(), (v shr 16).toByte(), (v shr 24).toByte())
    private fun ascii(b: ByteArray, i: Int, n: Int) = String(b, i, n, Charsets.ISO_8859_1)
    private fun startsWith(b: ByteArray, i: Int, s: String) = i + s.length <= b.size && ascii(b, i, s.length) == s
}