package com.example.bridge

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color as AColor
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs

class OverlayService : Service() {

    companion object {
        const val ACTION_STOP = "ACTION_STOP"
        private const val CHANNEL_ID = "bridge_overlay"
        private const val NOTIF_ID = 1
        var isRunning = false
            private set
    }

    private lateinit var wm: WindowManager
    private val engine = BridgeEngine()

    private lateinit var bubble: TextView
    private lateinit var panel: LinearLayout
    private lateinit var slotViews: List<TextView>
    private lateinit var statusView: TextView
    private lateinit var colorRow: LinearLayout
    private lateinit var outcomeRow: LinearLayout

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        startForegroundCompat()
        buildBubble()
        buildPanel()
        refreshUi()
    }

    override fun onDestroy() {
        isRunning = false
        wm.removeView(bubble)
        wm.removeView(panel)
        super.onDestroy()
    }

    // ---------- Foreground notification ----------

    private fun startForegroundCompat() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Bong bóng", NotificationManager.IMPORTANCE_LOW)
        )
        val notif: Notification = Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("Bong bóng đang chạy")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .build()
        startForeground(NOTIF_ID, notif)
    }

    // ---------- Overlay helpers ----------

    private fun overlayParams(focusable: Boolean) = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else
            @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
        if (focusable) 0 else WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
        PixelFormat.TRANSLUCENT
    )

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    // ---------- Bubble (36px, kéo được, chạm để mở/đóng) ----------

    private fun buildBubble() {
        bubble = TextView(this).apply {
            val size = dp(36)
            layoutParams = LinearLayout.LayoutParams(size, size)
            gravity = Gravity.CENTER
            text = "B"
            setTextColor(AColor.WHITE)
            textSize = 12f
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(AColor.parseColor("#4F46E5"))
            }
        }

        val params = overlayParams(focusable = false).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = dp(200)
        }

        var downX = 0f; var downY = 0f
        var startX = 0; var startY = 0
        bubble.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX; downY = e.rawY
                    startX = params.x; startY = params.y
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = startX + (e.rawX - downX).toInt()
                    params.y = startY + (e.rawY - downY).toInt()
                    wm.updateViewLayout(bubble, params)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val moved = abs(e.rawX - downX) + abs(e.rawY - downY)
                    if (moved < dp(8)) togglePanel()
                    true
                }
                else -> false
            }
        }
        wm.addView(bubble, params)
    }

    // ---------- Panel (hiển thị khi bấm bong bóng) ----------

    private fun buildPanel() {
        slotViews = List(BridgeEngine.WINDOW) { i ->
            TextView(this).apply {
                textSize = 14f
                setTextColor(AColor.BLACK)
                text = "Lượt ${i + 1}: —"
            }
        }

        statusView = TextView(this).apply {
            textSize = 16f
            setTextColor(AColor.BLACK)
            setPadding(0, dp(8), 0, dp(8))
        }

        colorRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(Button(this@OverlayService).apply {
                text = "Đen"
                setOnClickListener { onColorPicked(Color.BLACK) }
            })
            addView(Button(this@OverlayService).apply {
                text = "Trắng"
                setOnClickListener { onColorPicked(Color.WHITE) }
            })
        }

        outcomeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(Button(this@OverlayService).apply {
                text = "THẮNG"
                setOnClickListener { engine.applyOutcome(true); refreshUi() }
            })
            addView(Button(this@OverlayService).apply {
                text = "THUA"
                setOnClickListener { engine.applyOutcome(false); refreshUi() }
            })
        }

        panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(12))
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(AColor.WHITE)
            }
            addView(TextView(context).apply {
                text = "Lượt mới nhất → 10"
                textSize = 13f
                setTextColor(AColor.DKGRAY)
            })
            slotViews.forEach { addView(it) }
            addView(statusView)
            addView(colorRow)
            addView(outcomeRow)
            addView(Button(context).apply {
                text = "Đóng"
                setOnClickListener { panel.visibility = View.GONE }
            })
            visibility = View.GONE
        }

        val params = overlayParams(focusable = false).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(8)
            y = dp(250)
            width = dp(300)
        }
        wm.addView(panel, params)
    }

    private fun togglePanel() {
        panel.visibility = if (panel.visibility == View.VISIBLE) View.GONE else View.VISIBLE
    }

    // ---------- Logic điều khiển UI ----------

    private fun onColorPicked(color: Color) {
        engine.addManual(color)
        refreshUi()
    }

    private fun refreshUi() {
        val results = engine.results
        slotViews.forEachIndexed { i, tv ->
            val name = results.getOrNull(i)?.label() ?: "—"
            tv.text = "Lượt ${i + 1}: $name"
        }

        if (engine.isCollecting) {
            statusView.text = "Nhập kết quả (${results.size}/${BridgeEngine.WINDOW})"
            colorRow.visibility = View.VISIBLE
            outcomeRow.visibility = View.GONE
        } else {
            val guess = engine.predict().label()
            statusView.text = "DỰ ĐOÁN: $guess"
            colorRow.visibility = View.GONE
            outcomeRow.visibility = View.VISIBLE
        }
    }
}
