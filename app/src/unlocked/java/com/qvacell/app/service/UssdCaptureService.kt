package com.qvacell.app.service

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.telephony.TelephonyManager
import com.qvacell.app.model.UssdCode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

sealed interface UssdCaptureResult {
    data class Success(val response: String) : UssdCaptureResult
    data class Failure(val reason: String) : UssdCaptureResult
}

/**
 * Wraps TelephonyManager.sendUssdRequest (API 26+) — silent capture of a USSD response's reply
 * text, bypassing the system dialer. ETECSA's gateway reliability through this API is unverified
 * (some carriers route the reply as an OS-level dialog the callback never sees).
 * Requires CALL_PHONE (already granted for Compras).
 */
object UssdCaptureService {
    private const val TIMEOUT_MILLIS = 15_000L

    suspend fun requestUssd(
        context: Context,
        code: UssdCode,
        subscriptionId: Int?
    ): UssdCaptureResult {
        if (!DialService.hasCallPermission(context)) {
            return UssdCaptureResult.Failure("permission_denied")
        }

        val baseTelephonyManager = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
        val telephonyManager = subscriptionId?.let { baseTelephonyManager.createForSubscriptionId(it) }
            ?: baseTelephonyManager
        val deferred = CompletableDeferred<UssdCaptureResult>()

        try {
            telephonyManager.sendUssdRequest(
                code.resolvedCode(),
                object : TelephonyManager.UssdResponseCallback() {
                    override fun onReceiveUssdResponse(
                        telephonyManager: TelephonyManager,
                        request: String,
                        response: CharSequence
                    ) {
                        deferred.complete(UssdCaptureResult.Success(response.toString()))
                    }

                    override fun onReceiveUssdResponseFailed(
                        telephonyManager: TelephonyManager,
                        request: String,
                        failureCode: Int
                    ) {
                        deferred.complete(UssdCaptureResult.Failure("carrier_failure_$failureCode"))
                    }
                },
                Handler(Looper.getMainLooper())
            )
        } catch (e: SecurityException) {
            return UssdCaptureResult.Failure("security_exception")
        } catch (e: IllegalArgumentException) {
            return UssdCaptureResult.Failure("invalid_subscription")
        } catch (e: UnsupportedOperationException) {
            return UssdCaptureResult.Failure("unsupported")
        }

        return withTimeoutOrNull(TIMEOUT_MILLIS) { deferred.await() }
            ?: UssdCaptureResult.Failure("timeout")
    }
}
