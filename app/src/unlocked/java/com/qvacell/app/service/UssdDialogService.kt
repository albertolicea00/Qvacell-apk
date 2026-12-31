package com.qvacell.app.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.telecom.PhoneAccountHandle
import android.telephony.TelephonyManager
import android.view.accessibility.AccessibilityEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.qvacell.app.data.SettingsDataStore
import com.qvacell.app.parsing.ParseResult
import com.qvacell.app.parsing.UssdParsers
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

/** Main-thread, single-use correlation. Android supplies no transaction ID for ACTION_CALL. */
internal class InquiryWindow {
    data class Request(val code: String, val sim: Int, val start: Long)
    private var pending: Request? = null

    fun begin(code: String?, sim: Int?, now: Long) {
        pending = if (code != null && code in UssdParsers.KNOWN_CODE_IDS && sim != null && sim >= 0)
            Request(code, sim, now) else null
    }

    fun receive(pkg: String?, eventTime: Long, now: Long, text: () -> String): Pair<Request, String>? {
        val request = pending ?: return null
        if (now - request.start !in 0L..20_000L) {
            pending = null
            return null
        }
        if (pkg != "com.android.phone" || eventTime !in request.start..now) return null
        val reply = text().trim()
        if (reply.length !in 1..2048 || MmiErrorClassifier.isMmiErrorResponse(reply)) return null
        val parsed = runCatching { UssdParsers.forCode(request.code).parse(reply) }.getOrNull()
        if (parsed !is ParseResult.Success || parsed.value.isEmpty()) return null
        pending = null
        return request to reply
    }

    fun clear() { pending = null }
}

class UssdDialogService : AccessibilityService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onServiceConnected() {
        connected = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (!connected || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || event.isPassword) return
        val (request, reply) = window.receive(
            event.packageName?.toString(), event.eventTime, SystemClock.uptimeMillis()
        ) { event.text.joinToString("\n") } ?: return
        scope.launch {
            try {
                val prefs = SettingsDataStore(applicationContext).simSelectorPreferences.first() ?: return@launch
                val line = SimUtils.resolveDashboardLine(applicationContext, prefs.selectedSlot, prefs.appearances)
                if (line.subscriptionId != request.sim) return@launch
                if (request.code in setOf("main-balance", "corp-balance") && request.code != line.balanceCodeId) return@launch
                DashboardDataRepository(applicationContext).recordUssdParse(
                    request.code, reply, subscriptionId = request.sim
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Never expose dialog contents in logs or retry the call on a storage failure.
            }
        }
    }

    override fun onInterrupt() = window.clear()

    override fun onUnbind(intent: Intent?): Boolean {
        connected = false
        window.clear()
        scope.coroutineContext.cancelChildren()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        connected = false
        window.clear()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private val window = InquiryWindow()
        internal var connected by mutableStateOf(false)
            private set

        internal fun onDial(context: Context, code: String?, account: PhoneAccountHandle?) {
            window.clear()
            if (!connected || code == null || code !in UssdParsers.KNOWN_CODE_IDS) return
            // With multiple lines require the actual account attached to the outgoing intent.
            val sim = runCatching {
                val active = SimUtils.getActiveSubscriptions(context)
                if (account != null && Build.VERSION.SDK_INT >= 30) {
                    context.getSystemService(TelephonyManager::class.java)
                        ?.createForPhoneAccountHandle(account)?.subscriptionId
                } else if (account == null) active.singleOrNull()?.subscriptionId else null
            }.getOrNull()
            window.begin(code, sim, SystemClock.uptimeMillis())
        }
    }
}
