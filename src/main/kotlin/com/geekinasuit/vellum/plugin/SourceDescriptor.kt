package com.geekinasuit.vellum.plugin

/**
 * What a source says about itself: the contract's part of the descriptor. Delivery form and host policy are not here:
 * the host derives them, so a plugin can't change them by updating itself. The one exception is a limit the source's
 * terms set on what the host fetches ([loadsAhead]): it can only make the host fetch less.
 *
 * Not a data class: [hosts] is copied in, so a caller can't change the checked set afterwards.
 *
 * @param id the source's id. A plugin's is [SourceIds.hashed] of its package name and [sourceName]; the host checks
 *   that. Built-ins keep readable ids.
 * @param displayName what the library calls the source.
 * @param hosts the hosts the source may name in URLs: DNS names, lowercase, at least two labels, no scheme, port, IP
 *   address or trailing dot. Which of them the host will actually fetch from is the host's policy.
 * @param sourceName the optional source name that went into [id], for a plugin with several sources.
 * @param loadsAhead whether the host may fetch a work's next part before the user reaches the end of the part they are
 *   in (one part ahead, at reading pace). False for a source whose terms allow only the parts the user opened: the next
 *   part is then fetched once the reader, or the voice reading aloud, reaches the end.
 */
class SourceDescriptor(
    val id: String,
    val displayName: String,
    hosts: Set<String>,
    val capabilities: Capabilities = Capabilities(),
    val refScheme: RefScheme = RefScheme(),
    val sourceName: String? = null,
    val extras: Extras = Extras.NONE,
    val loadsAhead: Boolean = true,
) {
    val hosts: Set<String> = hosts.frozen()

    /** The constructor before [loadsAhead], with its defaults, so a plugin built against it still links (growth rule 2). */
    @Deprecated("the constructor before loadsAhead, kept for binary compatibility", level = DeprecationLevel.HIDDEN)
    constructor(
        id: String,
        displayName: String,
        hosts: Set<String>,
        capabilities: Capabilities = Capabilities(),
        refScheme: RefScheme = RefScheme(),
        sourceName: String? = null,
        extras: Extras = Extras.NONE,
    ) : this(id, displayName, hosts, capabilities, refScheme, sourceName, extras, loadsAhead = true)

    init {
        require(WorkId.isSource(id)) { "source id must be 1..32 of [a-z0-9-], was '$id'" }
        require(displayName.isNotBlank()) { "display name must not be blank" }
        require(this.hosts.isNotEmpty()) { "a source names at least one host" }
        for (host in this.hosts) require(isHostName(host)) { "not a lowercase DNS host name: '$host'" }
        capabilities.seriesSource?.let {
            require(WorkId.isSource(it)) { "series source must be 1..32 of [a-z0-9-], was '$it'" }
            require(it != id) { "a source is not its own series source" }
        }
        sourceName?.let {
            require(it.isNotBlank()) { "source name, when given, must not be blank" }
            requireOneSpelling(it, "source name")
        }
        // The same name would hash to the source's own id.
        require(capabilities.seriesName == null || capabilities.seriesName != sourceName) {
            "a source's series name is not its own source name"
        }
    }

    override fun equals(other: Any?): Boolean =
        other is SourceDescriptor && id == other.id && displayName == other.displayName && hosts == other.hosts &&
            capabilities == other.capabilities && refScheme == other.refScheme && sourceName == other.sourceName &&
            extras == other.extras && loadsAhead == other.loadsAhead

    override fun hashCode(): Int =
        listOf(id, displayName, hosts, capabilities, refScheme, sourceName, extras, loadsAhead).hashCode()

    override fun toString(): String =
        "SourceDescriptor(id=$id, displayName=$displayName, hosts=$hosts, capabilities=$capabilities, " +
            "refScheme=$refScheme, sourceName=$sourceName, extras=$extras, loadsAhead=$loadsAhead)"

    private companion object {
        private val LABEL = Regex("[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?")
        private val DIGITS = Regex("[0-9]+")

        /** Two or more labels, the last not all digits (so no IPv4 literal and no single-label name like `localhost`). */
        fun isHostName(host: String): Boolean {
            if (host.length !in 1..253) return false
            val labels = host.split('.')
            return labels.size >= 2 && labels.all { LABEL.matches(it) } && !DIGITS.matches(labels.last())
        }
    }
}

