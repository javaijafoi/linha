package dev.javaijafoi.linha.data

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
    val dismissible: Boolean,
    val autoCancel: Boolean = false
)

object NotifStore {
    private val _notifs = MutableStateFlow<List<NotifItem>>(emptyList())
    val notifs: StateFlow<List<NotifItem>> = _notifs.asStateFlow()

    @Volatile
    private var listenerRef: NotifListener? = null

    fun attachListener(service: NotifListener) {
        listenerRef = service
        refreshFromListener()
    }

    fun detachListener(service: NotifListener) {
        if (listenerRef === service) {
            listenerRef = null
        }
    }

    /** Liga/desliga o filtro de notificações fixas (serviços do sistema, "em execução"). */
    @Volatile
    var hideOngoing: Boolean = true
        set(value) {
            if (field != value) {
                field = value
                refreshFromListener()
            }
        }

    // Arquivadas: somem do Linha mas ficam na barra do celular. Guardadas até a notificação sumir.
    private var prefs: android.content.SharedPreferences? = null
    private val archived = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    fun init(context: Context) {
        prefs = context.getSharedPreferences("linha_notifs", Context.MODE_PRIVATE)
        archived.clear()
        archived.addAll(prefs?.getStringSet("archived", emptySet()).orEmpty())
    }

    private fun saveArchived() {
        prefs?.edit()?.putStringSet("archived", HashSet(archived))?.apply()
    }

    fun archive(key: String) {
        archived.add(key)
        saveArchived()
        _notifs.value = _notifs.value.filterNot { it.key == key }
    }

    fun refreshFromListener() {
        val service = listenerRef ?: return
        try {
            val active = service.activeNotifications ?: return
            val myPkg = service.packageName
            val pm = service.packageManager
            val activeKeys = active.map { it.key }.toSet()
            if (archived.retainAll(activeKeys)) saveArchived()
            val parsed = active.filter { it.key !in archived }
                .mapNotNull { sbn -> toItem(sbn, myPkg, pm, hideOngoing) }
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

    /** Limpar tudo: apaga do celular as que dá; as fixas só saem do Linha (arquivadas). */
    fun clearAll(items: List<NotifItem>) {
        if (items.isEmpty()) return
        val keys = items.map { it.key }.toSet()
        var archivedAny = false
        for (item in items) {
            if (item.dismissible) {
                try {
                    listenerRef?.cancelNotification(item.key)
                } catch (_: Throwable) {
                }
            } else {
                archivedAny = archived.add(item.key) || archivedAny
            }
        }
        if (archivedAny) saveArchived()
        _notifs.value = _notifs.value.filterNot { it.key in keys }
    }

    /**
     * Opções para disparar o PendingIntent de outro app. No Android 14+ quem dispara precisa
     * emprestar a permissão de abrir tela; sem isso o sistema bloqueia em silêncio
     * (o Teams, o Claude etc. não abriam).
     */
    private fun launchOptions(): Bundle? {
        return try {
            val opts = android.app.ActivityOptions.makeBasic()
            if (android.os.Build.VERSION.SDK_INT >= 34) {
                opts.setPendingIntentBackgroundActivityStartMode(
                    android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                )
            }
            opts.toBundle()
        } catch (_: Throwable) {
            null
        }
    }

    private fun sendWithOptions(context: Context, pi: PendingIntent, fillIn: Intent? = null) {
        pi.send(context, 0, fillIn, null, null, null, launchOptions())
    }

    /** Abre a notificação; se não der, abre o app que a mandou. */
    fun open(context: Context, item: NotifItem): Boolean {
        val pi = item.contentIntent
        var opened = false
        if (pi != null) {
            try {
                sendWithOptions(context, pi)
                // Se o intent não for uma tela (broadcast/serviço), abre também o app.
                opened = android.os.Build.VERSION.SDK_INT < 31 || pi.isActivity
            } catch (_: Throwable) {
            }
        }
        if (!opened) {
            opened = try {
                val launch = context.packageManager.getLaunchIntentForPackage(item.packageName)
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(launch)
                    true
                } else false
            } catch (_: Throwable) {
                false
            }
        }
        if (opened && item.autoCancel) dismiss(item.key)
        return opened
    }

    fun reply(context: Context, action: NotifAction, replyText: String): Boolean {
        val remote = action.remoteInput ?: return false
        return try {
            val intent = Intent()
            val bundle = Bundle().apply {
                putCharSequence(remote.resultKey, replyText)
            }
            RemoteInput.addResultsToIntent(arrayOf(remote), intent, bundle)
            sendWithOptions(context, action.intent, intent)
            true
        } catch (_: Throwable) {
            false
        }
    }

    @Suppress("WrongConstant")
    fun expandNotificationShade(context: Context): Boolean {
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

    private fun toItem(
        sbn: StatusBarNotification,
        myPkg: String,
        pm: android.content.pm.PackageManager,
        hideOngoing: Boolean
    ): NotifItem? {
        if (sbn.packageName == myPkg) return null
        val n = sbn.notification ?: return null
        if ((n.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return null
        // Notificações que não dá para dispensar: serviços em primeiro plano e avisos fixos
        // do sistema (ex.: HyperOS "Serviços de interconectividade ... está em execução").
        if (hideOngoing) {
            if ((n.flags and Notification.FLAG_ONGOING_EVENT) != 0) return null
            if (sbn.isOngoing || !sbn.isClearable) return null
            if ((n.flags and (Notification.FLAG_FOREGROUND_SERVICE or Notification.FLAG_NO_CLEAR)) != 0) return null
            if (n.category == Notification.CATEGORY_SERVICE) return null
        }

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
            dismissible = sbn.isClearable,
            autoCancel = (n.flags and Notification.FLAG_AUTO_CANCEL) != 0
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
