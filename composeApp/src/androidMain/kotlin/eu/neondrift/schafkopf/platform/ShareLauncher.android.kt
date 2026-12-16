package eu.neondrift.schafkopf.platform

import android.content.ClipData
import android.content.Intent
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import java.io.File

@Composable
actual fun rememberShareLauncher(): (text: String, subject: String) -> Unit {
    val context = LocalContext.current
    return remember(context) {
        { text, subject ->
            runCatching {
                val baseName = subject
                    .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                    .trim('_')
                    .take(50)
                    .ifEmpty { "session" }
                val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
                val file = File(exportDir, "$baseName.csv")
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
                    clipData = ClipData.newRawUri(subject, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intent, subject))
            }.onFailure {
                Toast.makeText(context, "Teilen fehlgeschlagen.", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
