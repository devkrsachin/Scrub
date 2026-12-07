package dev.krsachin.scrub.core

enum class ImageFormat(val ext: String, val mime: String) {
    JPEG("jpg", "image/jpeg"),
    PNG("png", "image/png"),
    WEBP("webp", "image/webp"),
}

class StripResult(val bytes: ByteArray, val format: ImageFormat, val findings: List<Finding>)