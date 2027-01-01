package com.geekinasuit.vellum.plugin

/**
 * One line of a work's table of contents: the part [part], shown as [label] ("Chapter 12", "Part II").
 *
 * No order number: a table of contents arrives a page at a time, so a number within one page means nothing.
 * The order is the order served, as [TocPage.newestFirst] says. Not a data class (growth rule 2).
 */
class TocEntry(val part: PartRef, val label: String, val extras: Extras = Extras.NONE) {
    init {
        require(label.isNotBlank()) { "a table of contents entry's label must not be blank" }
    }

    override fun equals(other: Any?): Boolean =
        other is TocEntry && part == other.part && label == other.label && extras == other.extras

    override fun hashCode(): Int = listOf(part, label, extras).hashCode()

    override fun toString(): String = "TocEntry(part=$part, label=$label, extras=$extras)"
}

/**
 * One page of [work]'s table of contents, read for an [Address.TocAt].
 *
 * @param entries in the order the source serves them.
 * @param newestFirst whether [entries] run from the latest part back (true) or from the first part on (false).
 * @param next the cursor of the page after this one, when there is one; the host asks for it ([Address.TocAt]) only
 *   when the user scrolls to the end of what is shown.
 */
class TocPage(
    val work: WorkId,
    entries: List<TocEntry>,
    val newestFirst: Boolean,
    val next: String?,
    val extras: Extras = Extras.NONE,
    val courtesy: CourtesyLink? = null,
) : Content {
    val entries: List<TocEntry> = entries.frozen()

    /** The constructor before [courtesy], with its defaults, so a plugin built against it still links (growth rule 2). */
    @Deprecated("the constructor before courtesy, kept for binary compatibility", level = DeprecationLevel.HIDDEN)
    constructor(work: WorkId, entries: List<TocEntry>, newestFirst: Boolean, next: String?, extras: Extras = Extras.NONE) :
        this(work, entries, newestFirst, next, extras, courtesy = null)

    override fun equals(other: Any?): Boolean =
        other is TocPage && work == other.work && entries == other.entries && newestFirst == other.newestFirst &&
            next == other.next && extras == other.extras && courtesy == other.courtesy

    override fun hashCode(): Int = listOf(work, entries, newestFirst, next, extras, courtesy).hashCode()

    override fun toString(): String =
        "TocPage(work=$work, entries=${entries.size}, newestFirst=$newestFirst, next=${next != null}, extras=$extras, " +
            "courtesy=${courtesy?.host})"
}

/**
 * Text that may lead somewhere: a tag, an author. [address] is where, when the source knows; null for plain text.
 * Not a data class (growth rule 2).
 */
class Link(val text: String, val address: Address? = null, val extras: Extras = Extras.NONE) {
    init {
        require(text.isNotBlank()) { "a link's text must not be blank" }
    }

    override fun equals(other: Any?): Boolean =
        other is Link && text == other.text && address == other.address && extras == other.extras

    override fun hashCode(): Int = listOf(text, address, extras).hashCode()

    override fun toString(): String = "Link(text=$text, address=$address, extras=$extras)"
}

/**
 * A named fact about a work the host shows as given, never interprets: a word count, a
 * status, a language. Sorting or filtering by one is the source's business, through its own lists. A work's category
 * and score have their own places ([Work.category], [Work.score]).
 *
 * @param name what the fact is ("Words", "Status"), one spelling, at most [MAX_NAME_BYTES] bytes of UTF-8.
 * @param value its value as the source writes it, one spelling, at most [MAX_VALUE_BYTES] bytes of UTF-8.
 *
 * Not a data class (growth rule 2).
 */
class Fact(val name: String, val value: String) {
    init {
        require(name.isNotBlank()) { "a fact's name must not be blank" }
        requireOneSpelling(name, "a fact's name")
        require(name.encodeToByteArray().size <= MAX_NAME_BYTES) { "a fact's name is at most $MAX_NAME_BYTES bytes of UTF-8" }
        require(value.isNotBlank()) { "a fact's value must not be blank" }
        requireOneSpelling(value, "a fact's value")
        require(value.encodeToByteArray().size <= MAX_VALUE_BYTES) { "a fact's value is at most $MAX_VALUE_BYTES bytes of UTF-8" }
    }

    override fun equals(other: Any?): Boolean = other is Fact && name == other.name && value == other.value

    override fun hashCode(): Int = listOf(name, value).hashCode()

    override fun toString(): String = "Fact(name=$name, value=$value)"

