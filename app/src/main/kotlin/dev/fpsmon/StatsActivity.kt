package dev.fpsmon

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.*
import java.io.File

class StatsActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val name = intent.getStringExtra("f") ?: return finish()
        val rows = File(getExternalFilesDir(null), name).readLines().drop(1).mapNotNull {
            val p = it.split(',', limit = 3)
            val t = p.getOrNull(0)?.toLongOrNull()
            val f = p.getOrNull(1)?.toFloatOrNull()
            if (t != null && f != null) Triple(t, f, p.getOrNull(2).orEmpty()) else null
        }
        val sorted = rows.map { it.second }.sorted()
        val ft = rows.flatMap { r ->
            r.third.split(';').mapNotNull { it.toFloatOrNull()?.takeIf { v -> v > 0f } }
        }.sorted()
        val low = if (ft.isEmpty()) sorted.take(maxOf(1, sorted.size / 100)).average()
        else 1000.0 / ft[minOf((ft.size * 0.99).toInt(), ft.size - 1)]
        val stats = if (sorted.isEmpty()) "Tidak ada data" else
            "Avg %.1f   Min %.0f   Max %.0f\n1%% low %.1f%s".format(
                sorted.average(), sorted.first(), sorted.last(), low,
                if (ft.isEmpty()) " (perkiraan)" else ""
            )
        val chart = LineChartView(this).apply {
            set(rows.map { it.first }.toLongArray(), rows.map { it.second }.toFloatArray())
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 96, 32, 32)
            addView(TextView(context).apply {
                text = name.removePrefix("rec_").removeSuffix(".csv").substringBeforeLast('_')
                textSize = 18f
            })
            addView(TextView(context).apply { text = stats; setPadding(0, 16, 0, 32) })
            addView(chart, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
            addView(Button(context).apply {
                text = "Buka CSV"
                setOnClickListener {
                    val i = Intent(Intent.ACTION_VIEW)
                        .setDataAndType(Uri.parse("content://dev.fpsmon.files/$name"), "text/csv")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    startActivity(Intent.createChooser(i, null))
                }
            })
        })
    }
    
    private fun open(f: File) {
        val i = Intent(Intent.ACTION_VIEW)
            .setDataAndType(Uri.parse("content://dev.fpsmon.files/${f.name}"), "text/csv")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        startActivity(Intent.createChooser(i, null))
    }
}