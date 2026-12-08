package com.nsw.companion.bluetooth

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** After a phone reboot, reconnect to the saved watch unless the user pressed Disconnect. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED && BleService.shouldAutoConnect(context)) {
            context.startForegroundService(Intent(context, BleService::class.java))
        }
    }
}
