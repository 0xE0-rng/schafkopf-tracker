package eu.neondrift.schafkopf.platform

import androidx.compose.runtime.Composable

@Composable
actual fun rememberQrScanner(onResult: (String) -> Unit): (() -> Unit)? = null
