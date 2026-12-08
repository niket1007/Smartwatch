package com.nsw.companion.bluetooth

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.bluetooth.BluetoothAdapter
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import com.nsw.companion.home.MainActivity
import com.nsw.companion.log.LogStore

/**
 * Foreground service that owns the watch connection, so it survives the app being closed or swiped away.
 * Started by the Connect button, by the system after a reboot (BootReceiver), or by START_STICKY restarts.
 */
class BleService : Service() {

    companion object {
        private const val CHANNEL_ID = "connection"
        private const val NOTIFICATION_ID = 1
        private const val KEY_ADDRESS = "address"
        private const val KEY_NAME = "name"
        private const val KEY_AUTO_CONNECT = "auto_connect"

        /** Latest connection status, readable even when the service is not running. Main thread only. */
        var status = "Not connected"
            private set
        var state = BleState.OFF
            private set
        val statusListeners = mutableListOf<(BleState, String) -> Unit>()

        private var live: BleConnection? = null

        /** Send one JSON line to the watch and log it. Returns null on success, else the reason. Main thread only. */
        fun send(json: String): String? {
            val err = (live ?: return "Watch service not running").send(json)
            LogStore.phone(if (err == null) json else "Not sent: $err")
            return err
        }

        private fun prefs(ctx: Context) = ctx.getSharedPreferences("ble", Context.MODE_PRIVATE)

        fun savedAddress(ctx: Context): String? = prefs(ctx).getString(KEY_ADDRESS, null)
        fun savedName(ctx: Context): String? = prefs(ctx).getString(KEY_NAME, null)

        fun save(ctx: Context, address: String, name: String) =
            prefs(ctx).edit().putString(KEY_ADDRESS, address).putString(KEY_NAME, name).apply()

        /** Start the service, or restart the 10-attempt cycle if it is already running. */
        fun connect(ctx: Context) {
            prefs(ctx).edit().putBoolean(KEY_AUTO_CONNECT, true).apply()
            ctx.startForegroundService(Intent(ctx, BleService::class.java))
        }

        /** Stop the service and stay disconnected, also across reboots, until Connect is pressed. */
        fun disconnect(ctx: Context) {
            prefs(ctx).edit().putBoolean(KEY_AUTO_CONNECT, false).apply()
            ctx.stopService(Intent(ctx, BleService::class.java))
        }

        fun forget(ctx: Context) {
            disconnect(ctx)
            prefs(ctx).edit().remove(KEY_ADDRESS).remove(KEY_NAME).apply()
        }

        fun shouldAutoConnect(ctx: Context) =
            prefs(ctx).getBoolean(KEY_AUTO_CONNECT, false) && savedAddress(ctx) != null

        private fun publish(newState: BleState, s: String) {
            state = newState
            status = s
            statusListeners.toList().forEach { it(newState, s) }
        }
    }

    private lateinit var connection: BleConnection
    private var foreground = false

    private val adapterReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, -1)) {
                BluetoothAdapter.STATE_OFF -> connection.onBluetoothOff()
                BluetoothAdapter.STATE_ON -> connection.onBluetoothOn()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        LogStore.init(this) // the service can start at boot without any screen opening first
        connection = BleConnection(this, ::setStatus)

        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Watch connection", NotificationManager.IMPORTANCE_LOW)
        )
        try {
            startForeground(NOTIFICATION_ID, notification(status), ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
            foreground = true
            live = connection
        } catch (e: Exception) {
            // Typically: Bluetooth permission not granted yet (e.g. started at boot before first app launch).
            publish(BleState.FAILED, "Cannot run in background: ${e.message}")
            stopSelf()
            return
        }

        val filter = IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(adapterReceiver, filter, RECEIVER_NOT_EXPORTED)
        else registerReceiver(adapterReceiver, filter)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val address = savedAddress(this)
        if (!foreground || address == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        connection.start(address)
        return START_STICKY
    }

    override fun onDestroy() {
        live = null
        if (foreground) {
            unregisterReceiver(adapterReceiver)
            connection.stop()
            stopForeground(STOP_FOREGROUND_REMOVE)
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun setStatus(newState: BleState, s: String) {
        publish(newState, s)
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification(s))
    }

    private fun notification(text: String): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setContentTitle(savedName(this) ?: "NSW watch")
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }
}
