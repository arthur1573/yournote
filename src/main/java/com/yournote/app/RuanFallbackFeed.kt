package com.yournote.app

/**
 * Fallback mirror for the 阮一峰 blog, relayed through a Pages function.
 *
 * FeedBurner is blocked on the device network, so the edge fetches the RSS
 * and this source hands it to the existing FeedImport dedupe ledger. It is
 * kept only as a backup channel; the primary source pulls the blog's atom.xml
 * directly. Article de-dup keys on the link, so the two never duplicate.
 *
 * The relay address is an internal routing/dedupe key only: it is never shown
 * in the subscription list.
 */
object RuanFallbackFeed {

    const val TITLE = "阮一峰（备用）"
    /** Relay endpoint the preset feed fetches through; also its routing key. */
    const val URL = "https://yournote-apk.pages.dev/api/ruan-fallback"

    /** True when [url] is this fallback preset feed. */
    fun matches(url: String): Boolean =
        url.trim().equals(URL, ignoreCase = true)
}
