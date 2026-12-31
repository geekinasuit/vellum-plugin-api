package com.geekinasuit.vellum.plugin

import java.net.URI
import java.net.URISyntaxException

/**
 * What the host should fetch for an [Address]. The host does the fetching (plain GET first, the WebView when a plain
 * read can't serve the page), with its own cookies, politeness and backoff; a source never fetches.
 *
 * @param url an `http` or `https` URL (scheme in lowercase) with a host and no user info (`user:pass@`). The host
 *   also checks the URL's host, lowercased, is on the source's descriptor.
 * @param plainReadable a plain GET returns the page's content; false sends it straight to the WebView.
 * @param webReadable the page may be loaded in the WebView when a plain read can't serve it; false for a page whose own
 *   script would fetch more than the user asked for (a list that loads its next pages by itself). Then a redirect is
 *   handed to the source as what the plain read got (so it can say the user must sign in), and anything else the plain
 *   read can't serve is unavailable. At least one of the two is true.
 * @param listPage a list the site fills in after load (a sorted or filtered list, a page of results): loaded in the
 *   WebView, the host gives it a list page's longer time to load and fill.
 * @param readyWhen what the page must show, loaded in the WebView, before the host reads it: every condition holds (at
 *   most [ReadyWhen.MAX_PER_REQUEST]). Empty: once the document has loaded. The host checks these itself; a source sends no
 *   script.
 * @param readyAfter a weaker readiness the page falls back on after a while, for a page that may never show all of
 *   [readyWhen] (a list the site fills only when scrolled into view); null: none. Only on a [listPage] with
 *   [readyWhen] conditions: elsewhere the host would give up on the page before it came due, or not wait at all. A host
 *   from before it ignores it.
 */
class Request(
    val url: String,
    val plainReadable: Boolean = true,
    val extras: Extras = Extras.NONE,
    val webReadable: Boolean = true,
    val listPage: Boolean = false,
    readyWhen: List<ReadyWhen> = emptyList(),
    val readyAfter: ReadyAfter? = null,
) {
    val readyWhen: List<ReadyWhen> = readyWhen.frozen()

    /** The constructor before [readyAfter], with its defaults, so a plugin built against it still links (growth rule 2). */
    @Deprecated("the constructor before readyAfter, kept for binary compatibility", level = DeprecationLevel.HIDDEN)
    constructor(
        url: String,
        plainReadable: Boolean = true,
        extras: Extras = Extras.NONE,
        webReadable: Boolean = true,
        listPage: Boolean = false,
        readyWhen: List<ReadyWhen> = emptyList(),
    ) : this(url, plainReadable, extras, webReadable, listPage, readyWhen, readyAfter = null)

    /** The constructor before [readyWhen], with its defaults, so a plugin built against it still links (growth rule 2). */
    @Deprecated("the constructor before readyWhen, kept for binary compatibility", level = DeprecationLevel.HIDDEN)
    constructor(
        url: String,
        plainReadable: Boolean = true,
        extras: Extras = Extras.NONE,
        webReadable: Boolean = true,
        listPage: Boolean = false,
    ) : this(url, plainReadable, extras, webReadable, listPage, readyWhen = emptyList())

    /** The constructor before [webReadable], with its defaults, so a plugin built against it still links (growth rule 2). */
    @Deprecated("the constructor before webReadable, kept for binary compatibility", level = DeprecationLevel.HIDDEN)
    constructor(url: String, plainReadable: Boolean = true, extras: Extras = Extras.NONE) :
        this(url, plainReadable, extras, webReadable = true, listPage = false)

    /** The constructor before [listPage], with its defaults, so a plugin built against it still links (growth rule 2). */
    @Deprecated("the constructor before listPage, kept for binary compatibility", level = DeprecationLevel.HIDDEN)
    constructor(url: String, plainReadable: Boolean = true, extras: Extras = Extras.NONE, webReadable: Boolean = true) :
        this(url, plainReadable, extras, webReadable, listPage = false)

    init {
        require(isWebUrl(url)) { "a request is for an http or https URL with a host and no user info" }
        require(plainReadable || webReadable) { "a request is plain-readable, web-readable or both" }
        require(this.readyWhen.size <= ReadyWhen.MAX_PER_REQUEST) { "a request has at most ${ReadyWhen.MAX_PER_REQUEST} readiness conditions" }
        require(readyAfter == null || (listPage && this.readyWhen.isNotEmpty())) {
            "a fallback readiness is for a list page with readiness conditions"
        }
    }

    override fun equals(other: Any?): Boolean =
        other is Request && url == other.url && plainReadable == other.plainReadable && extras == other.extras &&
            webReadable == other.webReadable && listPage == other.listPage && readyWhen == other.readyWhen &&
            readyAfter == other.readyAfter

    override fun hashCode(): Int = listOf(url, plainReadable, extras, webReadable, listPage, readyWhen, readyAfter).hashCode()

    override fun toString(): String =
        "Request(url=$url, plainReadable=$plainReadable, webReadable=$webReadable, listPage=$listPage, " +
            "readyWhen=$readyWhen, readyAfter=$readyAfter, extras=$extras)"
}

