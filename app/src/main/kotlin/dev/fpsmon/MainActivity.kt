package dev.fpsmon

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.*
import java.io.File

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("overlay", MODE_PRIVATE) }
    private lateinit var sw: Switch
    private lateinit var btn: Button
    private lateinit var list: ListView
    private var files = emptyList<File>()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        sw = Switch(this).apply {
            text = "Overlay"
            setOnClickListener { toggleOverlay(isChecked) }
        }
        btn = Button(this).apply { setOnClickListener { toggleRec() } }
        list = ListView(this).apply {
            setOnItemClickListener { _, _, i, _ -> open(files[i]) }
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 96, 32, 32)
            addView(sw, MATCH_PARENT, -2)
            addView(btn, MATCH_PARENT, -2)
            addView(list, MATCH_PARENT, 0).also { (list.layoutParams as LinearLayout.LayoutParams).weight = 1f }
        })
    }

    override fun onResume() {
        super.onResume()
        sw.isChecked = prefs.getBoolean("on", false)
        showRec(prefs.getBoolean("rec", false))
        refresh()
    }

    private fun toggleOverlay(on: Boolean) {
        if (!on) { stopService(Intent(this, OverlayService::class.java)); showRec(false); return }
        if (!Settings.canDrawOverlays(this)) {
            sw.isChecked = false
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        startForegroundService(Intent(this, OverlayService::class.java))
    }

    private fun toggleRec() {
        if (!sw.isChecked) { Toast.makeText(this, "Aktifkan overlay dulu", Toast.LENGTH_SHORT).show(); return }
        val start = !prefs.getBoolean("rec", false)
        startService(Intent(this, OverlayService::class.java).setAction(if (start) "rec.start" else "rec.stop"))
        prefs.edit().putBoolean("rec", start).apply()
        showRec(start)
        list.postDelayed(::refresh, 500)
    }

    private fun showRec(on: Boolean) { btn.text = if (on) "Stop record" else "Start record" }

    private fun refresh() {
        files = getExternalFilesDir(null)?.listFiles { f -> f.extension == "csv" }
            ?.sortedByDescending { it.lastModified() } ?: emptyList()
        list.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1,
            files.map { "${it.name}  (${it.length() / 1024} KB)" })
    }

    private fun open(f: File) {
        val i = Intent(Intent.ACTION_VIEW)
            .setDataAndType(Uri.parse("content://dev.fpsmon.files/${f.name}"), "text/csv")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        startActivity(Intent.createChooser(i, null))
    }
}