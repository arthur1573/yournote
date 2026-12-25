package com.yournote.app

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * Segmented, resumable APK download with mirror fallback.
 *
 * Why not one connection: the published APK sits behind Cloudflare Pages static
 * hosting, and a 3 MB binary over a lossy mobile link regularly dies mid-stream.
 * A single stream can only restart from zero, so a dropped connection used to
 * throw away everything already received.
 *
 * Behaviour:
 *  - Ranges the file into 4 segments, downloads them in parallel.
 *  - Keeps each segment in its own `segN` file, so a killed process / dead
 *    network resumes from what is on disk, not from zero.
 *  - Rotates through the mirror list per attempt; a segment that keeps failing
 *    on one host moves to the next host and keeps its offset.
 *  - Merges, then verifies size and (when the build publishes one) SHA-256.
 *
 * Called from Dispatchers.IO. Returns the finished file, or null — partial
 * segments are left on disk on purpose so the next run can continue.
 */
object ApkDownloader {

    private const val SEGMENTS = 4
    private const val MIN_SEGMENTED = 1L * 1024 * 1024
    private const val CONNECT_TIMEOUT = 12_000
    private const val READ_TIMEOUT = 45_000
    private const val BLOCK = 256 * 1024
    private const val EMIT_EVERY = 512 * 1024

    private const val TARGET_NAME = "yournote-update.apk"
    private const val META_NAME = "download.state"

    private data class Probe(val ranged: Boolean, val total: Long)

    private data class Meta(val total: Long, val segCount: Int, val host: String)

    suspend fun download(
        context: Context,
        urls: List<String>,
        expectedSize: Long,
        expectedSha256: String,
        onProgress: (Long, Long) -> Unit
    ): File? = withContext(Dispatchers.IO) {
        if (urls.isEmpty()) return@withContext null
        val dir = File(context.cacheDir, "update").apply { mkdirs() }
        val target = File(dir, TARGET_NAME)
        val metaFile = File(dir, META_NAME)

        // Reuse a complete, already-verified APK from a previous check: the
        // same build's size and SHA-256 still match the published manifest, so
        // reopening the app or re-checking updates must not download it again.
        reuseExisting(target, expectedSize, expectedSha256)?.let { return@withContext it }

        val probe = probe(urls) ?: return@withContext null
        val total = if (probe.total > 0) probe.total else expectedSize
        if (total <= 0) return@withContext null

        // Segments are only reusable when they describe this exact byte length.
        // A new build (or a different mirror behind a redirect) invalidates them.
        val saved = readMeta(metaFile)
        val segCount = when {
            !probe.ranged -> 1
            total < MIN_SEGMENTED -> 1
            else -> SEGMENTS
        }
        if (saved == null || saved.total != total || saved.segCount != segCount) {
            clearParts(dir)
            writeMeta(metaFile, Meta(total, segCount, urls.first()))
        }
        target.delete()

        val done = AtomicLong(countExisting(dir, segCount))
        val emitted = AtomicLong(0)
        val cancelled = AtomicBoolean(false)

        fun emit(force: Boolean = false) {
            if (cancelled.get()) return
            val now = done.get()
            if (force || now - emitted.get() >= EMIT_EVERY) {
                emitted.set(now)
                onProgress(now, total)
            }
        }
        emit(true)

        try {
            coroutineScope {
                (0 until segCount).map { i ->
                    async(Dispatchers.IO) { segment(dir, i, segCount, total, urls, done, cancelled) { emit() } }
                }.awaitAll()
            }
        } catch (e: Exception) {
            cancelled.set(true)
            // Keep what arrived: the next attempt resumes from these segments.
            return@withContext null
        }

        merge(dir, segCount, target)
        emit(true)

        val sizeOk = target.length() == total
        val shaOk = if (expectedSha256.isBlank()) true else sha256(target).equals(expectedSha256, true)
        if (!sizeOk || !shaOk) {
            // A wrong-but-same-size file is the case SHA-256 exists for.
            clearParts(dir)
            metaFile.delete()
            target.delete()
            return@withContext null
        }

        clearParts(dir)
        metaFile.delete()
        target
    }

    /** Asks the first reachable host whether it honours byte ranges and how big the file is. */
    private fun probe(urls: List<String>): Probe? {
        for (url in urls) {
            try {
                val conn = open(url, 0, 0)
                val code = runCatching { conn.responseCode }.getOrDefault(-1)
                if (code == 206) {
                    val total = parseTotal(conn.getHeaderField("Content-Range"))
                    conn.disconnect()
                    if (total > 0) return Probe(true, total)
                } else if (code == 200) {
                    // Range ignored: the host will hand back the whole file.
                    val len = conn.contentLengthLong
                    conn.disconnect()
                    return Probe(false, len)
                } else {
                    conn.disconnect()
                }
            } catch (e: Exception) {
                // Try the next mirror.
            }
        }
        return null
    }