    companion object {
        const val MAX_NAME_BYTES = 64
        const val MAX_VALUE_BYTES = 256
    }
}

/**
 * A work's score as its source gives it: [value] on a scale from 0 to [outOf], over [votes] reader votes
 * when the source says how many. Sent unrounded; the host rounds it where it shows it. An unscored work has no score
 * (null), not a score of no votes.
 *
 * @param value the score, finite, from 0 to [outOf].
 * @param outOf the top of the source's scale (5 for five stars), finite and above 0.
 * @param votes how many votes it averages, above 0; null when the source doesn't say (a list row's score, say).
 *
 * Not a data class (growth rule 2).
 */
class Score(value: Double, val outOf: Double, val votes: Int? = null) {
    /** The score; a negative zero is held as zero, so equal scores hash alike. */
    val value: Double = value + 0.0

    init {
        require(outOf.isFinite() && outOf > 0) { "a score's scale must be finite and above 0" }
        require(value.isFinite() && value in 0.0..outOf) { "a score's value must be finite, from 0 to its scale" }
        votes?.let { require(it > 0) { "a score's votes, when given, are above 0: an unvoted score is no score" } }
    }

    override fun equals(other: Any?): Boolean =
        other is Score && value == other.value && outOf == other.outOf && votes == other.votes

    override fun hashCode(): Int = listOf(value, outOf, votes).hashCode()

    override fun toString(): String = "Score(value=$value, outOf=$outOf, votes=$votes)"
}

/**
 * An author as a list shows one: an author directory's entries, or a site's featured authors, each with the counts the page shows
 * beside them. A source lists authors this way, not as plain links, so the host knows them as authors and shows their
 * counts in its own words.
 *
 * @param link the author's name, and their works list when the source has one ([Address.WorksListAt]).
 * @param works how many works the page says the author has; null when it shows none.
 * @param followers how many followers the page says the author has; null when it shows none.
 *
 * Not a data class (growth rule 2).
 */
class ListedAuthor(val link: Link, val works: Int? = null, val followers: Int? = null) {
    init {
        works?.let { require(it >= 0) { "an author's works, when given, are at least 0" } }
        followers?.let { require(it >= 0) { "an author's followers, when given, are at least 0" } }
    }

    override fun equals(other: Any?): Boolean =
        other is ListedAuthor && link == other.link && works == other.works && followers == other.followers

    override fun hashCode(): Int = listOf(link, works, followers).hashCode()

    override fun toString(): String = "ListedAuthor(link=$link, works=$works, followers=$followers)"
}

/**
 * A work as a list shows it. Related works and a file may be added later, appended
 * (growth rule 2).
 *
 * @param description a few paragraphs about the work, blank lines between them; null for none.
 * @param tags shown under the work.
 * @param toc what the list knows of the work's parts (its first, say); empty when it knows none. Ordered as a
 *   [TocPage] that isn't newest first.
 * @param authors who wrote it, each a link to their works when the source has such a page; a work by several authors
 *   names each. On an author's own list, link that author on every work to that same list ([Address.WorksListAt], the
 *   ref the list is read with): the host then knows the list as the author's own, counts its works as an author's page
 *   does, and names a co-authored work's other authors on its row.
 * @param published when it was first published, as a W3CDTF (ISO-8601) date of the precision the source has: a year,
 *   a year and month, or a day (`1851`, `1851-07`, `1851-07-14`); null when unknown.
 * @param updated when it last changed, the same way; null when unknown or never.
 * @param facts named facts the host shows as given (see [Fact]), in the source's order; a name may repeat (two
 *   categories, say).
 * @param collections the series it belongs to, each a link to the series' page: an [Address.WorksListAt] the source
 *   names, listing the chapters as its own works (see [Address]); no address when the source has no such page.
 * @param category the work's category, a link to the category's list when the source has one; null for none.
 *   The host shows it with the work's other details.
 * @param score the work's score (see [Score]), on the source's own scale; null when unscored. The host shows it with
 *   the work's other details.
 *
 * The host shows a work only within its limits, and refuses a page of works when one work is past them (a part's work
 * details are dropped instead): a title of at most 512 characters; a description of at most 20,000; at most 64 tags,
 * 16 authors, 16 collections and 16 facts; each tag's, author's, collection's and the category's text at most 128
 * characters; at most
 * 16 table of contents entries on a listed work; at most 32 extras, the work's own and its links' and entries'
 * together, of at most 16,384 characters. Titles, link text and facts are one line, with no bidi controls. A source
 * past a limit trims to it.
 */
