package com.anytools.app

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class ColorActivity : Activity() {
    private var bmp: Bitmap? = null
    private var hex = ""
    private lateinit var img: ImageView
    private lateinit var swatch: View
    private lateinit var code: TextView

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val ui = Ui(this, "color")
        ui.label("Color picker", 22f)
        ui.button("Pick photo") { startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), 1) }
        img = ImageView(this).apply { adjustViewBounds = true; maxHeight = 900 }
        ui.root.addView(img)
        swatch = View(this).apply { layoutParams = LinearLayout.LayoutParams(-1, 140).apply { topMargin = 24 } }
        ui.root.addView(swatch)
        code = ui.label("Touch the photo to pick a color", 16f)
        ui.button("Copy HEX") {
            getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("color", hex))
            Toast.makeText(this, "Copied $hex", Toast.LENGTH_SHORT).show()
        }
        img.setOnTouchListener { v, e -> v.parent.requestDisallowInterceptTouchEvent(true); pick(e.x, e.y); true }
        ui.show()
    }

    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        val u = data?.data ?: return
        bmp = ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver, u)) { d, _, _ ->
            d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE; d.setTargetSampleSize(2)
        }
        img.setImageBitmap(bmp)
    }

    private fun pick(x: Float, y: Float) {
        val b = bmp ?: return
        val m = Matrix(); img.imageMatrix.invert(m)
        val p = floatArrayOf(x, y); m.mapPoints(p)
        val px = p[0].toInt(); val py = p[1].toInt()
        if (px !in 0 until b.width || py !in 0 until b.height) return
        val c = b.getPixel(px, py)
        hex = String.format("#%06X", c and 0xFFFFFF)
        swatch.setBackgroundColor(c or 0xFF000000.toInt())
        code.text = "$hex   rgb(${Color.red(c)}, ${Color.green(c)}, ${Color.blue(c)})"
    }
}
