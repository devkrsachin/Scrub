package dev.krsachin.scrub.core

/** Type of metadata block that was found (and removed). [title] is shown in the review list. */
enum class Kind(val title: String) {
    C2PA("C2PA Content Credentials"),
    XMP("XMP metadata"),
    EXIF("EXIF data"),
    IPTC("IPTC / Photoshop"),
    PROMPT("Prompt text"),
    TEXT("Text metadata"),
    COMMENT("Comment"),
    TIMESTAMP("Timestamp"),
    COLOR_PROFILE("Colour profile"),
    TRAILER("Trailing data"),
    OTHER("Other metadata"),
}