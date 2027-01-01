package com.geekinasuit.vellum.plugin

/**
 * What a source reads out of a page: a [Part], a page of a work's table of contents ([TocPage]) or of a list of works
 * ([WorksList]).
 *
 * Grows (growth rule 1): branch on it with an `else` and a defined fallback, never an exhaustive `when`. A source built
 * against a newer contract can't hand an in-process host a kind the host lacks (the class wouldn't load; the API
 * version check refuses such a plugin first), but data sent across processes can carry one.
 */
sealed interface Content

/**
 * One part of a work as read from its page.
 *
 * @param label how the part is shown in place of a number ("Prologue", "Part II").
 * @param title the part's own title, if it has one.
 * @param paragraphs the text, one paragraph each, none blank.
 * @param previous the neighbouring parts when the page names them; null when it doesn't: the host doesn't look them up,
 *   and takes the part as its work's first (or last), so a step past it goes to the series' work before (or after)
 *   when its source lists one, else nowhere.
 * @param courtesy the source's courtesy link the page carries, if any.
 * @param about the work as this page shows it: title, authors, tags, dates, facts, series; its id is [work].
 *   Null when the page shows nothing of it. Display-only: a host that can't take it shows the part without it. Its
 *   `toc` is not read: the part's neighbours are [previous] and [next], the work's parts its table of contents.
 * @param related the works the page suggests, in its order; empty for none. The source's own works, each
 *   linking only to the source's own pages: a host drops any other. Display-only, as [about] is.
 * @param partCount for a source whose parts are numbered ([RefScheme.numberedParts]): the number of the work's last
 *   part, when the page says (at least 1), so that this part is part N of that many; null when it doesn't say. With
 *   it the host can sync a place in this part without reading the table of contents. A host ignores a count from a
 *   source whose parts aren't numbered, and one smaller than this part's number.
 * @param kind what this part is to its work: a [PartKind.PAGE] of one continuous text, or a titled
 *   [PartKind.SECTION]; null when the source doesn't say. A work's parts are expected to share one kind; a part without
 *   one (from an older source, or kept before the source said) says nothing about the kind of its work's other parts.
 *
 * Not a data class (growth rule 2, and [paragraphs] is copied in, so a caller can't change the checked list
 * afterwards). Sizes (paragraph count, text length) are the host's to bound when it takes a part in.
 */
