package com.anytools.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle

class MainActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val ui = Ui(this, "hub")
        ui.label("AnyTools", 32f)
        ui.label("Everyday tools, offline", 14f)
        fun t(icon: Int, name: String, sub: String, c: Class<*>) = ui.card(icon, name, sub) { startActivity(Intent(this, c)) }
        t(R.drawable.ic_record, "Screen recorder", "Record with custom settings", RecorderActivity::class.java)
        t(R.drawable.ic_photo, "Photo editor", "Remove background, resize, compress", PhotoActivity::class.java)
        t(R.drawable.ic_video, "Video compressor", "Make videos smaller", VideoActivity::class.java)
        t(R.drawable.ic_files, "Files", "Bulk rename and find big files", FilesActivity::class.java)
        t(R.drawable.ic_pdf, "PDF tools", "Merge, extract pages, compress", PdfActivity::class.java)
        t(R.drawable.ic_ocr, "Text from image", "Copy text out of photos", OcrActivity::class.java)
        t(R.drawable.ic_color, "Color picker", "Pick a color from a photo", ColorActivity::class.java)
        ui.show()
    }
}
