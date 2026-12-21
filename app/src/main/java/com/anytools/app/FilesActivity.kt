package com.anytools.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract as DC
import android.text.format.Formatter
import android.widget.*

class FilesActivity : Activity() {
    private class F(val id: String, val name: String, val size: Long, val dir: Boolean)
    private lateinit var ui: Ui
    private lateinit var info: TextView
    private lateinit var prefix: EditText
    private lateinit var find: EditText
    private lateinit var repl: EditText
    private lateinit var box: LinearLayout
    private var tree: Uri? = null
    private val checks = mutableListOf<Pair<CheckBox, F>>()

    private fun field(h: String) = EditText(this).apply { hint = h }.also { ui.root.addView(it) }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        ui = Ui(this, "files")
        ui.label("Files", 22f)
        ui.button("Pick folder") { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), 1) }
        info = ui.label("No folder selected", 14f)
        ui.label("Rename all files by number")
        prefix = field("Prefix, e.g. Trip_")
        ui.button("Rename by number") { ask("Rename every file in this folder?") { number() } }
        ui.label("Replace text in file names")
        find = field("Find"); repl = field("Replace with")
        ui.button("Replace in names") { ask("Rename matching files?") { replace() } }
        ui.label("Find big files")
        ui.button("Show 15 largest files") { largest() }
        box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        ui.root.addView(box)
        ui.button("Delete checked files") { ask("Permanently delete the checked files?") { delete() } }
        ui.show()
    }

    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        tree = data?.data ?: return
        info.text = "Folder ready: ${kids(root()).count { !it.dir }} files"
    }

    private fun root() = DC.getTreeDocumentId(tree)
    private fun uri(f: F) = DC.buildDocumentUriUsingTree(tree, f.id)

    private fun kids(id: String): List<F> {
        val out = mutableListOf<F>()
        val cols = arrayOf(DC.Document.COLUMN_DOCUMENT_ID, DC.Document.COLUMN_DISPLAY_NAME, DC.Document.COLUMN_SIZE, DC.Document.COLUMN_MIME_TYPE)
        contentResolver.query(DC.buildChildDocumentsUriUsingTree(tree, id), cols, null, null, null)?.use { c ->
            while (c.moveToNext()) out += F(c.getString(0), c.getString(1), c.getLong(2), c.getString(3) == DC.Document.MIME_TYPE_DIR)
        }
        return out
    }

    private fun all(id: String, out: MutableList<F> = mutableListOf()): MutableList<F> {
        kids(id).forEach { if (it.dir) { if (out.size < 5000) all(it.id, out) } else out += it }
        return out
    }

    private fun ask(m: String, run: () -> Unit) {
        if (tree == null) return Toast.makeText(this, "Pick a folder first", Toast.LENGTH_SHORT).show()
        AlertDialog.Builder(this).setMessage(m).setPositiveButton("Yes") { _, _ -> run() }.setNegativeButton("Cancel", null).show()
    }

    private fun number() = work(info, "Renaming...") {
        val fs = kids(root()).filter { !it.dir }.sortedBy { it.name.lowercase() }
        val pad = maxOf(3, fs.size.toString().length)
        var ok = 0
        fs.forEachIndexed { i, f ->
            val ext = f.name.substringAfterLast('.', "").let { if (it.isEmpty()) "" else ".$it" }
            if (DC.renameDocument(contentResolver, uri(f), prefix.text.toString() + (i + 1).toString().padStart(pad, '0') + ext) != null) ok++
        }
        "Renamed $ok of ${fs.size} files"
    }

    private fun replace() = work(info, "Renaming...") {
        val from = find.text.toString()
        if (from.isEmpty()) return@work "Enter text to find"
        val fs = kids(root()).filter { !it.dir && it.name.contains(from) }
        var ok = 0
        fs.forEach { if (DC.renameDocument(contentResolver, uri(it), it.name.replace(from, repl.text.toString())) != null) ok++ }
        "Renamed $ok files"
    }

    private fun largest() {
        if (tree == null) return Toast.makeText(this, "Pick a folder first", Toast.LENGTH_SHORT).show()
        info.text = "Scanning..."
        Thread {
            val big = all(root()).sortedByDescending { it.size }.take(15)
            runOnUiThread {
                box.removeAllViews(); checks.clear()
                big.forEach { f ->
                    val c = CheckBox(this).apply { text = "${f.name}\n${Formatter.formatShortFileSize(this@FilesActivity, f.size)}" }
                    box.addView(c); checks += c to f
                }
                info.text = "Found ${big.size} files"
            }
        }.start()
    }

    private fun delete() {
        val sel = checks.filter { it.first.isChecked }
        var ok = 0
        sel.forEach { if (runCatching { DC.deleteDocument(contentResolver, uri(it.second)) }.getOrDefault(false)) ok++ }
        sel.forEach { box.removeView(it.first) }
        checks.removeAll(sel)
        info.text = "Deleted $ok files"
    }
}
