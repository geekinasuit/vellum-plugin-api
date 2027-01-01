package com.geekinasuit.vellum.plugin

/**
 * Which piece of content is meant, as data: what a URL resolves to ([ContentSource.addressOf]) and what a fetch is
 * built from ([ContentSource.requestFor]). The host compares addresses; it never parses the refs inside them. The one
 * URL it reads is an [OnSite]'s, to open that page on the website.
 *
 * The current set, with a work's table of contents and lists of works. Every browsing page is a
 * [WorksListAt]: an author's, a tag's, a category's list, and a series too, whose items are its chapters as the source's
 * own works, each keeping its id, place and parts. A series needs no kind of its own.
 *
 * Grows (growth rule 1): branch on it with an `else` and a defined fallback, never an exhaustive `when` (for a source,
 * a kind it doesn't know is one it can't serve: return [ReadResult.Unrecognized], or request its [Home]). Its kinds are
 * identities, so they stay data classes: new information is a new kind, never a new field on an old one.
 */
sealed interface Address {
    /** The source's front page. */
    data object Home : Address

    /** A work as a whole (its details page). */
    data class WorkAt(val work: WorkId) : Address

    /** One part of a work. */
    data class PartAt(val work: WorkId, val part: PartRef) : Address

    /**
     * One page of a work's table of contents ([TocPage]): its first when [cursor] is null, else the page a [TocPage.next]
     * named. Asked for only of a source whose [Capabilities.toc] says it has one, and only as the user pages.
     */
    data class TocAt(val work: WorkId, val cursor: String? = null) : Address {
        init {
            cursor?.let { requireCursor(it) }
        }
    }

    /**
     * One page of a list of works ([WorksList]): [ref] is the source's name for the list, opaque to the host; [cursor]
     * as in [TocAt].
     */
    data class WorksListAt(val ref: String, val cursor: String? = null) : Address {
        init {
            require(ref.isNotBlank()) { "a works list's ref must not be blank" }
            requireOneSpelling(ref, "works list ref")
            require(ref.encodeToByteArray().size <= MAX_CURSOR_BYTES) { "a works list's ref must be at most $MAX_CURSOR_BYTES bytes" }
            cursor?.let { requireCursor(it) }
        }
    }

    /**
     * A page of the source's own site that the host doesn't read but opens on the website, on the user's press:
     * a link to a page the source has no list for, a section's full list on the site ([WorksList.more]). The host opens
     * it only on a host the source claims, and shows a link to any other as text. It never asks the source for it: no
     * [ContentSource.requestFor] or [ContentSource.read] with one, and an [ContentSource.addressOf] answering one is
     * taken as no answer.
     *
     * @param url an http or https URL (scheme in lowercase) with a host and no user info, at most [CourtesyLink.MAX_URL_BYTES]
     *   bytes of UTF-8.
     */
    data class OnSite(val url: String) : Address {
        init {
            require(url.encodeToByteArray().size <= CourtesyLink.MAX_URL_BYTES) {
                "a site page's url is at most ${CourtesyLink.MAX_URL_BYTES} bytes of UTF-8"
            }
            require(isWebUrl(url)) { "a site page is an http or https URL with a host and no user info" }
        }

        // The host only, as a courtesy link's: the path and query may carry what logs have no use for.
        override fun toString(): String = "OnSite(host=${java.net.URI(url).host})"
    }

    companion object {
        /** Bytes of UTF-8 a cursor (or a works list's ref) may have. */
        const val MAX_CURSOR_BYTES = 512

        private fun requireCursor(cursor: String) {
            require(cursor.isNotBlank()) { "a cursor, when given, must not be blank" }
            requireOneSpelling(cursor, "cursor")
            require(cursor.encodeToByteArray().size <= MAX_CURSOR_BYTES) { "a cursor must be at most $MAX_CURSOR_BYTES bytes" }
        }
    }
}
