package com.gympr.app.ui.components

/**
 * What a gym's check-in QR code contains. The gym's owner shows it (Gyms ->
 * Manage); members scan it from Home. The prefix means a random QR code from
 * somewhere else is recognised and refused instead of being treated as a gym id.
 *
 * The code is the same every day, so it proves you are standing near the code,
 * not that the code is fresh. The backend still requires an active membership.
 */
object GymQr {
    private const val PREFIX = "gympr://checkin/"

    fun encode(gymId: String): String = PREFIX + gymId

    /** The gym id inside a scanned code, or null if it isn't a gympr gym QR. */
    fun decode(raw: String?): String? {
        val text = raw?.trim() ?: return null
        if (!text.startsWith(PREFIX)) return null
        return text.removePrefix(PREFIX).takeIf { it.isNotBlank() && !it.contains('/') }
    }
}