/** An http or https URL (scheme in lowercase) with a host and no user info: a [Request]'s, an [Address.OnSite]'s. */
internal fun isWebUrl(url: String): Boolean = try {
    val uri = URI(url)
    (uri.scheme == "http" || uri.scheme == "https") && !uri.host.isNullOrEmpty() && uri.rawUserInfo == null
} catch (e: URISyntaxException) {
    false
}

/**
 * One thing a page loaded in the WebView must show before the host reads it ([Request.readyWhen]): at least [atLeast]
 * elements matching the CSS [selector] — of those, only ones whose text, trimmed with its runs of whitespace made one
 * space, is [textIs] (case aside), when given; only ones with any text but whitespace when [hasText]. A selector the
 * WebView can't parse counts as holding, so a mistake in one costs the wait it was for, not the page. Data the host
 * checks itself, never a script.
 */
class ReadyWhen(
    val selector: String,
    val atLeast: Int = 1,
    val textIs: String? = null,
    val hasText: Boolean = false,
) {
    init {
        require(selector.isNotEmpty()) { "a readiness selector must not be empty" }
        requireOneSpelling(selector, "readiness selector")
        require(selector.encodeToByteArray().size <= MAX_SELECTOR_BYTES) { "a readiness selector is at most $MAX_SELECTOR_BYTES bytes of UTF-8" }
        require(atLeast in 1..MAX_AT_LEAST) { "atLeast must be 1..$MAX_AT_LEAST" }
        textIs?.let {
            require(it.isNotEmpty()) { "textIs must not be empty" }
            requireOneSpelling(it, "textIs")
            require(it.encodeToByteArray().size <= MAX_TEXT_BYTES) { "textIs is at most $MAX_TEXT_BYTES bytes of UTF-8" }
        }
    }

    override fun equals(other: Any?): Boolean =
        other is ReadyWhen && selector == other.selector && atLeast == other.atLeast && textIs == other.textIs &&
            hasText == other.hasText

    override fun hashCode(): Int = listOf(selector, atLeast, textIs, hasText).hashCode()

    override fun toString(): String = "ReadyWhen(selector=$selector, atLeast=$atLeast, textIs=$textIs, hasText=$hasText)"

    companion object {
        const val MAX_PER_REQUEST = 8
        const val MAX_SELECTOR_BYTES = 512
        const val MAX_TEXT_BYTES = 128
        const val MAX_AT_LEAST = 100
    }
}

/**
 * A page's fallback readiness ([Request.readyAfter]): once [afterMillis] have passed since the host first
 * checked the page, after its document finished loading, without finding [Request.readyWhen] held, the page is also ready
 * when every condition in [readyWhen] holds (empty: as soon as the time has passed). At most [MAX_AFTER_MILLIS], under the
 * host's wait for a list page.
 */
class ReadyAfter(val afterMillis: Int, readyWhen: List<ReadyWhen> = emptyList()) {
    val readyWhen: List<ReadyWhen> = readyWhen.frozen()

    init {
        require(afterMillis in 1..MAX_AFTER_MILLIS) { "afterMillis must be 1..$MAX_AFTER_MILLIS" }
        require(this.readyWhen.size <= ReadyWhen.MAX_PER_REQUEST) { "a fallback has at most ${ReadyWhen.MAX_PER_REQUEST} readiness conditions" }
    }

    override fun equals(other: Any?): Boolean = other is ReadyAfter && afterMillis == other.afterMillis && readyWhen == other.readyWhen

    override fun hashCode(): Int = listOf(afterMillis, readyWhen).hashCode()

    override fun toString(): String = "ReadyAfter(afterMillis=$afterMillis, readyWhen=$readyWhen)"

    companion object {
        const val MAX_AFTER_MILLIS = 10_000
    }
}

/**
 * A page the host fetched for a [Request], handed to [ContentSource.read].
 *
 * @param url what was asked for; [finalUrl] where it ended after redirects (a sign-in page, say).
 * @param status the HTTP status.
 * @param contentType the response's content type, if it had one.
 * @param body the response body; copied in and out, so neither side can change the other's bytes (each read of
 *   [body] is a fresh copy: read it once). Never printed.
 */
class Fetched(
    val url: String,
    val finalUrl: String,
    val status: Int,
    val contentType: String?,
    body: ByteArray,
    val extras: Extras = Extras.NONE,
) {
    private val bytes: ByteArray = body.copyOf()

    val body: ByteArray get() = bytes.copyOf()

    init {
        require(status in 100..599) { "HTTP status must be 100..599, was $status" }
    }

    override fun equals(other: Any?): Boolean =
        other is Fetched && url == other.url && finalUrl == other.finalUrl && status == other.status &&
            contentType == other.contentType && bytes.contentEquals(other.bytes) && extras == other.extras

    override fun hashCode(): Int =
        listOf(url, finalUrl, status, contentType, extras).hashCode() * 31 + bytes.contentHashCode()

    override fun toString(): String =
        "Fetched(url=$url, finalUrl=$finalUrl, status=$status, contentType=$contentType, body=${bytes.size} bytes, extras=$extras)"
}
