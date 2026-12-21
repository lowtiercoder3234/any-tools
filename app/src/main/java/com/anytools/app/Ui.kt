package com.anytools.app

import android.app.Activity
import android.content.ContentValues
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.provider.MediaStore
import android.view.Gravity
import android.view.View
import android.widget.*
import java.io.OutputStream

class Ui(private val a: Activity, name: String) {
    private val dark = (a.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    private val bg = if (dark) 0xFF111218.toInt() else 0xFFF6F6FA.toInt()
    private val card = if (dark) 0xFF1E2029.toInt() else 0xFFFFFFFF.toInt()
    private val text = if (dark) 0xFFEDEEF7.toInt() else 0xFF1B1C2E.toInt()
    private val muted = if (dark) 0xFF9A9CB0.toInt() else 0xFF6B6D80.toInt()
    private val accent = 0xFF6366F1.toInt()
    private val light = Typeface.create("sans-serif-light", Typeface.NORMAL)
    private fun dp(v: Int) = (v * a.resources.displayMetrics.density).toInt()
    private fun round(c: Int, r: Int) = GradientDrawable().apply { setColor(c); cornerRadius = dp(r).toFloat() }

    val prefs = a.getSharedPreferences(name, Activity.MODE_PRIVATE)
    val root = LinearLayout(a).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(20), dp(28), dp(20), dp(28))
    }

    fun label(t: String, size: Float = 16f) = TextView(a).apply {
        text = t; textSize = size; typeface = light
        setTextColor(if (size <= 14f) muted else text)
        setPadding(0, dp(if (size >= 20f) 8 else 14), 0, dp(6))
    }.also { root.addView(it) }

    fun button(t: String, run: () -> Unit) = Button(a).apply {
        text = t; isAllCaps = false; typeface = light; textSize = 16f
        setTextColor(0xFFFFFFFF.toInt()); background = round(accent, 14); stateListAnimator = null
        setOnClickListener { run() }
        layoutParams = LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(10) }
    }.also { root.addView(it) }

    fun card(icon: Int, title: String, sub: String, run: () -> Unit) {
        val row = LinearLayout(a).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16)); background = round(card, 18)
            setOnClickListener { run() }
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) }
        }
        row.addView(ImageView(a).apply {
            setImageResource(icon); setColorFilter(accent); setPadding(dp(11), dp(11), dp(11), dp(11))
            background = round((accent and 0xFFFFFF) or 0x22000000, 14)
            layoutParams = LinearLayout.LayoutParams(dp(48), dp(48))
        })
        val col = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), 0, 0, 0) }
        col.addView(TextView(a).apply { this.text = title; textSize = 17f; typeface = light; setTextColor(text) })
        col.addView(TextView(a).apply { this.text = sub; textSize = 13f; typeface = light; setTextColor(muted) })
        row.addView(col)
        root.addView(row)
    }

    fun choice(title: String, key: String, items: List<Pair<String, Int>>, def: Int) {
        label(title)
        val g = RadioGroup(a).apply { orientation = RadioGroup.HORIZONTAL }
        val saved = prefs.getInt(key, def)
        items.forEach { (n, v) ->
            val r = RadioButton(a).apply {
                text = n; id = View.generateViewId(); typeface = light
                setTextColor(text.let { this@Ui.text }); buttonTintList = ColorStateList.valueOf(accent)
            }
            g.addView(r)
            if (v == saved) g.check(r.id)
            r.setOnClickListener { prefs.edit().putInt(key, v).apply() }
        }
        root.addView(g)
    }

    fun show() {
        a.window.statusBarColor = bg; a.window.navigationBarColor = bg
        a.setContentView(ScrollView(a).apply { setBackgroundColor(bg); addView(root) })
    }
}

fun Activity.work(tv: TextView, busy: String, job: () -> String) {
    tv.text = busy
    Thread {
        val r = try { job() } catch (e: Throwable) { "Failed: ${e.message}" }
        runOnUiThread { tv.text = r }
    }.start()
}

fun saveTo(a: Activity, col: Uri, dir: String, name: String, mime: String, write: (OutputStream) -> Unit) {
    val v = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, name)
        put(MediaStore.MediaColumns.MIME_TYPE, mime)
        put(MediaStore.MediaColumns.RELATIVE_PATH, dir)
        put(MediaStore.MediaColumns.IS_PENDING, 1)
    }
    val u = a.contentResolver.insert(col, v)!!
    a.contentResolver.openOutputStream(u)!!.use { write(it) }
    a.contentResolver.update(u, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
}

fun saveToGallery(a: Activity, video: Boolean, name: String, mime: String, write: (OutputStream) -> Unit) =
    if (video) saveTo(a, MediaStore.Video.Media.EXTERNAL_CONTENT_URI, "Movies/AnyTools", name, mime, write)
    else saveTo(a, MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "Pictures/AnyTools", name, mime, write)

fun saveDoc(a: Activity, name: String, write: (OutputStream) -> Unit) =
    saveTo(a, MediaStore.Files.getContentUri("external"), "Documents/AnyTools", name, "application/pdf", write)
