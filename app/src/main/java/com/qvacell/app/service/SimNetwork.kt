package com.qvacell.app.service

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.telephony.TelephonyManager
import android.telephony.TelephonyManager.*
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

internal fun networkGeneration(type: Int): String? = when (type) {
    NETWORK_TYPE_NR -> "5G"
    NETWORK_TYPE_LTE -> "4G"
    NETWORK_TYPE_UMTS, NETWORK_TYPE_HSDPA, NETWORK_TYPE_HSUPA,
    NETWORK_TYPE_HSPA, NETWORK_TYPE_HSPAP, NETWORK_TYPE_TD_SCDMA -> "3G"
    NETWORK_TYPE_GSM, NETWORK_TYPE_GPRS, NETWORK_TYPE_EDGE -> "2G"
    else -> null
}

internal fun observeSimNetwork(context: Context, subscriptionId: Int) = flow {
    val manager = context.getSystemService(TelephonyManager::class.java)
        ?.createForSubscriptionId(subscriptionId) ?: return@flow
    while (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) ==
        PackageManager.PERMISSION_GRANTED) {
        // A secondary SIM may have voice service only.
        val generation = try {
            networkGeneration(manager.dataNetworkType) ?: networkGeneration(manager.voiceNetworkType)
        } catch (_: SecurityException) {
            null
        } catch (_: UnsupportedOperationException) {
            null
        } catch (_: IllegalStateException) {
            null
        }
        emit(generation)
        delay(5000)
    }
}.flowOn(Dispatchers.IO)
