package com.worklog.app.shared

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*

/** Compose's performScrollTo only knows the viewport, not a floating overlay. */
internal fun SemanticsNodeInteraction.performScrollClearOf(overlay: SemanticsNodeInteraction): SemanticsNodeInteraction {
    performScrollTo()
    val limit = overlay.fetchSemanticsNode().boundsInRoot.top - 24f
    repeat(3) {
        val excess = fetchSemanticsNode().boundsInRoot.bottom - limit
        if (excess <= 1f) return this
        onAncestors().filter(hasScrollAction()).onFirst().performSemanticsAction(SemanticsActions.ScrollBy) { scroll -> scroll(0f, excess) }
    }
    check(fetchSemanticsNode().boundsInRoot.bottom <= limit + 1f) { "Target is still covered by floating controls" }
    return this
}
