package com.nghiaboard.ime

import android.Manifest
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.provider.MediaStore
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.inputmethod.EditorInfoCompat
import androidx.core.view.inputmethod.InputConnectionCompat
import androidx.core.view.inputmethod.InputContentInfoCompat
import java.io.File
import java.io.FileOutputStream

data class RecentMediaItem(
    val id: Long,
    val uri: Uri,
    val displayName: String,
    val isScreenshot: Boolean,
    val dateAddedSec: Long
)

object MediaAndStickerHelper {

    fun hasMediaPermission(ctx: Context): Boolean {
        val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_IMAGES
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        return ContextCompat.checkSelfPermission(ctx, perm) == PackageManager.PERMISSION_GRANTED
    }

    fun hasMicPermission(ctx: Context): Boolean =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    fun hasContactsPermission(ctx: Context): Boolean =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    fun queryRecentImages(ctx: Context, limit: Int = 12): List<RecentMediaItem> {
        if (!hasMediaPermission(ctx)) return emptyList()
        val result = mutableListOf<RecentMediaItem>()
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.DATE_ADDED,
            MediaStore.Images.Media.BUCKET_DISPLAY_NAME
        )
        val sortOrder = "${MediaStore.Images.Media.DATE_ADDED} DESC"
        try {
            ctx.contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
                val bucketCol = cursor.getColumnIndex(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
                while (cursor.moveToNext() && result.size < limit) {
                    val id = cursor.getLong(idCol)
                    val name = cursor.getString(nameCol) ?: "image.jpg"
                    val dateSec = cursor.getLong(dateCol)
                    val bucket = if (bucketCol >= 0) cursor.getString(bucketCol).orEmpty() else ""
                    val isShot = bucket.contains("screenshot", ignoreCase = true) ||
                        name.contains("screenshot", ignoreCase = true) ||
                        bucket.contains("chụp", ignoreCase = true)
                    val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
                    result.add(RecentMediaItem(id, uri, name, isShot, dateSec))
                }
            }
        } catch (_: Exception) {
        }
        return result
    }

    fun loadThumbnail(ctx: Context, uri: Uri, maxDim: Int = 220): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            ctx.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun copyUriToShareableFile(ctx: Context, uri: Uri): File? {
        return try {
            val dir = File(ctx.cacheDir, "ime_media").apply { mkdirs() }
            // Keep cache tidy (max 15 temp files)
            dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(15)?.forEach { it.delete() }
            val outFile = File(dir, "share_${System.currentTimeMillis()}.png")
            val bmp = loadThumbnail(ctx, uri, 1280) ?: return null
            FileOutputStream(outFile).use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            bmp.recycle()
            outFile
        } catch (_: Exception) {
            null
        }
    }

    fun getFileProviderUri(ctx: Context, file: File): Uri =
        FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)

    /**
     * Sends an image or custom sticker directly into the active app via Android's commitContent API.
     * Falls back to copying image URI into system Clipboard if the target app doesn't accept rich media.
     */
    fun commitImageToEditor(
        ctx: Context,
        ic: InputConnection?,
        editorInfo: EditorInfo?,
        file: File,
        label: String = "NghiaBoard Image"
    ): Boolean {
        if (ic == null || editorInfo == null || !file.exists()) return false
        val contentUri = try {
            getFileProviderUri(ctx, file)
        } catch (_: Exception) {
            return false
        }
        val mimeTypes = EditorInfoCompat.getContentMimeTypes(editorInfo)
        val supportsPng = mimeTypes.any {
            ClipDescription.compareMimeTypes(it, "image/png") ||
                ClipDescription.compareMimeTypes(it, "image/*")
        }
        if (supportsPng) {
            val desc = ClipDescription(label, arrayOf("image/png"))
            val info = InputContentInfoCompat(contentUri, desc, null)
            val flags = InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION
            if (InputConnectionCompat.commitContent(ic, editorInfo, info, flags, null)) {
                return true
            }
        }
        // Fallback: copy image URI to system clipboard so user can paste anywhere
        copyFileUriToClipboard(ctx, file, label)
        return false
    }

    fun commitGalleryUriToEditor(
        ctx: Context,
        ic: InputConnection?,
        editorInfo: EditorInfo?,
        galleryUri: Uri,
        label: String = "Ảnh từ NghiaBoard"
    ): Boolean {
        val shareFile = copyUriToShareableFile(ctx, galleryUri) ?: return false
        return commitImageToEditor(ctx, ic, editorInfo, shareFile, label)
    }

    fun copyFileUriToClipboard(ctx: Context, file: File, label: String = "NghiaBoard Image"): Boolean {
        return try {
            val uri = getFileProviderUri(ctx, file)
            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
            val clip = ClipData.newUri(ctx.contentResolver, label, uri)
            cm.setPrimaryClip(clip)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun copyGalleryImageToClipboard(ctx: Context, galleryUri: Uri): Boolean {
        val shareFile = copyUriToShareableFile(ctx, galleryUri) ?: return false
        return copyFileUriToClipboard(ctx, shareFile, "Ảnh sao chép")
    }

    // ---- Custom Stickers ----
    fun getStickersDir(ctx: Context): File = File(ctx.filesDir, "custom_stickers").apply { mkdirs() }

    fun listCustomStickers(ctx: Context): List<File> =
        getStickersDir(ctx).listFiles()
            ?.filter { it.isFile && (it.name.endsWith(".png") || it.name.endsWith(".webp")) }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()

    fun addCustomStickerFromUri(ctx: Context, uri: Uri): File? {
        return try {
            val bmp = loadThumbnail(ctx, uri, 512) ?: return null
            val outFile = File(getStickersDir(ctx), "sticker_${System.currentTimeMillis()}.png")
            FileOutputStream(outFile).use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            bmp.recycle()
            outFile
        } catch (_: Exception) {
            null
        }
    }

    fun deleteSticker(file: File) {
        try { file.delete() } catch (_: Exception) {}
    }

    // ---- Contacts Loader (only when user enables toggle & grants permission) ----
    fun loadContactFirstNames(ctx: Context, limit: Int = 150): List<String> {
        if (!hasContactsPermission(ctx)) return emptyList()
        val names = LinkedHashSet<String>()
        try {
            ctx.contentResolver.query(
                ContactsContract.Contacts.CONTENT_URI,
                arrayOf(ContactsContract.Contacts.DISPLAY_NAME_PRIMARY),
                null,
                null,
                null
            )?.use { cursor ->
                val col = cursor.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME_PRIMARY)
                while (cursor.moveToNext() && names.size < limit) {
                    val full = if (col >= 0) cursor.getString(col).orEmpty().trim() else ""
                    if (full.length >= 2) {
                        names.add(full)
                        full.split(" ").filter { it.length >= 2 }.forEach { names.add(it) }
                    }
                }
            }
        } catch (_: Exception) {
        }
        return names.toList()
    }
}
