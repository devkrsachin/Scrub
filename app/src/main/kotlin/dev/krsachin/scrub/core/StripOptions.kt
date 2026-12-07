package dev.krsachin.scrub.core

data class StripOptions(
    /** Keep the ICC colour profile. Dropping it can shift colours on wide-gamut images. */
    val keepColorProfile: Boolean = true,
)