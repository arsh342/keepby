package com.arsh.keepby.data.remote

import java.util.Locale

/**
 * Codec for storing a retailer's alias list in a single Room text column and for
 * deriving the effective alias set used by the OCR parser.
 *
 * Storage format: aliases joined with "," (aliases come from retailers.json and
 * never contain commas; blank entries are dropped). Decoding tolerates both
 * commas and newlines so legacy/manual values still parse.
 */
object RetailerRuleAliases {

    fun encode(aliases: List<String>): String =
        aliases.map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase(Locale.ROOT) }
            .joinToString(",")

    fun decode(stored: String?): List<String> =
        stored.orEmpty()
            .split(',', '\n')
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase(Locale.ROOT) }

    /**
     * Aliases the parser should match against: stored aliases first, then the
     * display name, then the merchant key with underscores spaced out. Rows
     * seeded before the aliases column existed (blank stored value) therefore
     * still match on display name / spaced key.
     */
    fun effective(storedAliases: String?, displayName: String, merchantKey: String): List<String> =
        (decode(storedAliases) + displayName.trim() + merchantKey.replace('_', ' ').trim())
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase(Locale.ROOT) }
}
