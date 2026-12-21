package com.anytools.app

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.widget.EditText
import android.widget.TextView
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import java.io.ByteArrayOutputStream

class PdfActivity : Activity() {
    private lateinit var ui: Ui
    private lateinit var info: TextView
    private lateinit var pages: EditText
    private var mode = 0

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        PDFBoxResourceLoader.init(applicationContext)
        ui = Ui(this, "pdf")
        ui.label("PDF tools", 22f)
        ui.button("Merge PDFs (pick 2 or more)") { mode = 0; pick(true) }
        ui.label("Pages to keep, e.g. 1-3,5")
        pages = EditText(this); ui.root.addView(pages)
        ui.button("Extract pages from a PDF") { mode = 1; pick(false) }
        ui.choice("Compress strength", "lvl", listOf("Light" to 0, "Medium" to 1, "Strong" to 2), 1)
        ui.button("Compress a PDF") { mode = 2; pick(false) }
        info = ui.label("Results are saved to Documents/AnyTools", 14f)
        ui.show()
    }

    private fun pick(multi: Boolean) = startActivityForResult(
        Intent(Intent.ACTION_OPEN_DOCUMENT).setType("application/pdf").addCategory(Intent.CATEGORY_OPENABLE)
            .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, multi), 1)

    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        val c = data?.clipData
        val u = if (c != null) (0 until c.itemCount).map { c.getItemAt(it).uri } else listOfNotNull(data?.data)
        if (u.isEmpty()) return
        work(info, "Working...") { when (mode) { 0 -> merge(u); 1 -> extract(u[0]); else -> compress(u[0]) } }
    }

    private fun name(p: String) = "${p}_${System.currentTimeMillis()}.pdf"

    private fun merge(u: List<Uri>): String {
        if (u.size < 2) return "Pick at least 2 PDFs"
        val m = PDFMergerUtility()
        u.forEach { m.addSource(contentResolver.openInputStream(it)!!) }
        saveDoc(this, name("Merged")) { m.destinationStream = it; m.mergeDocuments(MemoryUsageSetting.setupMainMemoryOnly()) }
        return "Merged ${u.size} PDFs"
    }

    private fun extract(u: Uri): String {
        val keep = mutableSetOf<Int>()
        pages.text.toString().split(',').forEach { p ->
            val r = p.trim().split('-')
            val x = r[0].toIntOrNull(); val y = r.getOrNull(1)?.toIntOrNull() ?: x
            if (x != null && y != null) keep += x..y
        }
        if (keep.isEmpty()) return "Enter pages like 1-3,5"
        val d = PDDocument.load(contentResolver.openInputStream(u)!!)
        for (i in d.numberOfPages downTo 1) if (i !in keep) d.removePage(i - 1)
        val n = d.numberOfPages
        if (n == 0) { d.close(); return "No pages matched" }
        saveDoc(this, name("Extract")) { d.save(it) }
        d.close()
        return "Saved $n pages"
    }

    private fun compress(u: Uri): String {
        val l = ui.prefs.getInt("lvl", 1)
        val maxPx = intArrayOf(2000, 1400, 900)[l]; val q = floatArrayOf(0.8f, 0.6f, 0.4f)[l]
        val before = contentResolver.openAssetFileDescriptor(u, "r")!!.use { it.length }
        val d = PDDocument.load(contentResolver.openInputStream(u)!!)
        for (p in d.pages) {
            val r = p.resources ?: continue
            for (n in r.xObjectNames.toList()) {
                val x = r.getXObject(n)
                if (x is PDImageXObject && x.softMask == null && x.width > 200) {
                    var b = x.image
                    val s = maxPx.toFloat() / maxOf(b.width, b.height)
                    if (s < 1f) b = Bitmap.createScaledBitmap(b, (b.width * s).toInt(), (b.height * s).toInt(), true)
                    r.put(n, JPEGFactory.createFromImage(d, b, q))
                }
            }
        }
        val bo = ByteArrayOutputStream().also { d.save(it) }
        d.close()
        if (bo.size() >= before) return "No savings: this PDF has few large images"
        saveDoc(this, name("Compressed")) { it.write(bo.toByteArray()) }
        return "Compressed ${before / 1024} KB to ${bo.size() / 1024} KB"
    }
}
