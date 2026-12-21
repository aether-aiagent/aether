package com.aether.app.ui.common

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.aether.app.R

/** Official mobile web entry. Never reads the Antigravity account or exposes Aether data. */
internal fun openAntigravityInBrowser(context: Context) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://antigravity.google.com/"))
            .addCategory(Intent.CATEGORY_BROWSABLE))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, R.string.aether_antigravity_no_browser, Toast.LENGTH_SHORT).show()
    }
}
