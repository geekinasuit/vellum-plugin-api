package com.geekinasuit.vellum.plugin

import java.security.MessageDigest
import java.text.Normalizer

/**
 * A plugin source's id, derived from its Android package name and an optional source name:
 *
 * `p-` + 26 characters of lowercase RFC 4648 base32 (`a-z2-7`, no padding) of the first 130 bits of SHA-256 over the
 * package name in UTF-8, followed, when there is a source name, by a 0x00 byte and the source name in UTF-8.
 *
 * 28 ASCII bytes, a well-formed [WorkId.source], within the 32 bytes the host's sync format allows. Frozen: works and sync records are stored
 * under it, so any change here orphans them. Inputs are checked rather than normalized, so one source can't get two
 * ids from two spellings: the package name follows Android's package name rules, and the source name has one spelling
 * (trimmed, no control characters, Unicode NFC).
 */
object SourceIds {
    private const val PREFIX = "p-"
    private const val BITS = 130
    private const val ALPHABET = "abcdefghijklmnopqrstuvwxyz234567"

    /** Android's package name rule: two or more dot-separated segments, each a letter then letters, digits or `_`. */
    private val PACKAGE = Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+")

    fun hashed(packageName: String, sourceName: String? = null): String {
        require(PACKAGE.matches(packageName)) { "not an Android package name: '$packageName'" }
        if (sourceName != null) {
            require(sourceName.isNotBlank()) { "source name, when given, must not be blank" }
            requireOneSpelling(sourceName, "source name")
            require(Normalizer.isNormalized(sourceName, Normalizer.Form.NFC)) { "source name must be in Unicode NFC" }
        }
        val input = if (sourceName == null) packageName.encodeToByteArray()
        else packageName.encodeToByteArray() + byteArrayOf(0) + sourceName.encodeToByteArray()
        val digest = MessageDigest.getInstance("SHA-256").digest(input)
        val out = StringBuilder(PREFIX)
        for (group in 0 until BITS / 5) {
            var v = 0
            for (b in 0 until 5) v = (v shl 1) or bit(digest, group * 5 + b)
            out.append(ALPHABET[v])
        }
        return out.toString()
    }

    /** Whether [id] has the form [hashed] gives: a plugin source's id, never a built-in's. */
    fun isHashed(id: String): Boolean = HASHED.matches(id)

    private val HASHED = Regex("$PREFIX[$ALPHABET]{${BITS / 5}}")

    private fun bit(bytes: ByteArray, i: Int): Int = (bytes[i / 8].toInt() shr (7 - i % 8)) and 1
}
