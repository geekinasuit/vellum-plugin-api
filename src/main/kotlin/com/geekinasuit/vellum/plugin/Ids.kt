package com.geekinasuit.vellum.plugin

/**
 * Names a work across sources: [source] is the source's id (1..32 of `a-z`, `0-9`, `-`; a plugin's comes from
 * [SourceIds.hashed]), [ref] how that source finds the work again, opaque to the host. Compared by exact bytes: a
 * source whose references have several spellings settles on one before making the id ([RefScheme.canonicalRefs]).
 * No length cap here; storage formats set their own.
 *
 * A data class on purpose (growth rule 2's identity exemption): its two fields are the identity and never grow.
 */
data class WorkId(val source: String, val ref: String) {
    init {
        require(isSource(source)) { "WorkId source must be 1..32 of [a-z0-9-], was '$source'" }
        require(ref.isNotBlank()) { "WorkId ref must not be blank" }
        requireOneSpelling(ref, "WorkId ref")
    }

    companion object {
        private val SOURCE = Regex("[a-z0-9-]{1,32}")

        /** Whether [source] is a well-formed [WorkId.source]. */
        fun isSource(source: String): Boolean = SOURCE.matches(source)
    }
}

/**
 * One part of a work as its source names it: a page number, an entry's path, a section anchor. Opaque to the host, which
 * stores and compares it but never parses it. At most [MAX_BYTES] bytes of UTF-8.
 *
 * A plain class, not a Kotlin value class (growth rule 2): value-class parameters mangle the names of every constructor
 * and getter that takes them, which a rename then breaks and Java callers can't use.
 */
class PartRef(val value: String) {
    init {
        require(value.isNotBlank()) { "PartRef must not be blank" }
        requireOneSpelling(value, "PartRef")
        require(value.encodeToByteArray().size <= MAX_BYTES) { "PartRef must be at most $MAX_BYTES bytes of UTF-8" }
    }

    override fun equals(other: Any?): Boolean = other is PartRef && value == other.value

    override fun hashCode(): Int = value.hashCode()

    override fun toString(): String = "PartRef($value)"

    companion object {
        const val MAX_BYTES = 128
    }
}

/** A copy no caller can change (`toList`/`toMap` can hand back a mutable collection). */
internal fun <T> List<T>.frozen(): List<T> = java.util.Collections.unmodifiableList(ArrayList(this))

internal fun <T> Set<T>.frozen(): Set<T> = java.util.Collections.unmodifiableSet(LinkedHashSet(this))

internal fun <K, V> Map<K, V>.frozen(): Map<K, V> = java.util.Collections.unmodifiableMap(LinkedHashMap(this))

/** No padding around it, no control characters, valid Unicode: one spelling per reference. */
internal fun requireOneSpelling(value: String, what: String) {
    require(value == value.trim()) { "$what must not start or end with whitespace" }
    require(value.none { it.isISOControl() }) { "$what must not contain control characters" }
    try {
        value.encodeToByteArray(throwOnInvalidSequence = true)
    } catch (e: CharacterCodingException) {
        throw IllegalArgumentException("$what is not valid Unicode", e)
    }
}
