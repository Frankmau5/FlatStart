package com.knrf.flatstart.badges

import android.app.Notification
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.compose.runtime.Immutable
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@Immutable
data class LiveEntry(
    val title: String,
    val text: String,
    val postTime: Long,
)

@Immutable
data class MediaTrack(
    val title: String,
    val artist: String,
)

@Immutable
data class AppLiveData(
    val count: Int = 0,
    val entries: List<LiveEntry> = emptyList(),
    val media: MediaTrack? = null,
)

/** Unread counts and live preview snippets per package, fed by [BadgeNotificationListener]. */
object BadgeRepository {
    private val _counts = MutableStateFlow<Map<String, Int>>(emptyMap())
    val counts: StateFlow<Map<String, Int>> = _counts.asStateFlow()

    private val _liveData = MutableStateFlow<Map<String, AppLiveData>>(emptyMap())
    val liveData: StateFlow<Map<String, AppLiveData>> = _liveData.asStateFlow()

    internal fun set(counts: Map<String, Int>) { _counts.value = counts }

    internal fun setLiveData(data: Map<String, AppLiveData>) {
        _liveData.value = data
        _counts.value = data.mapValues { it.value.count }.filterValues { it > 0 }
    }

    fun isAccessGranted(context: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

    /** Pure counting logic, separated for clarity. */
    fun count(items: List<Triple<String, Int, Int>>): Map<String, Int> {
        // (packageName, flags, number)
        val out = HashMap<String, Int>()
        for ((pkg, flags, number) in items) {
            if (flags and (Notification.FLAG_GROUP_SUMMARY or Notification.FLAG_ONGOING_EVENT or Notification.FLAG_FOREGROUND_SERVICE) != 0) continue
            out[pkg] = (out[pkg] ?: 0) + maxOf(1, number)
        }
        return out
    }
}

class BadgeNotificationListener : NotificationListenerService() {
    override fun onListenerConnected() = recompute()
    override fun onListenerDisconnected() = BadgeRepository.setLiveData(emptyMap())
    override fun onNotificationPosted(sbn: StatusBarNotification?) = recompute()
    override fun onNotificationRemoved(sbn: StatusBarNotification?) = recompute()

    private fun recompute() {
        val active = runCatching { activeNotifications }.getOrNull() ?: return
        val counts = HashMap<String, Int>()
        val entries = HashMap<String, MutableList<LiveEntry>>()
        val media = HashMap<String, MediaTrack>()

        for (sbn in active) {
            val n = sbn.notification ?: continue
            val flags = n.flags
            if (flags and Notification.FLAG_GROUP_SUMMARY != 0) continue

            val pkg = sbn.packageName
            val extras = n.extras
            val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
            val text = (extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)
                ?: extras?.getCharSequence(Notification.EXTRA_TEXT))?.toString()?.trim().orEmpty()

            val isMedia = n.category == Notification.CATEGORY_TRANSPORT ||
                extras?.containsKey(Notification.EXTRA_MEDIA_SESSION) == true
            if (isMedia) {
                if (title.isNotEmpty() && pkg !in media) {
                    val artist = text.ifEmpty {
                        extras?.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()
                    }
                    media[pkg] = MediaTrack(title, artist)
                }
                continue
            }

            if (flags and (Notification.FLAG_ONGOING_EVENT or Notification.FLAG_FOREGROUND_SERVICE) != 0) continue

            counts[pkg] = (counts[pkg] ?: 0) + maxOf(1, n.number)
            if (title.isNotEmpty() || text.isNotEmpty()) {
                entries.getOrPut(pkg) { ArrayList() } += LiveEntry(title, text, sbn.postTime)
            }
        }

        val allPkgs = counts.keys + entries.keys + media.keys
        val merged = allPkgs.associateWith { pkg ->
            val sortedEntries = entries[pkg]
                ?.sortedByDescending { it.postTime }
                ?.distinctBy { it.title to it.text }
                ?.take(5)
                .orEmpty()
            AppLiveData(
                count = counts[pkg] ?: 0,
                entries = sortedEntries,
                media = media[pkg],
            )
        }
        BadgeRepository.setLiveData(merged)
    }
}
