package io.github.solarappshowcase.app.ui.components

internal fun shouldScrollToInitialEnd(hasItems: Boolean, hasInitialScrolled: Boolean): Boolean =
    hasItems && !hasInitialScrolled
