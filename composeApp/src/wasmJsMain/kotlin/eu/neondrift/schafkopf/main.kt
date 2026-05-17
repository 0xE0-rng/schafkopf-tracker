package eu.neondrift.schafkopf

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import eu.neondrift.schafkopf.ui.SchafkopfNavHost
import eu.neondrift.schafkopf.ui.theme.SchafkopfTheme
import kotlinx.browser.document

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    ComposeViewport(document.body!!) {
        SchafkopfTheme {
            SchafkopfNavHost()
        }
    }
}
