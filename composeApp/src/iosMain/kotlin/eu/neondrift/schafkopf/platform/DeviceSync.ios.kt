package eu.neondrift.schafkopf.platform

import androidx.compose.runtime.Composable

@Composable
actual fun rememberDeviceSyncFactory(): (() -> DeviceSyncConnection)? = null