class Work(
    val id: WorkId,
    val title: String,
    val description: String? = null,
    tags: List<Link> = emptyList(),
    toc: List<TocEntry> = emptyList(),
    val extras: Extras = Extras.NONE,
    authors: List<Link> = emptyList(),
    val published: String? = null,
    val updated: String? = null,
    facts: List<Fact> = emptyList(),
    collections: List<Link> = emptyList(),
    val category: Link? = null,
    val score: Score? = null,
) {
    val tags: List<Link> = tags.frozen()
    val toc: List<TocEntry> = toc.frozen()
    val authors: List<Link> = authors.frozen()
    val facts: List<Fact> = facts.frozen()
    val collections: List<Link> = collections.frozen()

    /** The constructor before [category] and [score] (growth rule 2). */
    @Deprecated("the constructor before category and score, kept for binary compatibility", level = DeprecationLevel.HIDDEN)
    constructor(
        id: WorkId,
        title: String,
        description: String? = null,
        tags: List<Link> = emptyList(),
        toc: List<TocEntry> = emptyList(),
        extras: Extras = Extras.NONE,
        authors: List<Link> = emptyList(),
        published: String? = null,
        updated: String? = null,
        facts: List<Fact> = emptyList(),
        collections: List<Link> = emptyList(),
    ) : this(id, title, description, tags, toc, extras, authors, published, updated, facts, collections, category = null, score = null)

    /** The constructor before [authors] and the fields after it, with its defaults (growth rule 2). */
    @Deprecated("the constructor before authors, dates, facts and collections, kept for binary compatibility", level = DeprecationLevel.HIDDEN)
    constructor(
        id: WorkId,
        title: String,
        description: String? = null,
        tags: List<Link> = emptyList(),
        toc: List<TocEntry> = emptyList(),
        extras: Extras = Extras.NONE,
    ) : this(id, title, description, tags, toc, extras, authors = emptyList())

    init {
        require(title.isNotBlank()) { "a work's title must not be blank" }
        description?.let { require(it.isNotBlank()) { "a work's description, when given, must not be blank" } }
        published?.let { require(isIsoDate(it)) { "a work's published date is a W3CDTF date (yyyy, yyyy-mm or yyyy-mm-dd)" } }
        updated?.let { require(isIsoDate(it)) { "a work's updated date is a W3CDTF date (yyyy, yyyy-mm or yyyy-mm-dd)" } }
    }

    override fun equals(other: Any?): Boolean =
        other is Work && id == other.id && title == other.title && description == other.description &&
            tags == other.tags && toc == other.toc && extras == other.extras && authors == other.authors &&
            published == other.published && updated == other.updated && facts == other.facts &&
            collections == other.collections && category == other.category && score == other.score

    override fun hashCode(): Int =
        listOf(id, title, description, tags, toc, extras, authors, published, updated, facts, collections, category, score)
            .hashCode()

    override fun toString(): String =
        "Work(id=$id, title=$title, description=${description?.length}, tags=${tags.size}, toc=${toc.size}, " +
            "extras=$extras, authors=${authors.size}, published=$published, updated=$updated, facts=${facts.size}, " +
            "collections=${collections.size}, category=$category, score=$score)"

    private companion object {
        private val DATE = Regex("([0-9]{4})(?:-([0-9]{2})(?:-([0-9]{2}))?)?")

        /**
         * A W3CDTF date as EPUB and OPDS write them: a year, a year and month, or a day (`1851`, `1851-07`,
         * `1851-07-14`), each a real one. Strings of the same precision sort as their dates do.
         */
        fun isIsoDate(s: String): Boolean {
            val m = DATE.matchEntire(s) ?: return false
            val year = m.groupValues[1].toInt()
            val month = m.groupValues[2].ifEmpty { return true }.toInt()
            if (month !in 1..12) return false
            val day = m.groupValues[3].ifEmpty { return true }.toInt()
            val leap = year % 4 == 0 && (year % 100 != 0 || year % 400 == 0)
            val days = when (month) { 2 -> if (leap) 29 else 28; 4, 6, 9, 11 -> 30; else -> 31 }
            return day in 1..days
        }
    }
}

