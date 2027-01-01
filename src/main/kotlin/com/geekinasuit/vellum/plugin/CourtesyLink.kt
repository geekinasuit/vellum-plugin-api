package com.geekinasuit.vellum.plugin

import java.net.URI
import java.net.URISyntaxException

/**
 * A link to the source's own commercial pages that the page read carries, shown quietly beside the source's
 * content so reading it in the host doesn't take the source's revenue away. The source gives it as the page has it,
 * referral code and all; the host takes no share. The host opens it in the phone's browser, never in its own WebView
 * (which holds the user's session), so [url] may be on a host the source doesn't claim.
 *
 * @param label short text for a one-line button, one spelling, at most [MAX_LABEL_BYTES] bytes of UTF-8.
 * @param url an `https` URL (scheme in lowercase) with a host and no user info, at most [MAX_URL_BYTES] bytes.
 *
 * Not a data class (growth rule 2).
 */
class CourtesyLink(val label: String, val url: String) {
    init {
        require(label.isNotBlank()) { "a courtesy link's label must not be blank" }
        requireOneSpelling(label, "a courtesy link's label")
        // No invisible or reordering characters (bidi overrides, zero-width spaces, soft hyphens): the label is what the
        // user reads before tapping. The zero-width joiner stays, for emoji sequences.
        require(label.none { Character.getType(it) == Character.FORMAT.toInt() && it != '\u200D' }) {
            "a courtesy link's label must not contain format characters"
        }
        require(label.any { !it.isWhitespace() && it != '\u200D' }) { "a courtesy link's label must have visible text" }
        require(label.encodeToByteArray().size <= MAX_LABEL_BYTES) { "a courtesy link's label is at most $MAX_LABEL_BYTES bytes of UTF-8" }
        require(url.encodeToByteArray().size <= MAX_URL_BYTES) { "a courtesy link's url is at most $MAX_URL_BYTES bytes of UTF-8" }
        require(isOpenable(url)) { "a courtesy link is an https URL with a host and no user info" }
    }

    /** The link's host, for the content types' `toString` (which never print the referral code). */
    internal val host: String get() = URI(url).host

    override fun equals(other: Any?): Boolean = other is CourtesyLink && label == other.label && url == other.url

    override fun hashCode(): Int = listOf(label, url).hashCode()

    // The host only: the url carries the source's referral code, which logs have no use for.
    override fun toString(): String = "CourtesyLink(label=$label, host=$host)"

    companion object {
        const val MAX_LABEL_BYTES = 64
        const val MAX_URL_BYTES = 2048

        private fun isOpenable(url: String): Boolean = try {
            val uri = URI(url)
            uri.scheme == "https" && !uri.host.isNullOrEmpty() && uri.rawUserInfo == null
        } catch (e: URISyntaxException) {
            false
        }
    }
}
