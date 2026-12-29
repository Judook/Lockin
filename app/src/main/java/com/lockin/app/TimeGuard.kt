package com.lockin.app

import android.content.Context
import android.os.SystemClock
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar
import kotlin.math.abs

/**
 * Verifies device clock against internet time (HTTP Date header) at session boundaries
 * and on time-change broadcasts. Uses SystemClock.elapsedRealtime() between syncs so
 * changing device time in Android Settings cannot trick LockIn into ending a session early.
 */
object TimeGuard {
    private const val PREF = "lockin_timeguard"
    private const val KEY_NET_MS = "net_ms"
    private const val KEY_ELAPSED_MS = "elapsed_ms"
    private const val KEY_LAST_SYNC_ELAPSED = "last_sync_elapsed"
    private const val DRIFT_THRESHOLD_MS = 120_000L // 2 minutes

    @Volatile private var syncing = false
    @Volatile var lastDriftLogged = 0L

    private fun sp(c: Context) = c.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    /**
     * Returns trusted wall-clock epoch millis:
     * - If device time matches verified internet time within 2 minutes, returns device time.
     * - If device time was tampered with (drifted > 2 min from verified internet time),
     *   returns elapsedRealtime-projected internet time instead.
     */
    fun nowMillis(c: Context): Long {
        val devNow = System.currentTimeMillis()
        val p = sp(c)
        val netMs = p.getLong(KEY_NET_MS, 0L)
        val elMs = p.getLong(KEY_ELAPSED_MS, -1L)
        val curEl = SystemClock.elapsedRealtime()

        // Valid only within the same device boot (curEl >= elMs)
        if (netMs > 0L && elMs >= 0L && curEl >= elMs) {
            val projectedNet = netMs + (curEl - elMs)
            if (abs(devNow - projectedNet) > DRIFT_THRESHOLD_MS) {
                if (curEl - lastDriftLogged > 300_000L) {
                    lastDriftLogged = curEl
                    EventLog.add(c, "Clock mismatch detected — enforcing verified time")
                }
                return projectedNet
            }
        }
        return devNow
    }

    fun calendarNow(c: Context): Calendar = Calendar.getInstance().apply {
        timeInMillis = nowMillis(c)
    }

    fun isClockTampered(c: Context): Boolean {
        val p = sp(c)
        val netMs = p.getLong(KEY_NET_MS, 0L)
        val elMs = p.getLong(KEY_ELAPSED_MS, -1L)
        val curEl = SystemClock.elapsedRealtime()
        if (netMs <= 0L || elMs < 0L || curEl < elMs) return false
        val projectedNet = netMs + (curEl - elMs)
        return abs(System.currentTimeMillis() - projectedNet) > DRIFT_THRESHOLD_MS
    }

    /**
     * Non-blocking internet time check. Called on startup, clock-change broadcasts,
     * and whenever approaching/crossing a scheduled focus window boundary.
     */
    fun syncAsync(c: Context, force: Boolean = false) {
        if (syncing) return
        val curEl = SystemClock.elapsedRealtime()
        val lastSync = sp(c).getLong(KEY_LAST_SYNC_ELAPSED, -1L)
        if (!force && lastSync >= 0L && curEl >= lastSync && (curEl - lastSync) < 120_000L) return

        val appCtx = c.applicationContext
        syncing = true
        Thread {
            try {
                val netTime = fetchNetworkTime()
                if (netTime != null && netTime > 1_700_000_000_000L) {
                    val nowEl = SystemClock.elapsedRealtime()
                    sp(appCtx).edit()
                        .putLong(KEY_NET_MS, netTime)
                        .putLong(KEY_ELAPSED_MS, nowEl)
                        .putLong(KEY_LAST_SYNC_ELAPSED, nowEl)
                        .apply()
                }
            } catch (_: Exception) {
            } finally {
                syncing = false
            }
        }.start()
    }

    private fun fetchNetworkTime(): Long? {
        val urls = listOf(
            "https://clients3.google.com/generate_204",
            "https://www.cloudflare.com"
        )
        for (u in urls) {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(u).openConnection() as HttpURLConnection).apply {
                    requestMethod = "HEAD"
                    connectTimeout = 3000
                    readTimeout = 3000
                    useCaches = false
                }
                conn.connect()
                val dateMs = conn.date
                if (dateMs > 1_700_000_000_000L) return dateMs
            } catch (_: Exception) {
            } finally {
                try { conn?.disconnect() } catch (_: Exception) { }
            }
        }
        return null
    }
}
