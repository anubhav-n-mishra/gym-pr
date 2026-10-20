package com.gympr.app.ui.components

import android.content.Context
import com.google.mlkit.common.MlKitException
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning

/**
 * Opens Google's ready-made QR scanner screen (part of Google Play services) and
 * returns the text of the first QR code it reads. Because Google's screen does the
 * camera work, this app needs no camera permission and no CameraX code.
 *
 * It needs Google Play services, so it works on real phones and on emulators that
 * have the Play Store; on others [onError] is called.
 */
fun startQrScan(context: Context, onResult: (String) -> Unit, onError: (String) -> Unit) {
    val options = GmsBarcodeScannerOptions.Builder()
        .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
        .build()

    GmsBarcodeScanning.getClient(context, options)
        .startScan()
        .addOnSuccessListener { barcode ->
            val text = barcode.rawValue
            if (text != null) onResult(text) else onError("Couldn't read that code")
        }
        .addOnFailureListener { error ->
            val cancelled = (error as? MlKitException)?.errorCode == MlKitException.CODE_SCANNER_CANCELLED
            if (!cancelled) onError("The QR scanner isn't available on this device")
        }
}
