package dev.javaijafoi.linha.data

import android.accessibilityservice.AccessibilityService
import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.view.accessibility.AccessibilityEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class NotifAction(
    val title: String,
    val intent: PendingIntent,
    val remoteInput: RemoteInput? = null
)

data class NotifItem(
    val key: String,
    val packageName: String,
    val appName: String,
    val sender: String,
    val text: String,
    val postTimeMs: Long,
    val contentIntent: PendingIntent?,
    val actions: List<NotifAction>,
    val dismissible: Boolean
)

object NotifStore {
    private val _notifs = MutableStateFlow<List<NotifItem>>(emptyList())
    val notifs: StateFlow<List<NotifItem>> = _notifs.asStateFlow()

    @Volatile
    private var listenerRef: NotifListener? = null

    @Volatile
    private var lockRef: LockService? = null

    fun attachListener(service: NotifListener) {
        listenerRef = service
        refreshFromListener()
    }

    fun detachListener(service: NotifListener) {
        if (listenerRef === service) {
            listenerRef = null
        }
    }

    fun refreshFromListener() {
        val service = listenerRef ?: return
        try {
            val active = service.activeNotifications ?: return
            val myPkg = service.packageName
            val pm = service.packageManager
            val parsed = active.mapNotNull { sbn -> toItem(sbn, myPkg, pm) }
                .sortedBy { it.postTimeMs }
            _notifs.value = parsed
        } catch (_: Throwable) {
        }
    }

    fun dismiss(key: String) {
        try {
            listenerRef?.cancelNotification(key)
        } catch (_: Throwable) {
        }
        _notifs.value = _notifs.value.filterNot { it.key == key }
    }

    fun reply(context: Context, action: NotifAction, replyText: String): Boolean {
        val remote = action.remoteInput ?: return false
        return try {
            val intent = Intent()
            val bundle = Bundle().apply {
                putCharSequence(remote.resultKey, replyText)
            }
            RemoteInput.addResultsToIntent(arrayOf(remote), intent, bundle)
            action.intent.send(context, 0, intent)
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun attachLockService(service: LockService) {
        lockRef = service
    }

    fun detachLockService(service: LockService) {
        if (lockRef === service) {
            lockRef = null
        }
    }

    fun lockScreenNow(): Boolean {
        return try {
            lockRef?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN) == true
        } catch (_: Throwable) {
            false
        }
    }

    @Suppress("WrongConstant")
    fun expandNotificationShade(context: Context): Boolean {
        try {
            if (lockRef?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS) == true) {
                return true
            }
        } catch (_: Throwable) {
        }
        return try {
            val sbService = context.getSystemService("statusbar") ?: return false
            val cls = Class.forName("android.app.StatusBarManager")
            cls.getMethod("expandNotificationsPanel").invoke(sbService)
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun isListenerEnabled(context: Context): Boolean {
        val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
            ?: return false
        val expected = ComponentName(context, NotifListener::class.java).flattenToString()
        val shortName = ComponentName(context, NotifListener::class.java).flattenToShortString()
        return flat.split(':').any { it.equals(expected, ignoreCase = true) || it.equals(shortName, ignoreCase = true) }
    }

    fun isLockServiceEnabled(context: Context): Boolean {
        val enabled = Settings.Secure.getInt(context.contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, 0) == 1
        if (!enabled) return false
        val flat = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?: return false
        val expected = ComponentName(context, LockService::class.java).flattenToString()
        val shortName = ComponentName(context, LockService::class.java).flattenToShortString()
        return flat.split(':').any { it.equals(expected, ignoreCase = true) || it.equals(shortName, ignoreCase = true) }
    }

    private fun toItem(
        sbn: StatusBarNotification,
        myPkg: String,
        pm: android.content.pm.PackageManager
    ): NotifItem? {
        if (sbn.packageName == myPkg) return null
        val n = sbn.notification ?: return null
        if ((n.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return null
        if ((n.flags and Notification.FLAG_ONGOING_EVENT) != 0) return null

        val extras = n.extras ?: Bundle.EMPTY
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString()?.trim().orEmpty()

        if (title.isEmpty() && text.isEmpty()) return null

        val appName = try {
            val ai = pm.getApplicationInfo(sbn.packageName, 0)
            pm.getApplicationLabel(ai).toString()
        } catch (_: Throwable) {
            sbn.packageName
        }

        val sender = title.ifEmpty { appName }
        val body = text.ifEmpty { title }

        val actions = n.actions?.mapNotNull { act ->
            val pi = act.actionIntent ?: return@mapNotNull null
            val actTitle = act.title?.toString()?.trim().orEmpty()
            if (actTitle.isEmpty()) return@mapNotNull null
            val ri = act.remoteInputs?.firstOrNull { it.allowFreeFormInput }
            NotifAction(title = actTitle, intent = pi, remoteInput = ri)
        }.orEmpty()

        return NotifItem(
            key = sbn.key,
            packageName = sbn.packageName,
            appName = appName,
            sender = sender,
            text = body,
            postTimeMs = sbn.postTime,
            contentIntent = n.contentIntent,
            actions = actions,
            dismissible = sbn.isClearable
        )
    }
}

class NotifListener : NotificationListenerService() {
    override fun onListenerConnected() {
        super.onListenerConnected()
        NotifStore.attachListener(this)
    }

    override fun onListenerDisconnected() {
        NotifStore.detachListener(this)
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        NotifStore.refreshFromListener()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        NotifStore.refreshFromListener()
    }
}

class LockService : AccessibilityService() {
    override fun onServiceConnected() {
        super.onServiceConnected()
        NotifStore.attachLockService(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Not used; service only performs lock screen action on explicit user double-tap.
    }

    override fun onInterrupt() {
    }

    override fun onDestroy() {
        NotifStore.detachLockService(this)
        super.onDestroy()
    }
}
