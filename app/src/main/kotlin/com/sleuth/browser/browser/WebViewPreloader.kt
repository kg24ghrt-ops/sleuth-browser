package com.sleuth.browser.browser

import android.content.Context

object WebViewPreloader {

    private var warmed = false

    fun warm(context: Context) {
        if (warmed) return
        warmed = true
        // Just ensure the shared runtime is initialized. Creating an off-screen
        // GeckoView and destroying its session seconds later is what crashes the
        // process, so we do not create a view here at all.
        GeckoViewFactory.init(context)
    }
}
