package com.quranfirst.app

import android.app.Activity
import android.os.Bundle
import android.widget.TextView

/**
 * Minimal launch surface for the mainline recovery scaffold.
 *
 * Product journeys are intentionally not ported in this first build gate.
 */
class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(
            TextView(this).apply {
                text = "Quran First\nMainline foundation"
                textSize = 20f
                setPadding(32, 32, 32, 32)
            },
        )
    }
}
