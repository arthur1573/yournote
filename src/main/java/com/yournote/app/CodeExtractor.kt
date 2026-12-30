package com.yournote.app

/**
 * Verification-code extraction, ported from the standalone Gmail monitor
 * script. Pure functions over plain text so the patterns can be unit-tested
 * without a mailbox or network.
 */
object CodeExtractor {

    data class Hit(val code: String, val context: String)

    private val PATTERNS = listOf(
        Regex(
            "(?:verification code|security code|2fa(?:\\s*verification)?\\s*code|backup code|" +
                "device verification code|device code|sign[ -]?in code)\\s*[:：]\\s*" +
                "([0-9]{4,8}|[A-Z][A-Z0-9]{5,9})\\b",
            RegexOption.IGNORE_CASE
        ),
        Regex("\\bcode\\s*(?:[:：]|is)\\s*([0-9]{4,8})\\b", RegexOption.IGNORE_CASE),
        Regex("\\((\\d{4,8})\\)"),
        Regex(
            "(?:2fa\\s*backup code|backup code)\\s*[:：]\\s*([A-Z0-9]{8,16})\\b",
            RegexOption.IGNORE_CASE
        ),
        Regex("otp=([a-z]+-[a-z]+-[a-z]+-[a-z]+)", RegexOption.IGNORE_CASE),
    )

    // The bracketed-number pattern only matches when the nearby text already
    // mentions a code/verification/password/otp context, so a bare phone
    // number or postal code is not mistaken for a one-time code.
    private val BRACKET_CONTEXT = Regex("code|verif|pass|otp", RegexOption.IGNORE_CASE)
    private val BRACKET_PATTERN = PATTERNS[2]

    /**
     * Scan [text] for one-time codes and their surrounding context.
     * Each code is reported at most once; context is a whitespace-collapsed
     * window around the match.
     */
    fun extractCodes(text: String): List<Hit> {
        val results = mutableListOf<Hit>()
        val seen = HashSet<String>()
        PATTERNS.forEach { pat ->
            pat.findAll(text).forEach { mt ->
                val tok = mt.groupValues[1].trim().trim('(', ')', ' ', '　')
                if (tok.length !in 4..16) return@forEach
                if (tok in seen) return@forEach
                if (pat === BRACKET_PATTERN) {
                    val lo = maxOf(0, mt.range.first - 80)
                    val hi = minOf(text.length, mt.range.last + 40)
                    val ctx = text.substring(lo, hi).lowercase()
                    if (!BRACKET_CONTEXT.containsMatchIn(ctx)) return@forEach
                }
                seen.add(tok)
                val lo = maxOf(0, mt.range.first - 130)
                val hi = minOf(text.length, mt.range.last + 70)
                val ctx = text.substring(lo, hi).replace(Regex("\\s+"), " ").trim()
                results.add(Hit(tok, ctx))
            }
        }
        return results
    }
}
