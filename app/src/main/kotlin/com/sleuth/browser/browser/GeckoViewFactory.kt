package com.sleuth.browser.browser

import android.annotation.SuppressLint
import android.content.Context
import android.util.Log
import android.webkit.ValueCallback
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebExtension.MessageDelegate
import org.mozilla.geckoview.WebExtension.MessageSender
import java.util.WeakHashMap

interface BrowserHost {
    fun onPageStarted(url: String, title: String)
    fun onPageFinished(url: String, title: String)
    fun onProgressChanged(progress: Int)
    fun onTitleChanged(title: String)
    fun onNewTabRequest(url: String)
    fun onFileChooser(callback: ValueCallback<Array<android.net.Uri>>, params: Any): Boolean
    fun onJsDialog(message: String, respond: (Boolean) -> Unit)
    fun onPageError(url: String, description: String)
    fun onExternalUrl(url: String): Boolean
    fun onCanGoBackChanged(canGoBack: Boolean)
    fun onCanGoForwardChanged(canGoForward: Boolean)
    /** The guard caught protection tricks on this page; refresh the shield and file evidence. */
    fun onProtectionCodes(url: String, codes: List<String>)
    /** The page's text excerpt, for an armed case file. */
    fun onPageText(url: String, text: String)
}

object GeckoViewFactory {

    private const val TAG = "GeckoViewFactory"

    private var geckoRuntime: GeckoRuntime? = null
    private var ublockInstalled = false
    private val guards = WeakHashMap<GeckoSession, String>()

    /** The built-in Sleuth Guard extension, installed once at runtime start. */
    private var sleuthExtension: WebExtension? = null
    private var sleuthInstalled = false
    /** Sessions that already have the guard content script injected. */
    private val guardInstalledSessions = mutableSetOf<GeckoSession>()

    const val DESKTOP_UA =
        "Mozilla/5.0 (X11; Linux x86_64; rv:123.0) Gecko/20100101 Firefox/123.0"
    const val MOBILE_UA =
        "Mozilla/5.0 (Android 12; Mobile; rv:123.0) Gecko/123.0 Firefox/123.0"

    fun init(context: Context) {
        if (geckoRuntime != null) return
        geckoRuntime = GeckoRuntime.create(context)
        // Auto-install uBlock Origin built-in extension
        installUBlockOrigin(context)
        // Auto-install the Sleuth Guard built-in WebExtension (content scripts)
        installSleuthExtension(context)
    }

    private fun installSleuthExtension(context: Context) {
        if (sleuthInstalled) return
        val runtime = geckoRuntime ?: return
        try {
            // Built-in extension at assets/sleuth/, exposed as
            // resource://android/assets/sleuth/
            runtime.webExtensionController.installBuiltIn("resource://android/assets/sleuth/")
                .accept(
                    { ext ->
                        sleuthExtension = ext
                        sleuthInstalled = true
                        Log.d(TAG, "Sleuth Guard extension installed")
                    },
                    { error ->
                        Log.w(TAG, "Sleuth Guard extension installation failed: ${error?.message ?: "unknown error"}")
                    }
                )
        } catch (e: Throwable) {
            Log.w(TAG, "Sleuth Guard extension installation error", e)
        }
    }

    private fun installUBlockOrigin(context: Context) {
        if (ublockInstalled) return
        val runtime = geckoRuntime ?: return
        try {
            // uBlock Origin built-in extension packaged as assets/ublock.xpi
            // installBuiltIn installs from resource://android/assets/ublock.xpi
            runtime.webExtensionController.installBuiltIn("resource://android/assets/ublock.xpi")
                .accept(
                    { _ ->
                        ublockInstalled = true
                        Log.d(TAG, "uBlock Origin installed successfully")
                    },
                    { error ->
                        Log.w(TAG, "uBlock Origin installation failed: ${error?.message ?: "unknown error"}")
                    }
                )
        } catch (e: Throwable) {
            Log.w(TAG, "uBlock Origin installation error", e)
        }
    }

    fun getRuntime(): GeckoRuntime? = geckoRuntime

    fun create(context: Context, settings: BrowserSettings, host: BrowserHost): GeckoView {
        val runtime = geckoRuntime ?: return GeckoView(context).also { init(context) }
        val session = GeckoSession()
        session.open(runtime)

        val geckoView = GeckoView(context)
        geckoView.setSession(session)
        configure(session, geckoView, settings, host)
        return geckoView
    }

    fun configure(
        session: GeckoSession,
        geckoView: GeckoView,
        settings: BrowserSettings,
        host: BrowserHost
    ) {
        geckoView.setBackgroundColor(0xFF0D1117.toInt())

        // Apply settings via GeckoSessionSettings
        val sessionSettings = session.settings
        sessionSettings.allowJavascript = settings.javascript
        sessionSettings.userAgentMode = if (settings.desktopMode) {
            GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
        } else {
            GeckoSessionSettings.USER_AGENT_MODE_MOBILE
        }
        sessionSettings.userAgentOverride = if (settings.desktopMode) DESKTOP_UA else MOBILE_UA

        // Content blocking via session's useTrackingProtection
        sessionSettings.useTrackingProtection = settings.blockTrackers

        installUnlock(session, settings, host)

        // Delegates are interfaces in GeckoView 158 - implement without ()
        session.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onProgressChange(session: GeckoSession, progress: Int) {
                host.onProgressChanged(progress)
            }
        }

