package com.geekinasuit.vellum.plugin

/**
 * The contract's pressure valve (growth rule 2): data a newer peer adds before the contract has a field for it, carried
 * through untouched by peers that don't know it. Keys are namespaced by their owner (`org.example.thing`), so two
 * owners can't collide; values are strings. A key that proves useful becomes a real field in a later contract version.
 *
 * Copied in; the host bounds sizes when it takes data in.
 */
class Extras(entries: Map<String, String> = emptyMap()) {
    val entries: Map<String, String> = entries.frozen()

    init {
        for (key in this.entries.keys) require(KEY.matches(key)) { "extras key must be namespaced like org.example.name: '$key'" }
    }

    operator fun get(key: String): String? = entries[key]

    override fun equals(other: Any?): Boolean = other is Extras && entries == other.entries

    override fun hashCode(): Int = entries.hashCode()

    /** Keys only: values may carry content. */
    override fun toString(): String = "Extras(keys=${entries.keys})"

    companion object {
        val NONE = Extras()

        /** Two or more dot-separated lowercase segments, each starting with a letter or digit. */
        private val KEY = Regex("[a-z0-9][a-z0-9_-]*(\\.[a-z0-9][a-z0-9_-]*)+")
    }
}
