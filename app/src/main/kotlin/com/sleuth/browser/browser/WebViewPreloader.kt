package com.sleuth.browser.browser

import android.content.Context

/**
 * Warm up the Gecko runtime while the app is still opening, so the first page
 * is asked for on a running engine. Creating an off-screen GeckoView and
 * destroying its session seconds later is what crashes the process, so we do
 * not create a view here at all — we just ensure the shared runtime exists.
 */
object WebViewPreloader {

    private var warmed = false

    fun warm(context: Context) {
        if (warmed) return
        warmed = true
        // Just ensure the shared runtime is initialized.
        GeckoViewFactory.init(context)
    }
}
