package com.qvacell.app.tile

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.qvacell.app.data.CatalogRepository
import com.qvacell.app.widget.DialTrampolineActivity

abstract class BaseQuickActionTileService(private val slot: Int) : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        val tile = qsTile ?: return
        val codeId = QuickTilePrefs.getCodeId(this, slot)
        val code = CatalogRepository(this).findCodeById(codeId)
        tile.label = code?.title?.value ?: "Qvacell $slot"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = code?.resolvedCode()
        }
        tile.state = Tile.STATE_INACTIVE
        tile.updateTile()
    }

    override fun onClick() {
        super.onClick()
        val codeId = QuickTilePrefs.getCodeId(this, slot)
        val simSlot = QuickTilePrefs.getSimSlot(this, slot)
        val intent = Intent(this, DialTrampolineActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(DialTrampolineActivity.EXTRA_CODE_ID, codeId)
            putExtra(DialTrampolineActivity.EXTRA_SIM_SLOT, simSlot)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = PendingIntent.getActivity(
                this,
                1000 + slot,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}

class QuickActionTile1Service : BaseQuickActionTileService(1)
class QuickActionTile2Service : BaseQuickActionTileService(2)
class QuickActionTile3Service : BaseQuickActionTileService(3)
class QuickActionTile4Service : BaseQuickActionTileService(4)

object QuickActionTiles {
    fun serviceClassFor(slot: Int): Class<out BaseQuickActionTileService> = when (slot) {
        1 -> QuickActionTile1Service::class.java
        2 -> QuickActionTile2Service::class.java
        3 -> QuickActionTile3Service::class.java
        else -> QuickActionTile4Service::class.java
    }

    fun refreshTile(context: Context, slot: Int) {
        runCatching {
            TileService.requestListeningState(context, ComponentName(context, serviceClassFor(slot)))
        }
    }
}