/**
 * What a source offers.
 *
 * @param siteLinks its works live on a website: author, tag and series links, and the site as the fallback.
 * @param cover its works may have covers.
 * @param chapterList a work may be a series whose rows open its chapter list.
 * @param seriesSource the id its whole-series works are stored under, if it has any. The host refuses it from a plugin,
 *   which names its series with [seriesName] instead: an id a plugin chose could be another source's.
 * @param shortTag the few letters its works' rows are tagged with; null for none.
 * @param toc its works have a table of contents it reads for an [Address.TocAt]. The host asks only a source
 *   that says so: an older one would read the address as one it doesn't know.
 * @param seriesName for a plugin source whose works may be chapters of a whole series kept as one work: the name the
 *   host hashes with the plugin's package ([SourceIds.hashed]) into the id those series works are stored under.
 *   Not the source's own [SourceDescriptor.sourceName]. One spelling: trimmed, no control characters, Unicode NFC.
 */
class Capabilities(
    val siteLinks: Boolean = false,
    val cover: Boolean = false,
    val chapterList: Boolean = false,
    val seriesSource: String? = null,
    val shortTag: String? = null,
    val toc: Boolean = false,
    val seriesName: String? = null,
    val rate: SectionTarget? = null,
    val comments: SectionTarget? = null,
) {
    /** The constructor before [rate] and [comments], with its defaults, so a plugin built against it still links (growth rule 2). */
    @Deprecated("the constructor before rate and comments, kept for binary compatibility", level = DeprecationLevel.HIDDEN)
    constructor(
        siteLinks: Boolean = false,
        cover: Boolean = false,
        chapterList: Boolean = false,
        seriesSource: String? = null,
        shortTag: String? = null,
        toc: Boolean = false,
        seriesName: String? = null,
    ) : this(siteLinks, cover, chapterList, seriesSource, shortTag, toc, seriesName, rate = null, comments = null)

    /** The constructor before [seriesName], with its defaults, so a plugin built against it still links (growth rule 2). */
    @Deprecated("the constructor before seriesName, kept for binary compatibility", level = DeprecationLevel.HIDDEN)
    constructor(
        siteLinks: Boolean = false,
        cover: Boolean = false,
        chapterList: Boolean = false,
        seriesSource: String? = null,
        shortTag: String? = null,
        toc: Boolean = false,
    ) : this(siteLinks, cover, chapterList, seriesSource, shortTag, toc, seriesName = null)

    /** The constructor before [toc], with its defaults, so a plugin built against it still links (growth rule 2). */
    @Deprecated("the constructor before toc, kept for binary compatibility", level = DeprecationLevel.HIDDEN)
    constructor(
        siteLinks: Boolean = false,
        cover: Boolean = false,
        chapterList: Boolean = false,
        seriesSource: String? = null,
        shortTag: String? = null,
    ) : this(siteLinks, cover, chapterList, seriesSource, shortTag, toc = false, seriesName = null)

    init {
        shortTag?.let { require(it.isNotBlank()) { "short tag, when given, must not be blank" } }
        seriesName?.let {
            require(it.isNotBlank()) { "series name, when given, must not be blank" }
            requireOneSpelling(it, "series name")
            require(java.text.Normalizer.isNormalized(it, java.text.Normalizer.Form.NFC)) { "series name must be in Unicode NFC" }
        }
    }

    override fun equals(other: Any?): Boolean =
        other is Capabilities && siteLinks == other.siteLinks && cover == other.cover &&
            chapterList == other.chapterList && seriesSource == other.seriesSource && shortTag == other.shortTag &&
            toc == other.toc && seriesName == other.seriesName && rate == other.rate && comments == other.comments

    override fun hashCode(): Int =
        listOf(siteLinks, cover, chapterList, seriesSource, shortTag, toc, seriesName, rate, comments).hashCode()

    override fun toString(): String =
        "Capabilities(siteLinks=$siteLinks, cover=$cover, chapterList=$chapterList, seriesSource=$seriesSource, " +
            "shortTag=$shortTag, toc=$toc, seriesName=$seriesName, rate=$rate, comments=$comments)"
}

