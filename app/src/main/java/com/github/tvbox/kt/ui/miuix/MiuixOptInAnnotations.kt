package com.github.tvbox.kt.ui.miuix

/**
 * No-op experimental markers kept so legacy Compose screens can retain their
 * `@OptIn(...)` annotations after moving from Material3 / tv-material3 to Miuix.
 */
@RequiresOptIn(level = RequiresOptIn.Level.WARNING)
@Retention(AnnotationRetention.BINARY)
@Target(
    AnnotationTarget.CLASS,
    AnnotationTarget.FUNCTION,
    AnnotationTarget.PROPERTY,
    AnnotationTarget.FILE,
)
annotation class ExperimentalMaterial3Api

@RequiresOptIn(level = RequiresOptIn.Level.WARNING)
@Retention(AnnotationRetention.BINARY)
@Target(
    AnnotationTarget.CLASS,
    AnnotationTarget.FUNCTION,
    AnnotationTarget.PROPERTY,
    AnnotationTarget.FILE,
)
annotation class ExperimentalTvMaterial3Api