class Part(
    val work: WorkId,
    val ref: PartRef,
    val label: String,
    val title: String?,
    paragraphs: List<String>,
    val previous: PartRef?,
    val next: PartRef?,
    val extras: Extras = Extras.NONE,
    val courtesy: CourtesyLink? = null,
    val about: Work? = null,
    related: List<Work> = emptyList(),
    val partCount: Int? = null,
    val kind: PartKind? = null,
) : Content {
    val paragraphs: List<String> = paragraphs.frozen()
    val related: List<Work> = related.frozen()

    /** The constructor before [kind], with its defaults, so a plugin built against it still links (growth rule 2). */
    @Deprecated("the constructor before kind, kept for binary compatibility", level = DeprecationLevel.HIDDEN)
    constructor(
        work: WorkId,
        ref: PartRef,
        label: String,
        title: String?,
        paragraphs: List<String>,
        previous: PartRef?,
        next: PartRef?,
        extras: Extras = Extras.NONE,
        courtesy: CourtesyLink? = null,
        about: Work? = null,
        related: List<Work> = emptyList(),
        partCount: Int? = null,
    ) : this(work, ref, label, title, paragraphs, previous, next, extras, courtesy, about, related, partCount, kind = null)

    /** The constructor before [partCount], with its defaults, so a plugin built against it still links (growth rule 2). */
    @Deprecated("the constructor before partCount, kept for binary compatibility", level = DeprecationLevel.HIDDEN)
    constructor(
        work: WorkId,
        ref: PartRef,
        label: String,
        title: String?,
        paragraphs: List<String>,
        previous: PartRef?,
        next: PartRef?,
        extras: Extras = Extras.NONE,
        courtesy: CourtesyLink? = null,
        about: Work? = null,
        related: List<Work> = emptyList(),
    ) : this(work, ref, label, title, paragraphs, previous, next, extras, courtesy, about, related, partCount = null)

    /** The constructor before [about] and [related], with its defaults, so a plugin built against it still links (growth rule 2). */
    @Deprecated("the constructor before about and related, kept for binary compatibility", level = DeprecationLevel.HIDDEN)
    constructor(
        work: WorkId,
        ref: PartRef,
        label: String,
        title: String?,
        paragraphs: List<String>,
        previous: PartRef?,
        next: PartRef?,
        extras: Extras = Extras.NONE,
        courtesy: CourtesyLink? = null,
    ) : this(work, ref, label, title, paragraphs, previous, next, extras, courtesy, about = null)

    /** The constructor before [courtesy], with its defaults, so a plugin built against it still links (growth rule 2). */
    @Deprecated("the constructor before courtesy, kept for binary compatibility", level = DeprecationLevel.HIDDEN)
    constructor(
        work: WorkId,
        ref: PartRef,
        label: String,
        title: String?,
        paragraphs: List<String>,
        previous: PartRef?,
        next: PartRef?,
        extras: Extras = Extras.NONE,
    ) : this(work, ref, label, title, paragraphs, previous, next, extras, courtesy = null)

    init {
        require(label.isNotBlank()) { "a part's label must not be blank" }
        title?.let { require(it.isNotBlank()) { "a part's title, when given, must not be blank" } }
        require(this.paragraphs.none { it.isBlank() }) { "a part's paragraphs must not be blank" }
        require(previous != ref && next != ref) { "a part is not its own neighbour" }
        about?.let { require(it.id == work) { "a part's work details name the part's own work" } }
        partCount?.let { require(it >= 1) { "a work's part count, when given, is at least 1, was $it" } }
    }

    override fun equals(other: Any?): Boolean =
        other is Part && work == other.work && ref == other.ref && label == other.label && title == other.title &&
            paragraphs == other.paragraphs && previous == other.previous && next == other.next && extras == other.extras &&
            courtesy == other.courtesy && about == other.about && related == other.related && partCount == other.partCount &&
            kind == other.kind

    override fun hashCode(): Int =
        listOf(work, ref, label, title, paragraphs, previous, next, extras, courtesy, about, related, partCount, kind).hashCode()

    /** Names the part, never prints its text. */
    override fun toString(): String =
        "Part(work=$work, ref=$ref, label=$label, title=$title, paragraphs=${paragraphs.size}, previous=$previous, " +
            "next=$next, extras=$extras, courtesy=${courtesy?.host}, about=${about != null}, related=${related.size}, " +
            "partCount=$partCount, kind=$kind)"
}

/**
 * What a part is to its work, so the host shows every source's parts alike without reading any source's
 * pages: the source maps what it parsed into one of these.
 *
 * Grows (growth rule 1): branch on it with an `else` that treats an unknown kind as no kind. A host reads a kind it
 * doesn't know from across processes as none.
 */
enum class PartKind {
    /**
     * A piece of the work's one continuous text, in reading order, as a site splits a long story over pages. The host
     * reads a work's pages as one text: it doesn't list, label or save a page on its own.
     */
    PAGE,

    /** A titled unit of the work, as a book's chapter: listed in its contents, and saveable on its own. */
    SECTION,
}

/**
 * How a read came out. The host adds its own outcome for a source that throws.
 *
 * Grows (growth rule 1): branch on it with an `else` and a defined fallback (for the host, treat an unknown outcome as
 * [Unrecognized]; see [Content] for when one can arrive). Its kinds are identities, so a new outcome is a new kind,
 * never a new field on an old one.
 */
sealed interface ReadResult {
    data class Ok(val content: Content) : ReadResult

    /** The content is gone from the source (deleted, withdrawn). */
    data object Gone : ReadResult

    /** The page isn't what the source expected for this address (the site changed, or a wrong page came). */
    data object Unrecognized : ReadResult

    /** The source's site wants the user signed in for this page. */
    data object NeedsSignIn : ReadResult

    /** The source can't serve it now (busy, down); worth trying again later. */
    data object Unavailable : ReadResult
}
