package dev.fpsmon

import android.app.AlertDialog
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
    private lateinit var app: Button
    private lateinit var list: ListView
    private var files = emptyList<File>()
    private var fmt = java.text.SimpleDateFormat("dd MMM HH:mm", java.util.Locale.getDefault())

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        sw = Switch(this).apply {
            text = "Overlay"
            setOnClickListener { toggleOverlay(isChecked) }
        }
        btn = Button(this).apply { setOnClickListener { toggleRec() } }
        app = Button(this).apply { setOnClickListener { pickApp() } }
        list = ListView(this).apply {
            setOnItemClickListener { _, _, i, _ ->
                startActivity(Intent(context, StatsActivity::class.java).putExtra("f", files[i].name))
            }
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 96, 32, 32)
            addView(sw, MATCH_PARENT, -2)
            addView(btn, MATCH_PARENT, -2)
            addView(app, MATCH_PARENT, -2)
            addView(list, MATCH_PARENT, 0).also { (list.layoutParams as LinearLayout.LayoutParams).weight = 1f }
        })
    }

    override fun onResume() {
        super.onResume()
        sw.isChecked = prefs.getBoolean("on", false)
        showRec(prefs.getBoolean("rec", false))
        showTarget()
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
        val pkg = prefs.getString("target", null)
        val start = !prefs.getBoolean("rec", false)
        if (start && pkg == null) { Toast.makeText(this, "Pilih aplikasi dulu", Toast.LENGTH_SHORT).show(); return }
        startService(
            Intent(this, OverlayService::class.java)
                .setAction(if (start) "rec.start" else "rec.stop").putExtra("pkg", pkg)
        )
        prefs.edit().putBoolean("rec", start).apply()
        showRec(start)
        list.postDelayed(::refresh, 500)
    }

    private fun showTarget() { app.text = prefs.getString("target", null) ?: "Pilih aplikasi" }

    private fun pickApp() {
        val pm = packageManager
        val apps = pm.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0
        ).map { it.loadLabel(pm).toString() to it.activityInfo.packageName }
            .sortedBy { it.first.lowercase() }
        AlertDialog.Builder(this)
            .setItems(apps.map { it.first }.toTypedArray()) { _, i ->
                prefs.edit().putString("target", apps[i].second).apply()
                showTarget()
            }.show()
    }

    private fun showRec(on: Boolean) { btn.text = if (on) "Stop record" else "Start record" }

    private val legacy = Regex("""rec_\d+\.csv""")

    private fun refresh() {
        files = getExternalFilesDir(null)?.listFiles { f -> f.extension == "csv" }
            ?.filterNot { f -> legacy.matches(f.name) && f.delete() }
            ?.sortedByDescending { it.lastModified() } ?: emptyList()
        list.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, files.map {
            val p = it.name.removePrefix("rec_").removeSuffix(".csv")
            "${p.substringBeforeLast('_')}\n${fmt.format(it.lastModified())} · ${it.length() / 1024} KB"
        })    
    }
}