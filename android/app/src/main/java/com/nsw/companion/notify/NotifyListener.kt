package com.nsw.companion.notify

import android.app.Notification
import android.content.pm.PackageManager
import android.os.Process
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.nsw.companion.bluetooth.BleService
import com.nsw.companion.log.LogStore
import com.nsw.companion.music.Music
import com.nsw.companion.nav.Nav

/** Forwards notifications of the apps enabled in the Apps screen. Needs "Notification access" granted by the user. */
class NotifyListener : NotificationListenerService() {

    // Notification access also unlocks other apps' media sessions: music runs exactly while access is granted.
    override fun onListenerConnected() {
        LogStore.init(this)
        Music.start(this)
    }

    override fun onListenerDisconnected() = Music.stop(this)

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (Nav.isNav(sbn)) return Nav.posted(sbn) // ongoing, so it would be skipped below
        val pkg = sbn.packageName
        val n = sbn.notification
        val skip = Notification.FLAG_GROUP_SUMMARY or Notification.FLAG_ONGOING_EVENT
        val key = NotifySettings.appKey(this, pkg, sbn.user)
        if (pkg == packageName || (n.flags and skip) != 0 || !NotifySettings.isEnabled(this, key)) return

        val title = n.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val body = n.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        if (title.isEmpty() && body.isEmpty()) return

        // A work-profile app is not visible to the personal profile's PackageManager, hence the fallback to the package name.
        var app = try {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
        } catch (e: PackageManager.NameNotFoundException) { pkg }
        if (sbn.user != Process.myUserHandle()) app += " (Work)"
        BleService.send(notifyJson(sbn.key.hashCode(), app, title, body, NotifySettings.group(this, key)))
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (Nav.isNav(sbn)) Nav.removed()
    }
}
