package io.github.parthkinkar.openink.ui

/** One thumbnail column, limited to one third of the screen on phones and 200 dp on tablets. */
internal fun pagesSidebarWidthDp(screenWidthDp: Int): Int =
    (screenWidthDp.coerceAtLeast(0) / 3).coerceAtMost(200)
