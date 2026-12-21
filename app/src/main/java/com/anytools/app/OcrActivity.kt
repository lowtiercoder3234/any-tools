package com.anytools.app

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import android.widget.TextView
import android.widget.Toast
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

class OcrActivity : Activity() {
    private lateinit var out: TextView

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val ui = Ui(this, "ocr")
        ui.label("Text from image", 22f)
        ui.button("Pick image") { startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), 1) }
        ui.button("Copy text") {
            getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("ocr", out.text))
            Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show()
        }
        out = ui.label("Recognized text appears here", 16f)
        out.setTextIsSelectable(true)
        ui.show()
    }

    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        val u = data?.data ?: return
        out.text = "Reading..."
        try {
            TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).process(InputImage.fromFilePath(this, u))
                .addOnSuccessListener { out.text = it.text.ifBlank { "No text found" } }
                .addOnFailureListener { out.text = "Failed: ${it.message}" }
        } catch (e: Exception) { out.text = "Could not open image" }
    }
}
