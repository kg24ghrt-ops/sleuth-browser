package com.sleuth.browser.browser

import android.content.Context
import android.content.SharedPreferences

class BrowserSettings(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("sleuth_prefs", Context.MODE_PRIVATE)

    var searchEngine: String
        get() = prefs.getString(KEY_SEARCH_ENGINE, "duckduckgo") ?: "duckduckgo"
        set(value) = prefs.edit().putString(KEY_SEARCH_ENGINE, value).apply()

    var darkPages: Boolean
        get() = prefs.getBoolean(KEY_DARK_PAGES, true)
        set(value) = prefs.edit().putBoolean(KEY_DARK_PAGES, value).apply()

    var javascript: Boolean
        get() = prefs.getBoolean(KEY_JAVASCRIPT, true)
        set(value) = prefs.edit().putBoolean(KEY_JAVASCRIPT, value).apply()

    var cookies: Boolean
        get() = prefs.getBoolean(KEY_COOKIES, true)
        set(value) = prefs.edit().putBoolean(KEY_COOKIES, value).apply()

    var blockTrackers: Boolean
        get() = prefs.getBoolean(KEY_BLOCK_TRACKERS, true)
        set(value) = prefs.edit().putBoolean(KEY_BLOCK_TRACKERS, value).apply()

    var mixedContent: Boolean
        get() = prefs.getBoolean(KEY_MIXED_CONTENT, true)
        set(value) = prefs.edit().putBoolean(KEY_MIXED_CONTENT, value).apply()

    var geolocation: Boolean
        get() = prefs.getBoolean(KEY_GEOLOCATION, false)
        set(value) = prefs.edit().putBoolean(KEY_GEOLOCATION, value).apply()

    var desktopMode: Boolean
        get() = prefs.getBoolean(KEY_DESKTOP_MODE, false)
        set(value) = prefs.edit().putBoolean(KEY_DESKTOP_MODE, value).apply()

    var saveToGallery: Boolean
        get() = prefs.getBoolean(KEY_SAVE_GALLERY, false)
        set(value) = prefs.edit().putBoolean(KEY_SAVE_GALLERY, value).apply()

    /** Lite mode skips images, video, audio and fonts so pages load much faster. */
    var liteMode: Boolean
        get() = prefs.getBoolean(KEY_LITE_MODE, false)
        set(value) = prefs.edit().putBoolean(KEY_LITE_MODE, value).apply()

    /** Start the browser engine while the app is still opening. */
    var prewarm: Boolean
        get() = prefs.getBoolean(KEY_PREWARM, false)
        set(value) = prefs.edit().putBoolean(KEY_PREWARM, value).apply()

    /** Stop running pages when the app is not in front. */
    var pauseInBackground: Boolean
        get() = prefs.getBoolean(KEY_PAUSE_BACKGROUND, true)
        set(value) = prefs.edit().putBoolean(KEY_PAUSE_BACKGROUND, value).apply()

    var safeBrowsing: Boolean
        get() = prefs.getBoolean(KEY_SAFE_BROWSING, true)
        set(value) = prefs.edit().putBoolean(KEY_SAFE_BROWSING, value).apply()

    /** Pages may not lock the browser down: no copy blocks, no hidden content. */
    var overrideProtections: Boolean
        get() = prefs.getBoolean(KEY_OVERRIDE_PROTECTIONS, true)
        set(value) = prefs.edit().putBoolean(KEY_OVERRIDE_PROTECTIONS, value).apply()

    /**
     * Sites that are allowed to protect themselves. A site in this list is
     * left alone, so a page that misbehaves under the guard never gets in the
     * way of ordinary browsing.
     */
    var bypassedSites: Set<String>
        get() = prefs.getStringSet(KEY_BYPASSED_SITES, emptySet()) ?: emptySet()
        set(value) = prefs.edit().putStringSet(KEY_BYPASSED_SITES, value).apply()

    /** True when the guard should be standing over this address. */
    fun isProtectionsOn(url: String): Boolean {
        if (!overrideProtections) return false
        return !isBypassed(url)
    }

    /** True when this address is on the list of sites that are left alone. */
    fun isBypassed(url: String): Boolean = Bypass.coversUrl(url, bypassedSites)

    /** Takes a site off the list, or puts it back on it. */
    fun setBypassed(url: String, bypassed: Boolean) {
        val host = UrlNormalizer.hostOf(url)
        if (host.isEmpty()) return
        val current = HashSet(bypassedSites)
        if (bypassed) {
            current.add(host)
        } else {
            current.remove(host)
        }
        bypassedSites = current
    }

    /** The user may say where to go instead of typing it. */
    var voiceInput: Boolean
        get() = prefs.getBoolean(KEY_VOICE_INPUT, true)
        set(value) = prefs.edit().putBoolean(KEY_VOICE_INPUT, value).apply()

    var fontScale: Int
        get() = prefs.getInt(KEY_FONT_SCALE, 100)
        set(value) = prefs.edit().putInt(KEY_FONT_SCALE, value).apply()

    var incognito: Boolean
        get() = prefs.getBoolean(KEY_INCOGNITO, false)
        set(value) = prefs.edit().putBoolean(KEY_INCOGNITO, value).apply()

    var armedCaseId: Long
        get() = prefs.getLong(KEY_ARMED_CASE, 0L)
        set(value) = prefs.edit().putLong(KEY_ARMED_CASE, value).apply()

    var homeUrl: String
        get() = prefs.getString(KEY_HOME, "https://duckduckgo.com") ?: "https://duckduckgo.com"
        set(value) = prefs.edit().putString(KEY_HOME, value).apply()

    /** True when a login PIN has been set and the browser is locked. */
    var isLocked: Boolean
        get() = prefs.getBoolean(KEY_LOCKED, false)
        set(value) = prefs.edit().putBoolean(KEY_LOCKED, value).apply()

    /** The stored login PIN (plain text, device-local only). */
    var loginPin: String
        get() = prefs.getString(KEY_LOGIN_PIN, "") ?: ""
        set(value) = prefs.edit().putString(KEY_LOGIN_PIN, value).apply()

    var blockedSites: Set<String>
        get() = prefs.getStringSet(KEY_BLOCKED_SITES, emptySet()) ?: emptySet()
        set(value) = prefs.edit().putStringSet(KEY_BLOCKED_SITES, value).apply()

    fun isSiteBlocked(url: String): Boolean {
        val host = UrlNormalizer.hostOf(url)
        if (host.isEmpty()) return false
        return blockedSites.any { it == host || host.endsWith(".$it") }
    }

    fun blockSite(url: String) {
        val host = UrlNormalizer.hostOf(url)
        if (host.isEmpty()) return
        val current = HashSet(blockedSites)
        current.add(host)
        blockedSites = current
    }

    companion object {
        const val KEY_SEARCH_ENGINE = "search_engine"
        const val KEY_DARK_PAGES = "dark_pages"
        const val KEY_JAVASCRIPT = "javascript"
        const val KEY_COOKIES = "cookies"
        const val KEY_BLOCK_TRACKERS = "block_trackers"
        const val KEY_MIXED_CONTENT = "mixed_content"
        const val KEY_GEOLOCATION = "geolocation"
        const val KEY_DESKTOP_MODE = "desktop_mode"
        const val KEY_SAVE_GALLERY = "save_to_gallery"
        const val KEY_LITE_MODE = "lite_mode"
        const val KEY_PREWARM = "prewarm"
        const val KEY_PAUSE_BACKGROUND = "pause_background"
        const val KEY_SAFE_BROWSING = "safe_browsing"
        const val KEY_OVERRIDE_PROTECTIONS = "override_protections"
        const val KEY_BYPASSED_SITES = "bypassed_sites"
        const val KEY_VOICE_INPUT = "voice_input"
        const val KEY_FONT_SCALE = "font_scale"
        const val KEY_INCOGNITO = "incognito"
        const val KEY_ARMED_CASE = "armed_case"
        const val KEY_HOME = "home_url"
        const val KEY_BLOCKED_SITES = "blocked_sites"
        const val KEY_LOCKED = "locked"
        const val KEY_LOGIN_PIN = "login_pin"
    }
}
