package eu.neondrift.schafkopf.platform

import androidx.compose.runtime.Composable

/**
 * Launches a full-screen QR scanner and delivers the scanned text.
 * Returns null on platforms without scanner support (iOS/wasmJs) —
 * callers fall back to copy/paste.
 */
@Composable
expect fun rememberQrScanner(onResult: (String) -> Unit): (() -> Unit)?