/**
 * One page of a list of works, read for an [Address.WorksListAt].
 *
 * @param next the cursor of the page after this one, asked for only as the user pages.
 * @param sections the page's titled lists after [items], in the page's order: a site's newest and most popular lists,
 *   an author's series, each grouping its works. A section is a works list with a title, and with no [next], [courtesy]
 *   or sections of its own: the page is paged and credited as a whole, and sections go one level deep. These rules stay:
 *   a host decoding strictly would refuse the whole page if one were loosened. A section's "see all" is its [more]. A
 *   host from before sections shows only [items], so a source that wants such a host to show the page puts its main
 *   list there.
 * @param links the page's (or a section's) plain links, after its works: tags, authors, other lists, each a
 *   [Link] to the list it opens. A section of links alone is a titled row of them: a site's featured tags or subjects, a directory's
 *   entries, a sort or time-range choice. Among a choice's links, the current one is the [Address.WorksListAt] with the
 *   page's own ref, whatever page of it is showing (the cursor is ignored); a source marks nothing. So a source spells
 *   each state of a page one way everywhere it links to it, and a choice link's ref names every choice in force (sort
 *   and time range both), so each row finds its own. A page read for [Address.Home], or one whose default the site picks
 *   without naming it, shows no choice as current. Counts the page shows beside a link go in its text, except an
 *   author's, which go in a [ListedAuthor] ([authors]). A link whose address the host doesn't know reads as plain text.
 *   A host from before links ignores them.
 * @param group on a section: whether the section is one series, a single entry of the page whose works are
 *   the series' parts, rather than a heading over a list. The host shows it as one entry that opens to its parts in
 *   place; its title is the series' and its links (a link to the series' own page, say) belong to it. A host from before
 *   it shows the section as a heading. Meaningless on a page itself.
 * @param at on a series section ([group]): how many of the page's [items] come before it, so a page that mixes series
 *   and works keeps its order; null puts it after the items, as every section without one. Series at the same place
 *   keep the sections' order; one past the page's items comes after them. Only a series is placed: a heading among the
 *   items would seem to own those after it. A host from before it puts the section after the items. As every section,
 *   a series belongs to a list's first page; a later page's sections are not shown.
 * @param tabs on a page: whether its [sections] are alternative lists of one page, shown one at a time, as a
 *   site's newest and most popular lists often are, rather than one after another, as a catalog's categories are.
 *   The host may show them as tabs, each titled by its section, the page's own [links] above them (featured tags, say); a
 *   section's links belong to its tab (a most-popular list's time-range choice, a tab of authors). Every section is one tab, in the
 *   sections' order, a series ([group]) too: its [at] places nothing on such a page. The source says so: two pages whose
 *   sections look alike can mean either. A host from before it shows the sections one after another. Meaningless on a
 *   section.
 * @param authors the page's (or a section's) authors, each with the counts the page shows beside them, after
 *   its links: an author directory's entries, or a site's featured authors. A host speaking an API version from before them is sent each as
 *   its plain [ListedAuthor.link], after the list's links; the source builds them the same way for every host.
 * @param more on a section: where the rest of it is, when the page shows only some of it. An
 *   [Address.WorksListAt] is the section's full list, read in the host; an [Address.OnSite] its page on the website,
 *   opened there. The host words the entry itself. Any other kind, or a site page on a host the source doesn't claim, is
 *   no more. A host from before it ignores it. Meaningless on a page itself, which pages by [next].
 */
