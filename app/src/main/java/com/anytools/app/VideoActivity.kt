package com.anytools.app

import android.app.Activity
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.TextView
import android.widget.Toast
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.*
import java.io.File

@androidx.annotation.OptIn(UnstableApi::class)
class VideoActivity : Activity() {
    private var src: Uri? = null
    private var tr: Transformer? = null
    private val h = Handler(Looper.getMainLooper())
    private lateinit var ui: Ui
    private lateinit var info: TextView

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        ui = Ui(this, "video")
        ui.label("Video compressor", 22f)
        ui.button("Pick video") { startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).setType("video/*"), 1) }
        ui.choice("Resolution", "h", listOf("360p" to 360, "480p" to 480, "720p" to 720, "1080p" to 1080), 720)
        ui.choice("Quality", "vb", listOf("1 Mbps" to 1, "2 Mbps" to 2, "4 Mbps" to 4, "8 Mbps" to 8), 2)
        ui.button("Compress") { compress() }
        info = ui.label("No video selected", 14f)
        ui.label("Keep the app open while compressing.", 12f)
        ui.show()
    }

    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        src = data?.data ?: return
        info.text = "Video selected (${size(src!!)} MB)"
    }

    private fun size(u: Uri) = (contentResolver.openAssetFileDescriptor(u, "r")?.use { it.length } ?: 0) / 1048576

    private fun compress() {
        val u = src ?: return Toast.makeText(this, "Pick a video first", Toast.LENGTH_SHORT).show()
        val hh = ui.prefs.getInt("h", 720)
        val mr = MediaMetadataRetriever().apply { setDataSource(this@VideoActivity, u) }
        fun k(i: Int) = mr.extractMetadata(i)?.toIntOrNull() ?: 0
        val sh = if (k(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION) % 180 == 0)
            k(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT) else k(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
        mr.release()
        val fx: List<Effect> = if (sh > hh) listOf(Presentation.createForHeight(hh)) else listOf()
        val item = EditedMediaItem.Builder(MediaItem.fromUri(u)).setEffects(Effects(listOf(), fx)).build()
        val enc = DefaultEncoderFactory.Builder(this).setRequestedVideoEncoderSettings(
            VideoEncoderSettings.Builder().setBitrate(ui.prefs.getInt("vb", 2) * 1_000_000).build()).build()
        val tmp = File(cacheDir, "c.mp4").also { it.delete() }
        val t = Transformer.Builder(this).setVideoMimeType(MimeTypes.VIDEO_H264).setEncoderFactory(enc)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(c: Composition, r: ExportResult) {
                    h.removeCallbacksAndMessages(null)
                    saveToGallery(this@VideoActivity, true, "AnyTools_${System.currentTimeMillis()}.mp4", "video/mp4") { o ->
                        tmp.inputStream().use { it.copyTo(o) }
                    }
                    info.text = "Done: ${size(u)} MB to ${tmp.length() / 1048576} MB (Movies/AnyTools)"
                    tmp.delete()
                }
                override fun onError(c: Composition, r: ExportResult, e: ExportException) {
                    h.removeCallbacksAndMessages(null)
                    info.text = "Failed: ${e.message}"
                }
            }).build()
        tr = t
        t.start(item, tmp.absolutePath)
        val ph = ProgressHolder()
        h.post(object : Runnable {
            override fun run() {
                if (t.getProgress(ph) != Transformer.PROGRESS_STATE_NOT_STARTED) info.text = "Compressing... ${ph.progress}%"
                h.postDelayed(this, 500)
            }
        })
    }

    override fun onDestroy() {
        h.removeCallbacksAndMessages(null)
        tr?.cancel()
        super.onDestroy()
    }
}