/**
 * Where a part of a work's page the user is taken to is ([Capabilities.rate], [Capabilities.comments]): the site's own
 * rating area or comments, where the user acts as themselves (the host never rates or comments). Data the host's own
 * script reads to scroll the page there, never a script.
 *
 * The host looks, for a few seconds while the site draws it, for the first shown element matching the CSS [selector]
 * and not inside [outside]; with [textHas], only a short label (not a container holding one) whose text, its runs of
 * whitespace made one space, contains it, case aside. Failing that it scrolls to the end of [fallback], else to the
 * bottom of the page. A [selector] or [fallback] the WebView can't parse matches nothing; an [outside] it can't parse
 * excludes nothing.
 */
class SectionTarget(
    val selector: String,
    val textHas: String? = null,
    val outside: String? = null,
    val fallback: String? = null,
) {
    init {
        requireSelector(selector, "section selector")
        outside?.let { requireSelector(it, "section outside") }
        fallback?.let { requireSelector(it, "section fallback") }
        textHas?.let {
            // Not only spaces as the host's script folds them (U+FEFF among them): that would contain any label.
            require(it.any { ch -> !ch.isWhitespace() && ch != '\uFEFF' }) { "textHas must have text, not only spaces" }
            requireOneSpelling(it, "textHas")
            require(it.encodeToByteArray().size <= ReadyWhen.MAX_TEXT_BYTES) { "textHas is at most ${ReadyWhen.MAX_TEXT_BYTES} bytes of UTF-8" }
        }
    }

    override fun equals(other: Any?): Boolean =
        other is SectionTarget && selector == other.selector && textHas == other.textHas && outside == other.outside &&
            fallback == other.fallback

    override fun hashCode(): Int = listOf(selector, textHas, outside, fallback).hashCode()

    override fun toString(): String = "SectionTarget(selector=$selector, textHas=$textHas, outside=$outside, fallback=$fallback)"

    private companion object {
        fun requireSelector(s: String, what: String) {
            require(s.isNotEmpty()) { "$what must not be empty" }
            requireOneSpelling(s, what)
            require(s.encodeToByteArray().size <= ReadyWhen.MAX_SELECTOR_BYTES) { "$what is at most ${ReadyWhen.MAX_SELECTOR_BYTES} bytes of UTF-8" }
        }
    }
}

/**
 * How a source spells its references. [version] goes up when the source changes its ref format (the host migrates
 * stored refs then). [canonicalRefs]: references have several spellings and the source settles on one; frozen, since
 * sync hashes refs into record names.
 *
 * [numberedParts]: a work's part refs ([PartRef]) are its parts' numbers in reading order, in decimal from `1` with no
 * sign or leading zero (part `3` is the third part). The host may then sync a place in part N of a work's M parts as
 * that part and count, as it syncs a place in a whole text; it checks each place, and keeps on the device any whose ref
 * isn't such a number or is past the count. False (the default): a place in a part stays on the device.
 */
class RefScheme(val version: Int = 1, val canonicalRefs: Boolean = false, val numberedParts: Boolean = false) {
    /** The constructor before [numberedParts], with its defaults, so a plugin built against it still links (growth rule 2). */
    @Deprecated("the constructor before numberedParts, kept for binary compatibility", level = DeprecationLevel.HIDDEN)
    constructor(version: Int = 1, canonicalRefs: Boolean = false) : this(version, canonicalRefs, numberedParts = false)

    init {
        require(version >= 1) { "ref scheme version starts at 1" }
    }

    override fun equals(other: Any?): Boolean =
        other is RefScheme && version == other.version && canonicalRefs == other.canonicalRefs &&
            numberedParts == other.numberedParts

    override fun hashCode(): Int = listOf(version, canonicalRefs, numberedParts).hashCode()

    override fun toString(): String =
        "RefScheme(version=$version, canonicalRefs=$canonicalRefs, numberedParts=$numberedParts)"
}
