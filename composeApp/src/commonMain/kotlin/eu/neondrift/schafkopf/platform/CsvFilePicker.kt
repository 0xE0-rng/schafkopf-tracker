package eu.neondrift.schafkopf.platform

import androidx.compose.runtime.Composable

@Composable
expect fun rememberCsvPickerLauncher(onContent: (String) -> Unit): () -> Unit
