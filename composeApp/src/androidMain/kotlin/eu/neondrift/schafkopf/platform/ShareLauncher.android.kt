package eu.neondrift.schafkopf.platform

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import java.io.File

@Composable
actual fun rememberShareLauncher(): (text: String, subject: String) -> Unit {
    val context = LocalContext.current
    return remember {
        { text, subject ->
            val fileName = subject
                .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                .take(50)
                .let { "${it}.csv" }
            val file = File(context.cacheDir, fileName)
            file.writeText(text)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file,
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, subject)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, subject))
        }
    }
}
