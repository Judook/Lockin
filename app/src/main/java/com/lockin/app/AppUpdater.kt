package com.lockin.app

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * In-app GitHub Releases updater for Judook/Lockin.
 * Checks latest release in background on app open, prompts with a matte-dark dialog,
 * downloads the signed APK in-app with live progress, and launches Android's installer directly.
 */
object AppUpdater {
    const val REPO = "Judook/Lockin"
    private const val LATEST_API_URL = "https://api.github.com/repos/$REPO/releases/latest"

    data class ReleaseInfo(
        val tagName: String,
        val releaseName: String,
        val buildCode: Int,
        val apkName: String,
        val downloadUrl: String,
        val notes: String
    )

    @Volatile var latestAvailable: ReleaseInfo? = null
    @Volatile private var lastCheckMs = 0L
    @Volatile private var checkingNow = false
    @Volatile private var dismissedTag: String? = null
    @Volatile private var pendingInstallFile: File? = null
    private const val AUTO_CHECK_COOLDOWN_MS = 2 * 60_000L

    private val mainHandler = Handler(Looper.getMainLooper())

    fun currentVersionCode(c: Context): Int {
        return try {
            val pi = c.packageManager.getPackageInfo(c.packageName, 0)
            if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode.toInt()
            else @Suppress("DEPRECATION") pi.versionCode
        } catch (_: Exception) {
            0
        }
    }

    fun currentVersionName(c: Context): String {
        return try {
            c.packageManager.getPackageInfo(c.packageName, 0).versionName ?: Changelog.LATEST_VERSION
        } catch (_: Exception) {
            Changelog.LATEST_VERSION
        }
    }

    private fun extractBuildCode(tagName: String, apkName: String): Int {
        val rx = Regex("""(?:^|[-_.\s])(?:b|build[-_ ]?)(\d+)\b""", RegexOption.IGNORE_CASE)
        rx.find(tagName)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
        rx.find(apkName.removeSuffix(".apk"))?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
        return 0
    }

    private fun parseVersionTuple(raw: String): List<Int> {
        val clean = raw.trim().lowercase().removePrefix("v").substringBefore("-").substringBefore(" ")
        return clean.split(".").mapNotNull { it.toIntOrNull() }
    }

    private fun isSemverNewer(remote: String, local: String): Boolean {
        val r = parseVersionTuple(remote)
        val l = parseVersionTuple(local)
        if (r.isEmpty() || l.isEmpty()) return false
        val maxLen = maxOf(r.size, l.size)
        for (i in 0 until maxLen) {
            val rv = r.getOrElse(i) { 0 }
            val lv = l.getOrElse(i) { 0 }
            if (rv != lv) return rv > lv
        }
        return false
    }

    fun isNewer(c: Context, info: ReleaseInfo): Boolean {
        val curCode = currentVersionCode(c)
        if (info.buildCode > 0 && curCode > 0) {
            return info.buildCode > curCode
        }
        return isSemverNewer(info.tagName, currentVersionName(c))
    }

    fun resetDismissedOnFreshLaunch() {
        dismissedTag = null
        lastCheckMs = 0L
    }

    fun shouldAutoPrompt(info: ReleaseInfo): Boolean = dismissedTag != info.tagName

    fun markDismissed(info: ReleaseInfo) {
        dismissedTag = info.tagName
    }

    /**
     * Checks GitHub Releases for a newer APK on a background thread.
     * Automatically re-checks on every fresh launch and whenever the app is reopened after a short cooldown.
     */
    fun checkForUpdate(
        c: Context,
        manual: Boolean = false,
        force: Boolean = false,
        onResult: (update: ReleaseInfo?, error: String?) -> Unit
    ) {
        val now = System.currentTimeMillis()
        if (!manual && !force && lastCheckMs > 0L && (now - lastCheckMs) < AUTO_CHECK_COOLDOWN_MS) {
            onResult(latestAvailable, null)
            return
        }
        if (checkingNow) return
        checkingNow = true
        lastCheckMs = now

        val appCtx = c.applicationContext
        Thread {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(LATEST_API_URL).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 9000
                    readTimeout = 9000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "LockIn-Android-App")
                }
                val code = conn.responseCode
                if (code == 404) {
                    latestAvailable = null
                    mainHandler.post { onResult(null, null) }
                    return@Thread
                }
                if (code !in 200..299) {
                    mainHandler.post { onResult(null, "Update check failed (HTTP $code)") }
                    return@Thread
                }
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val root = JSONObject(body)
                val tagName = root.optString("tag_name", "").trim()
                val releaseName = root.optString("name", "").trim().ifEmpty { tagName.ifEmpty { "New Update" } }
                val notes = root.optString("body", "").trim()
                val assets = root.optJSONArray("assets")

