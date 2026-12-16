package eu.neondrift.schafkopf.platform

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning

// Google code scanner: full-screen scan UI provided by Play Services,
// no camera permission required in the app manifest.
@Composable
actual fun rememberQrScanner(onResult: (String) -> Unit): (() -> Unit)? {
    val context = LocalContext.current
    val currentOnResult by rememberUpdatedState(onResult)
    return remember(context) {
        {
            val options = GmsBarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                .build()
            GmsBarcodeScanning.getClient(context, options)
                .startScan()
                .addOnSuccessListener { barcode ->
                    barcode.rawValue?.let { currentOnResult(it) }
                }
                .addOnFailureListener {
                    Toast.makeText(
                        context,
                        "QR-Scanner nicht verfügbar — bitte Code per Copy/Paste einfügen.",
                        Toast.LENGTH_LONG,
                    ).show()
                }
        }
    }
}
