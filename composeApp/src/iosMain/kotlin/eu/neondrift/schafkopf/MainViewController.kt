package eu.neondrift.schafkopf

import androidx.compose.ui.window.ComposeUIViewController
import eu.neondrift.schafkopf.ui.SchafkopfNavHost
import eu.neondrift.schafkopf.ui.theme.SchafkopfTheme

fun MainViewController() = ComposeUIViewController {
    SchafkopfTheme {
        SchafkopfNavHost()
    }
}
