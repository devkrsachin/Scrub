package dev.krsachin.scrub.core

/** One kind of metadata found (and removed). [detail] is a short human-readable hint, e.g. `Software = "DALL-E"`. */
data class Finding(val kind: Kind, val detail: String)