    private fun segment(
        dir: File,
        index: Int,
        segCount: Int,
        total: Long,
        urls: List<String>,
        done: AtomicLong,
        cancelled: AtomicBoolean,
        onTick: () -> Unit
    ) {
        val start = total * index / segCount
        val end = total * (index + 1) / segCount - 1
        val length = end - start + 1
        val part = File(dir, "seg$index")

        var have = if (part.length() in 0..length) part.length() else 0L
        if (have >= length) return

        val attempts = AtomicInteger(0)
        while (have < length) {
            if (cancelled.get()) return
            val url = urls[attempts.getAndIncrement() % urls.size]
            val attemptNo = attempts.get()
            try {
                if (attemptNo > urls.size * 2) throw IOException("all mirrors failed for seg $index")
                val conn = open(url, start + have, end)
                val code = conn.responseCode
                if (code == 200 && have > 0) {
                    // Host ignored Range; continuing would duplicate bytes.
                    conn.disconnect()
                    throw IOException("no range support")
                }
                if (code != 206 && code != 200) {
                    conn.disconnect()
                    throw IOException("http $code")
                }
                conn.inputStream.use { input ->
                    RandomAccessFile(part, "rw").use { raf ->
                        raf.seek(have)
                        val buf = ByteArray(BLOCK)
                        while (have < length && !cancelled.get()) {
                            val n = input.read(buf)
                            if (n < 0) break
                            val take = minOf(n.toLong(), length - have).toInt()
                            raf.write(buf, 0, take)
                            have += take
                            done.addAndGet(take.toLong())
                            onTick()
                        }
                    }
                }
                conn.disconnect()
                if (have < length) throw IOException("short read")
            } catch (e: Exception) {
                if (cancelled.get()) return
                // Resync with what landed on disk, then try the next mirror.
                have = if (part.length() in 0..length) part.length() else 0L
                if (attemptNo >= urls.size * 2) return
            }
        }
    }

    private fun open(url: String, start: Long, end: Long): HttpURLConnection {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.requestMethod = "GET"
        conn.connectTimeout = CONNECT_TIMEOUT
        conn.readTimeout = READ_TIMEOUT
        conn.instanceFollowRedirects = true
        conn.setRequestProperty("Range", "bytes=$start-$end")
        conn.setRequestProperty("Accept-Encoding", "identity")
        conn.setRequestProperty("Cache-Control", "no-cache")
        return conn
    }

    private fun parseTotal(contentRange: String?): Long {
        // "bytes 0-0/3263464"
        val slash = contentRange?.substringAfterLast('/')?.trim()
        return slash?.toLongOrNull() ?: 0
    }

    private fun countExisting(dir: File, segCount: Int): Long {
        var sum = 0L
        for (i in 0 until segCount) {
            sum += File(dir, "seg$i").length()
        }
        return sum
    }

    private fun merge(dir: File, segCount: Int, target: File) {
        FileOutputStream(target).use { out ->
            for (i in 0 until segCount) {
                File(dir, "seg$i").inputStream().use { it.copyTo(out, BLOCK) }
            }
        }
    }

    private fun clearParts(dir: File) {
        dir.listFiles()?.forEach { f ->
            if (f.name.startsWith("seg")) f.delete()
        }
    }

    /**
     * Return the existing target only when it matches the published build:
     * non-empty, size matches the manifest (when known), and SHA-256 matches
     * (when the build publishes one). A different or partial build fails the
     * check and falls through to a fresh download.
     */
    private fun reuseExisting(target: File, expectedSize: Long, expectedSha256: String): File? {
        if (!target.exists() || target.length() <= 0) return null
        if (expectedSize > 0 && target.length() != expectedSize) return null
        if (expectedSha256.isNotBlank() && !sha256(target).equals(expectedSha256, true)) return null
        return target
    }

    private fun readMeta(file: File): Meta? = try {
        if (!file.exists()) null else {
            val p = file.readText().split('\n')
            Meta(p[0].trim().toLong(), p[1].trim().toInt(), p.getOrElse(2) { "" })
        }
    } catch (e: Exception) {
        null
    }

    private fun writeMeta(file: File, meta: Meta) {
        runCatching {
            file.writeText("${meta.total}\n${meta.segCount}\n${meta.host}")
        }
    }

    private fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(1024 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}
