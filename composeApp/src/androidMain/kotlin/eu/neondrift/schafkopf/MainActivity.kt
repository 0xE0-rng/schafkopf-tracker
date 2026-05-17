package eu.neondrift.schafkopf

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import eu.neondrift.schafkopf.ui.SchafkopfNavHost
import eu.neondrift.schafkopf.ui.theme.SchafkopfTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SchafkopfTheme {
                SchafkopfNavHost()
            }
        }
    }
}
