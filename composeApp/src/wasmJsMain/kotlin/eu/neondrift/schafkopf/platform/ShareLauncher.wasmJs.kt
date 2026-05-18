package eu.neondrift.schafkopf.platform

import androidx.compose.runtime.Composable

@Composable
actual fun rememberShareLauncher(): (text: String, subject: String) -> Unit = { _, _ -> }
