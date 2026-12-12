package dev.fpsmon

import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.drawable.GradientDrawable   
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.TextView
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class OverlayService : Service() {
    private lateinit var wm: WindowManager
    private lateinit var tv: TextView
    private lateinit var lp: WindowManager.LayoutParams
    private val prefs by lazy { getSharedPreferences("overlay", MODE_PRIVATE) }
    private val ui = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadScheduledExecutor()
    private val sampler = FpsSampler(RootShell())
    @Volatile private var rec: Recorder? = null

    override fun onCreate() {
        Log.init(this)
        prefs.edit().putBoolean("on", true).apply()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("fps", "FPS", NotificationManager.IMPORTANCE_LOW))
        val n = Notification.Builder(this, "fps")
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .setContentTitle("FPS overlay").build()
        if (Build.VERSION.SDK_INT >= 29)
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(1, n)

        wm = getSystemService(WindowManager::class.java)
        tv = TextView(this).apply {
            setPadding(24, 12, 24, 12)
            text = "--"
        }
        applyTheme()
        lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = prefs.getInt("x", 0)
            y = prefs.getInt("y", 100)
        }
        var sx = 0; var sy = 0; var tx = 0f; var ty = 0f
        tv.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { sx = lp.x; sy = lp.y; tx = e.rawX; ty = e.rawY }
                MotionEvent.ACTION_MOVE -> {
                    lp.x = sx + (e.rawX - tx).toInt()
                    lp.y = sy + (e.rawY - ty).toInt()
                    wm.updateViewLayout(tv, lp)
                }
                MotionEvent.ACTION_UP -> savePos()
            }
            true
        }
        wm.addView(tv, lp)

        worker.scheduleWithFixedDelay({
            val fps = runCatching { sampler.sample() }
                .onFailure { Log.d("ERR ${it.stackTraceToString().take(600)}") }
                .getOrDefault(0.0)
            rec?.add(fps)
            ui.post { tv.text = "%.0f".format(fps) }
        }, 0, 1, TimeUnit.SECONDS)
    }

    override fun onDestroy() {
        worker.shutdownNow()
        savePos()
        prefs.edit().putBoolean("on", false).putBoolean("rec", false).apply()
        wm.removeView(tv)
    }
    
    override fun onConfigurationChanged(c: Configuration) {
        super.onConfigurationChanged(c)
        applyTheme()
    }

    private fun applyTheme() {
        val dark = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
            Configuration.UI_MODE_NIGHT_YES
        tv.setTextColor(if (dark) Color.WHITE else Color.BLACK)
        tv.background = GradientDrawable().apply {
            cornerRadius = 16 * resources.displayMetrics.density
            setColor(if (dark) 0xCC000000.toInt() else 0xCCFFFFFF.toInt())
        }
    }

    private fun savePos() = prefs.edit().putInt("x", lp.x).putInt("y", lp.y).apply()

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        when (i?.action) {
            "rec.start" -> { rec = Recorder(this); prefs.edit().putBoolean("rec", true).apply() }
            "rec.stop" -> { rec = null; prefs.edit().putBoolean("rec", false).apply() }
        }
        return START_STICKY
    }

    override fun onBind(i: Intent?) = null
}
