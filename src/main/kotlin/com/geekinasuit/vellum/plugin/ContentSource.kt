package com.geekinasuit.vellum.plugin

/**
 * The installed, signed unit: one package, one API version range, one or more sources. Vellum's built-in sources form
 * one internal plugin, so compiled-in and installed sources register the same way.
 */
interface VellumPlugin {
    /** The Android package name; a plugin source's id is derived from it ([SourceIds.hashed]). */
    val packageName: String
    val apiRange: ApiVersionRange
    val sources: List<ContentSource>
}

/**
 * One source of content. It never fetches, never stores, never sees another source's data: it says what a URL means,
 * what to fetch for an address, and what a fetched page holds. Everything it returns is data the host validates.
 */
interface ContentSource {
    /** Who the source is ([SourceDescriptor.id]) and what it offers. The host reads it once, at registration. */
    val descriptor: SourceDescriptor

    /**
     * What [url] points at in this source, or null if it isn't this source's. An [Address.OnSite] is taken as null: a
     * page the source reads nothing from.
     */
    fun addressOf(url: String): Address?

    /** What the host should fetch for [address]. */
    fun requestFor(address: Address): Request

    /** What [fetched], the page fetched for [address], holds. */
    fun read(address: Address, fetched: Fetched): ReadResult

    /**
     * Where browsing the source's works starts, when it has a list of them; null, the default, for none. Not
     * [Address.Home]: that is the website's start page, where signing in lands.
     */
    val worksList: Address.WorksListAt? get() = null
}

/** The plugin API versions a plugin works with: it targets [target] and still accepts back to [oldest]. */
class ApiVersionRange(val oldest: Int, val target: Int) {
    init {
        require(oldest >= 1) { "API versions start at 1" }
        require(oldest <= target) { "oldest ($oldest) must not be after target ($target)" }
    }

    operator fun contains(version: Int): Boolean = version in oldest..target

    override fun equals(other: Any?): Boolean = other is ApiVersionRange && oldest == other.oldest && target == other.target

    override fun hashCode(): Int = listOf(oldest, target).hashCode()

    override fun toString(): String = "ApiVersionRange(oldest=$oldest, target=$target)"
}
