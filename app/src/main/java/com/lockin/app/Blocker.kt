package com.lockin.app

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper

object Blocker {
    private val tamperPackages = listOf(
        "com.android.settings",
        "com.google.android.packageinstaller",
        "com.android.packageinstaller",
        "com.samsung.android.packageinstaller",
        "com.miui.packageinstaller"
    )

    /**
     * Shows the calm full-screen BlockActivity immediately and terminates the blocked app's
     * background process. On Settings tamper attempts, terminates Settings/PackageInstaller
     * background processes repeatedly after BlockActivity takes foreground. Never kicks to Home.
     */
    fun after(
        c: Context,
        pkg: String?,
        tamper: Boolean = false,
        blockedSite: String? = null,
        timerReason: String? = null
    ) {
        when {
            tamper -> EventLog.add(c, "Guarded LockIn settings during study window")
            !timerReason.isNullOrEmpty() -> {
                if (Prefs.inSession(c)) Prefs.addBlock(c)
                EventLog.add(c, "Daily timer reached: $timerReason")
            }
            !blockedSite.isNullOrEmpty() -> {
                Prefs.addBlock(c)
                EventLog.add(c, "Blocked website: $blockedSite")
            }
            else -> {
                Prefs.addBlock(c)
                val appName = resolveLabel(c, pkg)
                EventLog.add(c, "Blocked $appName")
            }
        }
        showBlockCard(c, pkg, tamper, blockedSite, timerReason)

        val mainHandler = Handler(Looper.getMainLooper())
        if (tamper) {
            fun killSettings() {
                for (p in tamperPackages) kill(c, p)
            }
            killSettings()
            mainHandler.postDelayed({ killSettings() }, 350)
            mainHandler.postDelayed({ killSettings() }, 850)
        } else if (pkg != null) {
            kill(c, pkg)
            mainHandler.postDelayed({ kill(c, pkg) }, 350)
        }
    }

    private fun showBlockCard(
        c: Context,
        blockedPkg: String?,
        tamper: Boolean,
        blockedSite: String?,
        timerReason: String?
    ) {
        try {
            val i = Intent(c, BlockActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION
                )
                if (blockedPkg != null) putExtra("blocked_pkg", blockedPkg)
                if (blockedSite != null) putExtra("blocked_site", blockedSite)
                if (timerReason != null) putExtra("timer_reason", timerReason)
                putExtra("tamper", tamper)
            }
            c.startActivity(i)
        } catch (_: Exception) { }
    }

    private fun resolveLabel(c: Context, pkg: String?): String {
        if (pkg.isNullOrEmpty()) return "app"
        return try {
            val ai = c.packageManager.getApplicationInfo(pkg, 0)
            c.packageManager.getApplicationLabel(ai).toString()
        } catch (_: Exception) {
            pkg
        }
    }

    fun kill(c: Context, pkg: String) {
        try {
            (c.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).killBackgroundProcesses(pkg)
        } catch (_: Exception) { }
    }
}