        session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            // Correct signature per GeckoView 158 Javadoc:
            // onLocationChange(session, url, perms, hasUserGesture)
            override fun onLocationChange(
                session: GeckoSession,
                url: String?,
                perms: MutableList<GeckoSession.PermissionDelegate.ContentPermission>,
                hasUserGesture: Boolean
            ) {
                // navigation happened
            }

            override fun onLoadRequest(
                session: GeckoSession,
                request: GeckoSession.NavigationDelegate.LoadRequest
            ): GeckoResult<AllowOrDeny> {
                val url = request.uri
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    if (settings.isSiteBlocked(url)) {
                        return GeckoResult.fromValue(AllowOrDeny.DENY)
                    }
                    if (settings.isProtectionsOn(url)) {
                        // evaluateJavaScript not available in GeckoView 158
                        // Content scripts would need to be registered via WebExtension
                    }
                }
                return GeckoResult.fromValue(AllowOrDeny.ALLOW)
            }

            override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
                host.onCanGoBackChanged(canGoBack)
            }

            override fun onCanGoForward(session: GeckoSession, canGoForward: Boolean) {
                host.onCanGoForwardChanged(canGoForward)
            }
        }

        session.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onTitleChange(session: GeckoSession, title: String?) {
                host.onTitleChanged(title ?: "")
            }

            override fun onFullScreen(session: GeckoSession, fullScreen: Boolean) {}

            override fun onCrash(session: GeckoSession) {
                host.onPageError("", "Page crashed")
            }
        }

        // GeckoView 158: ActivityContextDelegate is an interface with getActivityContext()
        geckoView.activityContextDelegate = object : GeckoView.ActivityContextDelegate {
            @SuppressLint("WrongThread")
            override fun getActivityContext(): Context = geckoView.context
        }
    }

    /** Clears per-session injection tracking so the next refresh re-injects with current settings. */
    fun resetGuardSessions() {
        guardInstalledSessions.clear()
    }

    fun installUnlock(
        session: GeckoSession,
        settings: BrowserSettings,
        host: BrowserHost
    ) {
        if (!settings.overrideProtections) {
            guardInstalledSessions.remove(session)
            return
        }
        val ext = sleuthExtension ?: return
        if (session in guardInstalledSessions) return
        val script = UnlockScript.forBypassed(settings.bypassedSites)
        guards[session] = script
        // GeckoView's industry-standard JS injection: a WebExtension content
        // script, registered per session, that runs the guard and reports
        // protection codes and page text back through browser.runtime messages.
        session.getWebExtensionController().setMessageDelegate(
            ext,
            object : MessageDelegate {
                override fun onMessage(
                    url: String,
                    message: Any,
                    sender: MessageSender
                ): GeckoResult<Any?>? {
                    onSleuthMessage(sender, message, host)
                    return GeckoResult.fromValue(null)
                }
            },
            script
        )
        guardInstalledSessions.add(session)
    }

    private fun onSleuthMessage(sender: MessageSender?, message: Any?, host: BrowserHost) {
        val map = message as? Map<*, *> ?: return
        if (map["kind"] != "sleuth") return
        val pageUrl = sender?.url ?: ""
        val codes = ProtectionProbe.codes(map["codes"]?.toString())
        if (codes.isNotEmpty()) {
            host.onProtectionCodes(pageUrl, codes)
        }
        val text = map["text"]?.toString() ?: ""
        if (text.isNotBlank()) {
            host.onPageText(pageUrl, text)
        }
    }

    fun removeUnlock(session: GeckoSession) {
        guards.remove(session)
        guardInstalledSessions.remove(session)
    }

    /** Find text in the current page using GeckoView SessionFinder API. */
    fun findInPage(session: GeckoSession, query: String, forward: Boolean = true, matchCase: Boolean = false): GeckoResult<GeckoSession.FinderResult> {
        return try {
            val finder = session.finder
            val flags = (if (forward) 0 else GeckoSession.FINDER_FIND_BACKWARDS) or (if (matchCase) GeckoSession.FINDER_FIND_MATCH_CASE else 0)
            finder.find(query, flags)
        } catch (e: Throwable) {
            Log.w(TAG, "findInPage failed", e)
            GeckoResult.fromException(e)
        }
    }

    /** Clear find-in-page highlights. */
    fun clearFindInPage(session: GeckoSession): Boolean {
        return try {
            session.finder.clear()
            true
        } catch (e: Throwable) {
            Log.w(TAG, "clearFindInPage failed", e)
            false
        }
    }
}