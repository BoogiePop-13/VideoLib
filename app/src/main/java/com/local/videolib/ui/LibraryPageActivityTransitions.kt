package com.local.videolib.ui

import android.app.Activity
import com.local.videolib.R

/** Use the same full-width push as the Compose folder pages. */
internal fun Activity.applyLibraryPageTransitions() {
    overrideActivityTransition(
        Activity.OVERRIDE_TRANSITION_OPEN,
        R.anim.library_page_in_right,
        R.anim.library_page_out_left,
    )
    overrideActivityTransition(
        Activity.OVERRIDE_TRANSITION_CLOSE,
        R.anim.library_page_in_left,
        R.anim.library_page_out_right,
    )
}
