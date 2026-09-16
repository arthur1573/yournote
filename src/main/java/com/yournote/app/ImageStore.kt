package com.yournote.app

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.MediaStore
import java.io.File

/**
 * Image attachments for notes.
 *
 * A note's content stores images as inline marks like `[img:img_1234_5678.jpg]`.
 * The actual files live in the app-private `files/images` directory. Marks are
 * short on purpose so they do not bloat the plain-text content field.
 */
object ImageStore {

    const val MARK_PATTERN = "\\[img:([^\\]]+)\\]"
    val MARK_REGEX = Regex(MARK_PATTERN)

    fun imagesDir(context: Context): File =
        File(context.filesDir, "images").apply { mkdirs() }

    fun imageFile(context: Context, fileName: String): File =
        File(imagesDir(context), fileName)

    /** Returns the file name of the newly stored image, or null on failure.
     *  When E2EE is active the JPEG is stored encrypted (AES-GCM); otherwise
     *  it is stored as a plain JPEG, so both states are transparent here. */
    fun saveImage(context: Context, uri: Uri): String? {
        return try {
            val fileName = "img_${System.currentTimeMillis()}_${(1000..9999).random()}.jpg"
            val outFile = imageFile(context, fileName)
            val bitmap = decodeSampled(uri, context, maxDim = 2048)
            val plain = File(context.cacheDir, "img_plain_$fileName")
            plain.outputStream().use { os ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 85, os)
            }
            if (!bitmap.isRecycled) bitmap.recycle()
            if (E2eeManager.isUnlocked()) {
                if (E2eeManager.encryptFile(plain, outFile)) {
                    plain.delete()
                } else {
                    plain.renameTo(outFile)
                }
            } else {
                plain.renameTo(outFile)
            }
            fileName
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Photo URIs from the media store, newest first. The result respects the
     * granted photo permission: full access lists every photo, limited access
     * lists only the photos the user picked. May throw SecurityException when
     * no photo permission is granted; callers handle it.
     */
    fun queryImageUris(context: Context): List<Uri> {
        val uris = mutableListOf<Uri>()
        val projection = arrayOf(MediaStore.Images.Media._ID)
        val sortOrder = "${MediaStore.Images.Media.DATE_ADDED} DESC"
        context.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            projection, null, null, sortOrder
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            while (cursor.moveToNext()) {
                uris.add(
                    ContentUris.withAppendedId(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        cursor.getLong(idColumn)
                    )
                )
            }
        }
        return uris
    }

    /** Encrypts every plain image file in the images dir in place (E2EE
     *  migration). Plain files are replaced by their encrypted form. */
    fun encryptAllImages(context: Context): Int {
        var count = 0
        val dir = imagesDir(context)
        dir.listFiles()?.forEach { f ->
            if (f.isFile && !E2eeManager.isEncryptedImage(f)) {
                val tmp = File(dir, f.name + ".enc")
                if (E2eeManager.encryptFile(f, tmp)) {
                    if (f.delete() && tmp.renameTo(f)) count++
                    else tmp.delete()
                }
            }
        }
        return count
    }

    /** Decrypts every encrypted image file back to plain JPEG (E2EE
     *  disable migration). */
    fun decryptAllImages(context: Context): Int {
        var count = 0
        val dir = imagesDir(context)
        dir.listFiles()?.forEach { f ->
            if (f.isFile && E2eeManager.isEncryptedImage(f)) {
                val tmp = File(dir, f.name + ".dec")
                if (E2eeManager.decryptFile(f, tmp)) {
                    if (f.delete() && tmp.renameTo(f)) count++
                    else tmp.delete()
                }
            }
        }
        return count
    }

    /** All file names referenced by [content]'s image marks, in order. */
    fun extractImageNames(content: String): List<String> =
        MARK_REGEX
            .findAll(content)
            .map { it.value.substring(5, it.value.length - 1) }
            .toList()

    /** Removes image marks and inline formatting markers (used for list previews). */
    fun cleanContent(content: String): String =
        stripInlineMarkdown(content.replace(MARK_REGEX, ""))

    /** Replaces image marks with equal-length spaces so match indexes stay aligned. */
    fun maskImageMarks(content: String): String =
        content.replace(MARK_REGEX) { " ".repeat(it.value.length) }

    /** Small thumbnail bitmap (sampled), or null if the file is missing/broken. */
    fun loadThumbnail(file: File): Bitmap? =
        decodeFileSampled(file, maxDim = 320)

    /** Full-size bitmap for the viewer (capped at 2048px to bound memory). */
    fun loadFull(file: File): Bitmap? =
        decodeFileSampled(file, maxDim = 2048)

    private fun decodeFileSampled(file: File, maxDim: Int): Bitmap? {
        if (!file.exists()) return null
        return try {
            // Decrypt encrypted images to a temp file before decoding; plain
            // legacy images are decoded directly.
            val tmp = if (E2eeManager.isEncryptedImage(file)) {
                val t = File(file.parentFile, file.name + ".dec")
                if (E2eeManager.decryptFile(file, t)) t else null
            } else null
            val src = tmp ?: file
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(src.absolutePath, bounds)
            var sample = 1
            while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
                sample *= 2
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                tmp?.delete()
                return null
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp = BitmapFactory.decodeFile(src.absolutePath, opts)
            tmp?.delete()
            bmp
        } catch (e: Exception) {
            null
        }
    }

    private fun decodeSampled(uri: Uri, context: Context, maxDim: Int): Bitmap {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            ?: Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
    }
}
