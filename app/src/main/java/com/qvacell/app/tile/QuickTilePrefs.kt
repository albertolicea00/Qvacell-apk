package com.qvacell.app.tile

import android.content.Context
import androidx.core.content.edit

object QuickTilePrefs {
    private const val PREFS_NAME = "quick_settings_tiles"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun defaultCodeId(slot: Int): String = when (slot) {
        1 -> "main-balance"
        2 -> "data-plan"
        3 -> "voice-balance"
        else -> "sms-balance"
    }

    fun getCodeId(context: Context, slot: Int): String =
        prefs(context).getString("slot_${slot}_code_id", null) ?: defaultCodeId(slot)

    fun setCodeId(context: Context, slot: Int, codeId: String) {
        prefs(context).edit { putString("slot_${slot}_code_id", codeId) }
    }

    fun getSimSlot(context: Context, slot: Int): Int =
        prefs(context).getInt("slot_${slot}_sim_slot", -1)

    fun setSimSlot(context: Context, slot: Int, simSlot: Int) {
        prefs(context).edit { putInt("slot_${slot}_sim_slot", simSlot) }
    }
}
