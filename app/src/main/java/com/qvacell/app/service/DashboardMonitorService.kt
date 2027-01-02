package com.qvacell.app.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.TrafficStats
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.qvacell.app.MainActivity
import com.qvacell.app.R
import com.qvacell.app.data.SettingsDataStore
import com.qvacell.app.model.DashboardValueSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

class DashboardMonitorService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var monitorJob: Job? = null
    private var tickerJob: Job? = null

    private lateinit var settings: SettingsDataStore
    private lateinit var repository: DashboardDataRepository
    private lateinit var cellularMonitor: CellularMonitor
    private lateinit var notificationManager: NotificationManager
    private lateinit var windowManager: WindowManager
    private lateinit var powerManager: PowerManager

    private var bubbleView: LinearLayout? = null
    private var bubbleTextView: TextView? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var bubbleCompact = false
    private var lastTapAt = 0L

    private var latestNotifEnabled = false
    private var latestNotifMetrics: Set<String> = SettingsDataStore.DEFAULT_LIVE_METRICS
    private var latestBubbleEnabled = false
    private var latestBubbleMetrics: Set<String> = SettingsDataStore.DEFAULT_LIVE_METRICS
    private var latestValues: Map<String, DashboardValueSnapshot> = emptyMap()
    private var latestDownBps = 0L
    private var latestUpBps = 0L
    private var latestNetworkType: String? = null

    private var lastRxBytes = TrafficStats.UNSUPPORTED.toLong()
    private var lastTxBytes = TrafficStats.UNSUPPORTED.toLong()
    private var lastSampleAt = 0L

    override fun onCreate() {
        super.onCreate()
        settings = SettingsDataStore(this)
        repository = DashboardDataRepository(this)
        cellularMonitor = CellularMonitor(this)
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            scope.launch {
                settings.setPersistentNotifEnabled(false)
                settings.setFloatingBubbleEnabled(false)
                removeBubble()
                stopForegroundCompat()
                stopSelf()
            }
            return START_NOT_STICKY
        }

        val initialNotif = buildNotification(listOf(getString(R.string.monitor_notif_empty)))
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else 0
        ServiceCompat.startForeground(this, NOTIF_ID, initialNotif, fgsType)

        if (monitorJob == null) startObserving()
        return START_STICKY
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun startObserving() {
        val valuesFlow = settings.selectedSimSlot
            .distinctUntilChanged()
            .flatMapLatest { slot ->
                val sims = SimUtils.getActiveSubscriptions(this)
                val resolved = SimUtils.resolveSelectedSlot(this, slot)
                val subId = sims.firstOrNull { it.simSlotIndex == resolved }?.subscriptionId
                if (subId != null) repository.observeCurrentValues(subId)
                else flowOf(emptyMap())
            }

        monitorJob = scope.launch {
            combine(
                settings.persistentNotifEnabled,
                settings.persistentNotifMetrics,
                settings.floatingBubbleEnabled,
                settings.floatingBubbleMetrics,
                valuesFlow
            ) { notifEnabled, notifMetrics, bubbleEnabled, bubbleMetrics, values ->
                MonitorState(notifEnabled, notifMetrics, bubbleEnabled, bubbleMetrics, values)
            }.collect { state ->
                latestNotifEnabled = state.notifEnabled
                latestNotifMetrics = state.notifMetrics
                latestBubbleEnabled = state.bubbleEnabled
                latestBubbleMetrics = state.bubbleMetrics
                latestValues = state.values

                if (!state.notifEnabled && !state.bubbleEnabled) {
                    removeBubble()
                    stopForegroundCompat()
                    stopSelf()
                    return@collect
                }
                renderAll()
            }
        }

        tickerJob = scope.launch(Dispatchers.Default) {
            while (isActive) {
                val wantsSpeed = (latestNotifEnabled && DashboardMetric.NETWORK_SPEED.key in latestNotifMetrics) ||
                    (latestBubbleEnabled && DashboardMetric.NETWORK_SPEED.key in latestBubbleMetrics)
                if (wantsSpeed && powerManager.isInteractive) {
                    sampleTrafficAndNetwork()
                    launch(Dispatchers.Main.immediate) { renderAll() }
                } else {
                    lastSampleAt = 0L
                }
                delay(TICK_INTERVAL_MS)
            }
        }
    }

    private fun sampleTrafficAndNetwork() {
        cellularMonitor.refresh()
        latestNetworkType = cellularMonitor.networkType.value

        val now = System.currentTimeMillis()
        val rx = TrafficStats.getTotalRxBytes()
        val tx = TrafficStats.getTotalTxBytes()
        if (rx != TrafficStats.UNSUPPORTED.toLong() && tx != TrafficStats.UNSUPPORTED.toLong()) {
            if (lastSampleAt > 0L && now > lastSampleAt &&
                lastRxBytes != TrafficStats.UNSUPPORTED.toLong() &&
                lastTxBytes != TrafficStats.UNSUPPORTED.toLong()
            ) {
                val dt = (now - lastSampleAt) / 1000.0
                if (dt > 0.0) {
                    latestDownBps = ((rx - lastRxBytes).coerceAtLeast(0L) / dt).toLong()
                    latestUpBps = ((tx - lastTxBytes).coerceAtLeast(0L) / dt).toLong()
                }
            }
            lastRxBytes = rx
            lastTxBytes = tx
            lastSampleAt = now
        }
    }

    private fun labels(): LiveMetricLabels = LiveMetricLabels(
        balance = getString(R.string.monitor_metric_balance),
        data = getString(R.string.monitor_metric_data),
        voice = getString(R.string.monitor_metric_voice),
        sms = getString(R.string.monitor_metric_sms),
        bonus = getString(R.string.monitor_metric_bonus),
        rechargeLimit = getString(R.string.monitor_metric_recharge_limit)
    )

    private fun renderAll() {
        val metricLabels = labels()
        val notifLines = formatLiveMetrics(
            selectedKeys = latestNotifMetrics,
            values = latestValues,
            networkType = latestNetworkType,
            downBytesPerSec = latestDownBps,
            upBytesPerSec = latestUpBps,
            labels = metricLabels
        )
        notificationManager.notify(NOTIF_ID, buildNotification(notifLines))

        if (latestBubbleEnabled && Settings.canDrawOverlays(this)) {
            val bubbleLines = formatLiveMetrics(
                selectedKeys = latestBubbleMetrics,
                values = latestValues,
                networkType = latestNetworkType,
                downBytesPerSec = latestDownBps,
                upBytesPerSec = latestUpBps,
                labels = metricLabels
            )
            ensureBubble()
            val text = when {
                bubbleLines.isEmpty() -> getString(R.string.monitor_notif_empty)
                bubbleCompact -> bubbleLines.first()
                else -> bubbleLines.joinToString("\n")
            }
            bubbleTextView?.text = text
        } else {
            removeBubble()
        }
    }

    private fun buildNotification(lines: List<String>): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, DashboardMonitorService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val summary = if (lines.isEmpty()) getString(R.string.monitor_notif_empty) else lines.joinToString(" · ")
        val style = NotificationCompat.InboxStyle().setBigContentTitle(getString(R.string.monitor_notif_title))
        if (lines.isEmpty()) {
            style.addLine(getString(R.string.monitor_notif_empty))
        } else {
            lines.forEach { style.addLine(it) }
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(getString(R.string.monitor_notif_title))
            .setContentText(summary)
            .setStyle(style)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openIntent)
            .addAction(0, getString(R.string.monitor_notif_stop), stopIntent)
            .build()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun ensureBubble() {
        if (bubbleView != null) return
        val prefs = getSharedPreferences(BUBBLE_PREFS, Context.MODE_PRIVATE)
        val dp = { v: Int ->
            TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(8), dp(8), dp(8))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(18).toFloat()
                setColor(0xDD1C1F26.toInt())
                setStroke(dp(1), 0x55FFFFFF)
            }
        }

        val textView = TextView(this).apply {
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            maxLines = 8
        }

        val closeView = TextView(this).apply {
            text = "×"
            setTextColor(0xCCFFFFFF.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setPadding(dp(10), dp(2), dp(4), dp(2))
            setOnClickListener {
                scope.launch { settings.setFloatingBubbleEnabled(false) }
            }
        }

        container.addView(textView)
        container.addView(closeView)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = prefs.getInt(KEY_BUBBLE_X, dp(20))
            y = prefs.getInt(KEY_BUBBLE_Y, dp(180))
        }

        var initialX = 0
        var initialY = 0
        var downRawX = 0f
        var downRawY = 0f
        var moved = false

        container.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    downRawX = event.rawX
                    downRawY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downRawX).toInt()
                    val dy = (event.rawY - downRawY).toInt()
                    if (abs(dx) > dp(4) || abs(dy) > dp(4)) moved = true
                    params.x = (initialX + dx).coerceAtLeast(0)
                    params.y = (initialY + dy).coerceAtLeast(0)
                    runCatching { windowManager.updateViewLayout(container, params) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (moved) {
                        prefs.edit()
                            .putInt(KEY_BUBBLE_X, params.x)
                            .putInt(KEY_BUBBLE_Y, params.y)
                            .apply()
                    } else {
                        val now = System.currentTimeMillis()
                        if (now - lastTapAt < 350L) {
                            startActivity(Intent(this, MainActivity::class.java).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            })
                        } else {
                            bubbleCompact = !bubbleCompact
                            renderAll()
                        }
                        lastTapAt = now
                    }
                    true
                }
                else -> false
            }
        }

        runCatching {
            windowManager.addView(container, params)
            bubbleView = container
            bubbleTextView = textView
            bubbleParams = params
        }
    }

    private fun removeBubble() {
        val view = bubbleView ?: return
        runCatching { windowManager.removeView(view) }
        bubbleView = null
        bubbleTextView = null
        bubbleParams = null
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        notificationManager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_dashboard_live),
                NotificationManager.IMPORTANCE_LOW
            ).apply { setShowBadge(false) }
        )
    }

    private fun stopForegroundCompat() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    }

    override fun onDestroy() {
        removeBubble()
        monitorJob?.cancel()
        tickerJob?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private data class MonitorState(
        val notifEnabled: Boolean,
        val notifMetrics: Set<String>,
        val bubbleEnabled: Boolean,
        val bubbleMetrics: Set<String>,
        val values: Map<String, DashboardValueSnapshot>
    )

    companion object {
        const val CHANNEL_ID = "dashboard_live"
        private const val NOTIF_ID = 4201
        private const val ACTION_STOP = "com.qvacell.app.action.STOP_DASHBOARD_MONITOR"
        private const val TICK_INTERVAL_MS = 1500L
        private const val BUBBLE_PREFS = "floating_bubble_prefs"
        private const val KEY_BUBBLE_X = "bubble_x"
        private const val KEY_BUBBLE_Y = "bubble_y"

        suspend fun sync(context: Context) {
            val appContext = context.applicationContext
            val settings = SettingsDataStore(appContext)
            val shouldRun = settings.persistentNotifEnabled.first() || settings.floatingBubbleEnabled.first()
            val intent = Intent(appContext, DashboardMonitorService::class.java)
            if (shouldRun) {
                ContextCompat.startForegroundService(appContext, intent)
            } else {
                appContext.stopService(intent)
            }
        }
    }
}