                var apkName = ""
                var downloadUrl = ""
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val a = assets.optJSONObject(i) ?: continue
                        val name = a.optString("name", "")
                        val url = a.optString("browser_download_url", "")
                        if (name.endsWith(".apk", ignoreCase = true) && url.startsWith("https://")) {
                            apkName = name
                            downloadUrl = url
                            break
                        }
                    }
                }

                if (downloadUrl.isEmpty()) {
                    latestAvailable = null
                    mainHandler.post { onResult(null, null) }
                    return@Thread
                }

                val buildCode = extractBuildCode(tagName, apkName)
                val info = ReleaseInfo(
                    tagName = tagName,
                    releaseName = releaseName,
                    buildCode = buildCode,
                    apkName = apkName,
                    downloadUrl = downloadUrl,
                    notes = notes
                )
                val newer = isNewer(appCtx, info)
                latestAvailable = if (newer) info else null
                mainHandler.post { onResult(if (newer) info else null, null) }
            } catch (_: Exception) {
                mainHandler.post { onResult(null, "Could not reach GitHub. Check your internet connection.") }
            } finally {
                checkingNow = false
                try { conn?.disconnect() } catch (_: Exception) { }
            }
        }.start()
    }

    /** Displays the matte-dark "Update Available" dialog with Update Now / Later choices. */
    @Volatile private var activeDialog: Dialog? = null

    fun showUpdateDialog(activity: Activity, info: ReleaseInfo, onDismissed: (() -> Unit)? = null) {
        if (activity.isFinishing || activity.isDestroyed) return
        if (activeDialog?.isShowing == true) return
        val dp = { v: Int -> UiTheme.dp(activity, v) }

        val dialog = Dialog(activity)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val card = UiTheme.card(activity, bg = UiTheme.SURFACE, stroke = UiTheme.STROKE).apply {
            setPadding(dp(22), dp(22), dp(22), dp(20))
        }
        val eyebrow = UiTheme.bodyText(activity, "LOCKIN  •  UPDATE AVAILABLE", secondary = true, sizeSp = 11.5f).apply {
            letterSpacing = 0.10f
            setTextColor(UiTheme.accent(activity))
        }
        val title = TextView(activity).apply {
            text = info.releaseName
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 21f)
            setTextColor(UiTheme.TEXT_PRIMARY)
            tag = "bold"
            typeface = UiTheme.typeface(activity, true)
            setPadding(0, dp(6), 0, dp(6))
        }
        val meta = UiTheme.bodyText(
            activity,
            "Installed: ${currentVersionName(activity)} (Build ${currentVersionCode(activity)})\n" +
                "Latest: ${info.tagName}  •  Updates in-place with all settings kept.",
            secondary = true,
            sizeSp = 12.5f
        ).apply { setPadding(0, 0, 0, dp(10)) }

        card.addView(eyebrow)
        card.addView(title)
        card.addView(meta)

        if (info.notes.isNotBlank()) {
            val cleanNotes = info.notes.take(450) + if (info.notes.length > 450) "…" else ""
            val notesBox = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = UiTheme.cardDrawable(activity, bg = UiTheme.SURFACE_ALT, stroke = UiTheme.STROKE_SOFT, radiusDp = 12)
                setPadding(dp(12), dp(10), dp(12), dp(10))
            }
            notesBox.addView(UiTheme.bodyText(activity, cleanNotes, secondary = true, sizeSp = 12.5f))
            card.addView(notesBox, UiTheme.fullWidthLp(activity, topMarginDp = 2))
        }

        val laterBtn = UiTheme.pillButton(activity, "Later", UiTheme.PillStyle.SECONDARY) {
            markDismissed(info)
            dialog.dismiss()
            onDismissed?.invoke()
        }
        val updateBtn = UiTheme.pillButton(activity, "Update Now", UiTheme.PillStyle.PRIMARY) {
            dialog.dismiss()
            startDownloadAndInstall(activity, info)
        }
        card.addView(UiTheme.buttonRow(activity, laterBtn, updateBtn, topMarginDp = 16))

        val wrap = ScrollView(activity).apply {
            setPadding(dp(18), dp(18), dp(18), dp(18))
            addView(card)
        }
        dialog.setContentView(wrap)
        dialog.setOnDismissListener { if (activeDialog === dialog) activeDialog = null }
        activeDialog = dialog
        dialog.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        dialog.show()
    }

    fun startDownloadAndInstall(activity: Activity, info: ReleaseInfo) {
        if (activity.isFinishing || activity.isDestroyed) return
        val dp = { v: Int -> UiTheme.dp(activity, v) }
        val acc = UiTheme.accent(activity)

        val dialog = Dialog(activity)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(false)

        val card = UiTheme.card(activity, bg = UiTheme.SURFACE, stroke = UiTheme.STROKE).apply {
            setPadding(dp(22), dp(22), dp(22), dp(20))
        }
        card.addView(UiTheme.sectionTitle(activity, "Downloading Update"))
        val statusTv = UiTheme.bodyText(activity, "Connecting to GitHub…", secondary = true, sizeSp = 13.5f).apply {
            setPadding(0, 0, 0, dp(12))
        }
        card.addView(statusTv)

        val track = FrameLayout(activity).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(UiTheme.SURFACE_ALT)
                cornerRadius = dp(99).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(8))
        }
        val fill = View(activity).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(acc)
                cornerRadius = dp(99).toFloat()
            }
            pivotX = 0f
            scaleX = 0.02f
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        track.addView(fill)
        card.addView(track)

        var cancelled = false
        val cancelBtn = UiTheme.pillButton(activity, "Cancel", UiTheme.PillStyle.SECONDARY, compact = true) {
            cancelled = true
            dialog.dismiss()
        }
        card.addView(cancelBtn, UiTheme.fullWidthLp(activity, topMarginDp = 16))

        val wrap = FrameLayout(activity).apply {
            setPadding(dp(20), dp(20), dp(20), dp(20))
            addView(card)
        }
        dialog.setContentView(wrap)
        dialog.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        dialog.show()

        val appCtx = activity.applicationContext
        Thread {
            var conn: HttpURLConnection? = null
            var outFile: File? = null
            try {
                val dir = ApkFileProvider.updatesDir(appCtx)
                dir.listFiles()?.forEach { f -> if (f.name.endsWith(".apk")) f.delete() }

                val safeName = info.apkName.replace(Regex("[^A-Za-z0-9._-]"), "_").ifEmpty { "LockIn-update.apk" }
                val target = File(dir, safeName)
                outFile = target

                var currentUrl = info.downloadUrl
                var redirects = 0
                while (redirects < 5) {
                    conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                        instanceFollowRedirects = true
                        connectTimeout = 12000
                        readTimeout = 20000
                        setRequestProperty("User-Agent", "LockIn-Android-App")
                    }
                    val rc = conn.responseCode
                    if (rc in 300..399) {
                        val loc = conn.getHeaderField("Location") ?: break
                        conn.disconnect()
                        currentUrl = loc
                        redirects++
                    } else {
                        break
                    }
                }

                val activeConn = conn ?: throw RuntimeException("Connection failed")
                if (activeConn.responseCode !in 200..299) {
                    throw RuntimeException("HTTP ${activeConn.responseCode}")
                }

                val totalBytes = activeConn.contentLengthLong
                var downloaded = 0L
                val buf = ByteArray(16384)
                var lastUiUpdate = 0L

                activeConn.inputStream.use { inp ->
                    FileOutputStream(target).use { out ->
                        while (true) {
                            if (cancelled) {
                                target.delete()
                                return@Thread
                            }
                            val n = inp.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            downloaded += n
                            val now = System.currentTimeMillis()
                            if (now - lastUiUpdate >= 120L) {
                                lastUiUpdate = now
                                val dlMb = downloaded / (1024.0 * 1024.0)
                                val frac = if (totalBytes > 0) (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0.02f, 1f) else 0.5f
                                val label = if (totalBytes > 0) {
                                    val totMb = totalBytes / (1024.0 * 1024.0)
                                    val pct = (frac * 100f).toInt()
                                    String.format("Downloading… %d%% (%.1f / %.1f MB)", pct, dlMb, totMb)
                                } else {
                                    String.format("Downloading… %.1f MB", dlMb)
                                }
                                mainHandler.post {
                                    if (dialog.isShowing) {
                                        statusTv.text = label
                                        fill.scaleX = frac
                                    }
                                }
                            }
                        }
                        out.flush()
                    }
                }

                mainHandler.post {
                    if (dialog.isShowing) dialog.dismiss()
                    if (!cancelled) {
                        EventLog.add(appCtx, "Downloaded update ${info.tagName}")
                        launchInstaller(activity, target)
                    }
                }
            } catch (_: Exception) {
                try { outFile?.delete() } catch (_: Exception) { }
                mainHandler.post {
                    if (dialog.isShowing) dialog.dismiss()
                    if (!cancelled) {
                        Toast.makeText(activity, "Download failed. Try again from Settings.", Toast.LENGTH_LONG).show()
                    }
                }
            } finally {
                try { conn?.disconnect() } catch (_: Exception) { }
            }
        }.start()
    }

    fun launchInstaller(activity: Activity, apkFile: File) {
        if (!apkFile.exists()) return
        if (Build.VERSION.SDK_INT >= 26 && !activity.packageManager.canRequestPackageInstalls()) {
            pendingInstallFile = apkFile
            Toast.makeText(activity, "Allow \"Install unknown apps\" for LockIn, then press Back.", Toast.LENGTH_LONG).show()
            try {
                activity.startActivity(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${activity.packageName}"))
                )
            } catch (_: Exception) {
                Toast.makeText(activity, "Enable Install unknown apps for LockIn in Android Settings.", Toast.LENGTH_LONG).show()
            }
            return
        }
        pendingInstallFile = null
        try {
            val uri = ApkFileProvider.uriFor(activity, apkFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            activity.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(activity, "Unable to open Android installer.", Toast.LENGTH_LONG).show()
        }
    }

    fun resumePendingInstallIfReady(activity: Activity) {
        val pending = pendingInstallFile ?: return
        if (!pending.exists()) {
            pendingInstallFile = null
            return
        }
        if (Build.VERSION.SDK_INT < 26 || activity.packageManager.canRequestPackageInstalls()) {
            launchInstaller(activity, pending)
        }
    }
}
