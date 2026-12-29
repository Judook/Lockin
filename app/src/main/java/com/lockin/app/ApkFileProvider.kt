package com.lockin.app

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import java.io.File
import java.io.FileNotFoundException

/**
 * Zero-dependency ContentProvider that securely shares downloaded update APKs
 * from cacheDir/updates/ with Android's PackageInstaller.
 */
class ApkFileProvider : ContentProvider() {
    companion object {
        const val AUTHORITY = "com.lockin.app.apkprovider"

        fun updatesDir(c: Context): File = File(c.cacheDir, "updates").apply { mkdirs() }

        fun uriFor(c: Context, apkFile: File): Uri {
            return Uri.Builder()
                .scheme("content")
                .authority(AUTHORITY)
                .appendPath(apkFile.name)
                .build()
        }
    }

    override fun onCreate(): Boolean = true

    private fun resolveSafeApk(uri: Uri): File? {
        val ctx = context ?: return null
        val name = uri.lastPathSegment ?: return null
        if (name.contains("/") || name.contains("\\") || name.contains("..") || !name.endsWith(".apk", ignoreCase = true)) {
            return null
        }
        val dir = updatesDir(ctx).canonicalFile
        val target = File(dir, name).canonicalFile
        if (target.parentFile != dir || !target.exists() || !target.isFile) return null
        return target
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val target = resolveSafeApk(uri) ?: throw FileNotFoundException("APK not found: $uri")
        return ParcelFileDescriptor.open(target, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun getType(uri: Uri): String = "application/vnd.android.package-archive"

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? {
        val target = resolveSafeApk(uri) ?: return null
        val cols = projection ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        val cursor = MatrixCursor(cols, 1)
        val row = Array<Any?>(cols.size) { null }
        for (i in cols.indices) {
            when (cols[i]) {
                OpenableColumns.DISPLAY_NAME -> row[i] = target.name
                OpenableColumns.SIZE -> row[i] = target.length()
            }
        }
        cursor.addRow(row)
        return cursor
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0
}
