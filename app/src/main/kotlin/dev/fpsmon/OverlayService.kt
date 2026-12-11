package dev.fpsmon

import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class OverlayService : Service() {
    private lateinit var wm: WindowManager
    private lateinit var tv: TextView
    private val ui = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadScheduledExecutor()
    private val sampler = FpsSampler(RootShell())

    override fun onCreate() {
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
            setTextColor(Color.GREEN)
            setBackgroundColor(0x99000000.toInt())
            setPadding(16, 8, 16, 8)
            text = "-- FPS"
        }
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START }
        wm.addView(tv, lp)

        worker.scheduleWithFixedDelay({
            val fps = runCatching { sampler.sample() }.getOrDefault(0.0)
            ui.post { tv.text = "%.0f FPS".format(fps) }
        }, 0, 1, TimeUnit.SECONDS)
    }

    override fun onDestroy() {
        worker.shutdownNow()
        wm.removeView(tv)
    }

    override fun onBind(i: Intent?) = null
}
