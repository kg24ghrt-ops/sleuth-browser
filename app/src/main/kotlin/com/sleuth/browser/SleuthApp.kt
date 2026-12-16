package com.sleuth.browser

import android.app.Application
import com.sleuth.browser.browser.GeckoViewFactory
import com.sleuth.browser.browser.WebViewPreloader

class SleuthApp : Application() {
    override fun onCreate() {
        super.onCreate()
        try {
            Sleuth.init(this)
        } catch (error: Throwable) {
            // a failed database must never take the browser down
        }
        // Initialize GeckoRuntime early so preloader can reuse it
        try {
            GeckoViewFactory.init(this)
        } catch (error: Throwable) {
            // a failed engine init must never take the browser down
        }
        if (Sleuth.settings.prewarm) {
            // start the browser engine while the first screen is still being built
            try {
                WebViewPreloader.warm(this)
            } catch (error: Throwable) {
                // prewarm is best effort
            }
        }
    }
}