class WorksList(
    items: List<Work>,
    val next: String?,
    val title: String? = null,
    val extras: Extras = Extras.NONE,
    val courtesy: CourtesyLink? = null,
    sections: List<WorksList> = emptyList(),
    links: List<Link> = emptyList(),
    val group: Boolean = false,
    val at: Int? = null,
    val tabs: Boolean = false,
    authors: List<ListedAuthor> = emptyList(),
    val more: Address? = null,
) : Content {
    val items: List<Work> = items.frozen()
    val sections: List<WorksList> = sections.frozen()
    val links: List<Link> = links.frozen()
    val authors: List<ListedAuthor> = authors.frozen()

    /** The constructor before [more], with its defaults, so a plugin built against it still links (growth rule 2). */
    @Deprecated("the constructor before more, kept for binary compatibility", level = DeprecationLevel.HIDDEN)
    constructor(
        items: List<Work>,
        next: String?,
        title: String? = null,
        extras: Extras = Extras.NONE,
        courtesy: CourtesyLink? = null,
        sections: List<WorksList> = emptyList(),
        links: List<Link> = emptyList(),
        group: Boolean = false,
        at: Int? = null,
        tabs: Boolean = false,
        authors: List<ListedAuthor> = emptyList(),
    ) : this(items, next, title, extras, courtesy, sections, links, group, at, tabs, authors, more = null)

    /** The constructor before [authors], with its defaults, so a plugin built against it still links (growth rule 2). */
    @Deprecated("the constructor before authors, kept for binary compatibility", level = DeprecationLevel.HIDDEN)
    constructor(
        items: List<Work>,
        next: String?,
        title: String? = null,
        extras: Extras = Extras.NONE,
        courtesy: CourtesyLink? = null,
        sections: List<WorksList> = emptyList(),
        links: List<Link> = emptyList(),
        group: Boolean = false,
        at: Int? = null,
        tabs: Boolean = false,
    ) : this(items, next, title, extras, courtesy, sections, links, group, at, tabs, authors = emptyList())

    /** The constructor before [tabs], with its defaults, so a plugin built against it still links (growth rule 2). */
    @Deprecated("the constructor before tabs, kept for binary compatibility", level = DeprecationLevel.HIDDEN)
    constructor(
        items: List<Work>,
        next: String?,
        title: String? = null,
        extras: Extras = Extras.NONE,
        courtesy: CourtesyLink? = null,
        sections: List<WorksList> = emptyList(),
        links: List<Link> = emptyList(),
        group: Boolean = false,
        at: Int? = null,
    ) : this(items, next, title, extras, courtesy, sections, links, group, at, tabs = false)

    /** The constructor before [group] and [at], with its defaults, so a plugin built against it still links (growth rule 2). */
    @Deprecated("the constructor before group and at, kept for binary compatibility", level = DeprecationLevel.HIDDEN)
    constructor(
        items: List<Work>,
        next: String?,
        title: String? = null,
        extras: Extras = Extras.NONE,
        courtesy: CourtesyLink? = null,
        sections: List<WorksList> = emptyList(),
        links: List<Link> = emptyList(),
    ) : this(items, next, title, extras, courtesy, sections, links, group = false, at = null)

    /** The constructor before [links], with its defaults, so a plugin built against it still links (growth rule 2). */
    @Deprecated("the constructor before links, kept for binary compatibility", level = DeprecationLevel.HIDDEN)
    constructor(
        items: List<Work>,
        next: String?,
        title: String? = null,
        extras: Extras = Extras.NONE,
        courtesy: CourtesyLink? = null,
        sections: List<WorksList> = emptyList(),
    ) : this(items, next, title, extras, courtesy, sections, links = emptyList(), group = false, at = null)

    /** The constructor before [sections], with its defaults, so a plugin built against it still links (growth rule 2). */
    @Deprecated("the constructor before sections, kept for binary compatibility", level = DeprecationLevel.HIDDEN)
    constructor(items: List<Work>, next: String?, title: String? = null, extras: Extras = Extras.NONE, courtesy: CourtesyLink? = null) :
        this(items, next, title, extras, courtesy, sections = emptyList(), links = emptyList(), group = false, at = null)

    /** The constructor before [courtesy], with its defaults, so a plugin built against it still links (growth rule 2). */
    @Deprecated("the constructor before courtesy, kept for binary compatibility", level = DeprecationLevel.HIDDEN)
    constructor(items: List<Work>, next: String?, title: String? = null, extras: Extras = Extras.NONE) :
        this(items, next, title, extras, courtesy = null)

    init {
        title?.let { require(it.isNotBlank()) { "a works list's title, when given, must not be blank" } }
        at?.let { require(it >= 0) { "a series section's place is a count of the page's items, at least 0" } }
        for (s in this.sections) {
            require(s.title != null) { "a works list's section has a title" }
            require(s.next == null) { "a works list's section is not paged on its own" }
            require(s.courtesy == null) { "a works list's section carries no courtesy link of its own" }
            require(s.sections.isEmpty()) { "a works list's sections go one level deep" }
            require(s.at == null || s.group) { "only a series section is placed among the page's items" }
        }
    }

    override fun equals(other: Any?): Boolean =
        other is WorksList && items == other.items && next == other.next && title == other.title && extras == other.extras &&
            courtesy == other.courtesy && sections == other.sections && links == other.links && group == other.group &&
            at == other.at && tabs == other.tabs && authors == other.authors && more == other.more

    override fun hashCode(): Int =
        listOf(items, next, title, extras, courtesy, sections, links, group, at, tabs, authors, more).hashCode()

    override fun toString(): String =
        "WorksList(items=${items.size}, next=${next != null}, title=$title, extras=$extras, courtesy=${courtesy?.host}, " +
            "sections=${sections.size}, links=${links.size}, group=$group, at=$at, tabs=$tabs, authors=${authors.size}, " +
            "more=${more?.let { it::class.simpleName }})"
}
