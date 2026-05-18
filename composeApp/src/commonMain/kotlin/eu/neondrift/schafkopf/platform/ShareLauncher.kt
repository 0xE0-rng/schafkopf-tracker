package eu.neondrift.schafkopf.platform

import androidx.compose.runtime.Composable

@Composable
expect fun rememberShareLauncher(): (text: String, subject: String) -> Unit
