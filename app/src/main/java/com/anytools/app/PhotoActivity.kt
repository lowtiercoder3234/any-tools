package com.anytools.app

import android.app.Activity
import android.content.Intent
import android.graphics.*
import android.media.ExifInterface
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.widget.*
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import java.io.ByteArrayOutputStream

class PhotoActivity : Activity() {
    private var bmp: Bitmap? = null
    private var transparent = false
    private lateinit var ui: Ui
    private lateinit var img: ImageView
    private lateinit var info: TextView
    private lateinit var width: EditText
    private lateinit var q: SeekBar
    private lateinit var qText: TextView

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        ui = Ui(this, "photo")
        ui.label("Photo editor", 22f)
        ui.button("Pick photo") { startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), 1) }
        img = ImageView(this).apply { adjustViewBounds = true; maxHeight = 700 }
        ui.root.addView(img)
        info = ui.label("No photo selected", 14f)
        ui.button("Remove background") { removeBg() }
        ui.label("Resize: new width in px (empty keeps size)")
        width = EditText(this).apply { inputType = InputType.TYPE_CLASS_NUMBER }
        ui.root.addView(width)
        qText = ui.label("Quality: 80")
        q = SeekBar(this).apply {
            max = 90; progress = 70
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) { qText.text = "Quality: ${p + 10}" }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        ui.root.addView(q)
        ui.choice("Format", "fmt", listOf("JPG" to 0, "WEBP" to 1, "PNG" to 2), 0)
        ui.button("Save") { save() }
        ui.show()
    }

    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        val u = data?.data ?: return
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(u)?.use { BitmapFactory.decodeStream(it, null, o) }
        var s = 1
        while (maxOf(o.outWidth, o.outHeight) / s > 4096) s *= 2
        var b = contentResolver.openInputStream(u)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = s })
        } ?: return toast("Could not open photo")
        val rot = contentResolver.openInputStream(u)?.use {
            when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) {
                6 -> 90f; 3 -> 180f; 8 -> 270f; else -> 0f
            }
        } ?: 0f
        if (rot != 0f) b = Bitmap.createBitmap(b, 0, 0, b.width, b.height, Matrix().apply { postRotate(rot) }, true)
        bmp = b; transparent = false
        show("Loaded")
    }

    private fun show(msg: String) {
        img.setImageBitmap(bmp)
        info.text = "$msg: ${bmp!!.width}x${bmp!!.height}"
    }

    private fun removeBg() {
        val b = bmp ?: return toast("Pick a photo first")
        info.text = "Removing background (first use downloads a model)..."
        SubjectSegmentation.getClient(SubjectSegmenterOptions.Builder().enableForegroundBitmap().build())
            .process(InputImage.fromBitmap(b, 0))
            .addOnSuccessListener { r -> r.foregroundBitmap?.let { bmp = it; transparent = true; show("Background removed") } }
            .addOnFailureListener { info.text = "Failed. Needs Google Play services and internet on first use." }
    }

    @Suppress("DEPRECATION")
    private fun save() {
        val src = bmp ?: return toast("Pick a photo first")
        val w = width.text.toString().toIntOrNull()
        val out = if (w != null && w in 16 until src.width)
            Bitmap.createScaledBitmap(src, w, src.height * w / src.width, true) else src
        var f = ui.prefs.getInt("fmt", 0)
        if (transparent && f == 0) f = 2
        val webp = if (Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
        val (cf, mime, ext) = when (f) {
            0 -> Triple(Bitmap.CompressFormat.JPEG, "image/jpeg", "jpg")
            1 -> Triple(webp, "image/webp", "webp")
            else -> Triple(Bitmap.CompressFormat.PNG, "image/png", "png")
        }
        val bytes = ByteArrayOutputStream().also { out.compress(cf, q.progress + 10, it) }.toByteArray()
        saveToGallery(this, false, "AnyTools_${System.currentTimeMillis()}.$ext", mime) { it.write(bytes) }
        toast("Saved ${out.width}x${out.height}, ${bytes.size / 1024} KB in Pictures/AnyTools")
    }

    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_LONG).show()
}
