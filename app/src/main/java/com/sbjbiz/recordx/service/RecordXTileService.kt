package com.sbjbiz.recordx.service

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.sbjbiz.recordx.R
import com.sbjbiz.recordx.data.SettingsManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

import android.content.Context
import com.sbjbiz.recordx.utils.LocaleHelper

/**
 * Quick Settings tile for RecordX.
 * - Aware of both standard MediaProjection and wireless ADB recording.
 * - When recording (standard or ADB): shows ACTIVE state, tap → stops recording.
 * - When idle: checks Settings. If ADB capture mode is active, starts ADB recording directly.
 *   Otherwise opens TileHelperActivity to prompt for MediaProjection.
 */
class RecordXTileService : TileService() {

    override fun attachBaseContext(newBase: Context) {
        val langCode = SettingsManager.getLanguageSync(newBase)
        val localizedContext = LocaleHelper.applyLocale(newBase, langCode)
        super.attachBaseContext(localizedContext)
    }

    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    override fun onTileAdded() {
        super.onTileAdded()
        updateTile()
    }

    override fun onStartListening() {
        super.onStartListening()
        updateTile()
    }

    override fun onStopListening() {
        super.onStopListening()
    }

    override fun onClick() {
        super.onClick()
        try {
            @Suppress("DEPRECATION")
            val closeIntent = Intent(Intent.ACTION_CLOSE_SYSTEM_DIALOGS)
            sendBroadcast(closeIntent)
        } catch (_: Exception) {}

        val isStandard = ScreenRecordService.isRecording
        val isAdb = AdbRecordService.isRecording

        if (isStandard) {
            val stopIntent = Intent(this, ScreenRecordService::class.java).apply {
                action = ScreenRecordService.ACTION_STOP
            }
            startService(stopIntent)
            updateTile()
        } else if (isAdb) {
            val stopIntent = Intent(this, AdbRecordService::class.java).apply {
                action = AdbRecordService.ACTION_STOP_ADB
            }
            startService(stopIntent)
            updateTile()
        } else {
            serviceScope.launch {
                val settingsManager = SettingsManager(this@RecordXTileService)
                val adbEnabled = settingsManager.adbEnabledFlow.first()
                val captureMode = settingsManager.adbCaptureModeFlow.first()

                if (adbEnabled && captureMode == "adb") {
                    val isAdbPaired = settingsManager.adbPairedFlow.first()
                    if (!isAdbPaired) {
                        unlockAndRun {
                            val launchIntent = Intent(this@RecordXTileService, com.sbjbiz.recordx.MainActivity::class.java).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                            }
                            if (Build.VERSION.SDK_INT >= 34) {
                                val pendingIntent = PendingIntent.getActivity(
                                    this@RecordXTileService,
                                    0,
                                    launchIntent,
                                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                                )
                                startActivityAndCollapse(pendingIntent)
                            } else {
                                @Suppress("DEPRECATION")
                                startActivityAndCollapse(launchIntent)
                            }
                        }
                        return@launch
                    }
                    // Start ADB record directly without full UI
                    val startIntent = Intent(this@RecordXTileService, AdbRecordService::class.java).apply {
                        action = AdbRecordService.ACTION_START_ADB
                    }
                    try {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            startForegroundService(startIntent)
                        } else {
                            startService(startIntent)
                        }
                    } catch (e: Exception) {
                        android.util.Log.e("RecordXTileService", "Failed to start AdbRecordService", e)
                    }
                    updateTile()
                } else {
                    // Standard MediaProjection requires activity context
                    unlockAndRun {
                        val launchIntent = Intent(this@RecordXTileService, TileHelperActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK or Intent.FLAG_ACTIVITY_NO_HISTORY)
                        }
                        if (Build.VERSION.SDK_INT >= 34) {
                            val pendingIntent = PendingIntent.getActivity(
                                this@RecordXTileService,
                                0,
                                launchIntent,
                                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                            )
                            startActivityAndCollapse(pendingIntent)
                        } else {
                            @Suppress("DEPRECATION")
                            startActivityAndCollapse(launchIntent)
                        }
                    }
                }
            }
        }
    }

    private fun updateTile() {
        val tile = qsTile ?: return
        tile.icon = Icon.createWithResource(this, R.drawable.ic_qs_record)

        val isStandard = ScreenRecordService.isRecording
        val isAdb = AdbRecordService.isRecording

        if (isStandard || isAdb) {
            tile.state = Tile.STATE_ACTIVE
            tile.label = if (isAdb) getString(R.string.tile_stop_stealth) else getString(R.string.tile_stop_recording)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = if (isAdb) {
                    getString(R.string.tile_stealth_recording)
                } else if (ScreenRecordService.isPaused) {
                    getString(R.string.notif_status_paused)
                } else {
                    getString(R.string.notif_status_recording)
                }
            }
        } else {
            tile.state = Tile.STATE_INACTIVE
            tile.label = getString(R.string.app_name)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = getString(R.string.home_tap_to_start)
            }
        }
        tile.updateTile()
    }
}
