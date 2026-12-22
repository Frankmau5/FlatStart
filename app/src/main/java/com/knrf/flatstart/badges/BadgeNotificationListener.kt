package com.knrf.flatstart.badges

import android.app.Notification
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.UserManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.compose.runtime.Immutable
import androidx.core.app.NotificationManagerCompat
import com.knrf.flatstart.data.AppInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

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

/** Raw notification snapshot, extracted so aggregation can be unit-tested cleanly. */
data class RawNotification(
    val key: String, // "packageName#userSerial"
    val flags: Int,
    val number: Int,
    val title: String,
    val text: String,
    val postTime: Long,
    val isMedia: Boolean,
    val media: MediaTrack? = null,
)

/** Unread counts and live preview snippets per app+profile, fed by [BadgeNotificationListener]. */
object BadgeRepository {
    private val _liveData = MutableStateFlow<Map<String, AppLiveData>>(emptyMap())
    val liveData: StateFlow<Map<String, AppLiveData>> = _liveData.asStateFlow()

    /** Matches an [AppInfo] (key = "pkg/.Activity#serial") to its live-data key ("pkg#serial"). */
    fun appKey(app: AppInfo): String = "${app.packageName}#${app.key.substringAfterLast('#')}"

    internal fun setLiveData(data: Map<String, AppLiveData>) {
        _liveData.value = data
    }

    fun isAccessGranted(context: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

    /** Pure aggregation logic: groups by app+profile, skips summaries/ongoing, keeps 5 newest entries. */
    fun aggregate(items: List<RawNotification>): Map<String, AppLiveData> {
        val counts = HashMap<String, Int>()
        val entries = HashMap<String, MutableList<LiveEntry>>()
        val media = HashMap<String, MediaTrack>()

        for (item in items) {
            if (item.flags and Notification.FLAG_GROUP_SUMMARY != 0) continue

            if (item.isMedia) {
                if (item.media != null && item.media.title.isNotEmpty() && item.key !in media) {
                    media[item.key] = item.media
                }
                continue
            }

            if (item.flags and (Notification.FLAG_ONGOING_EVENT or Notification.FLAG_FOREGROUND_SERVICE) != 0) continue

            counts[item.key] = (counts[item.key] ?: 0) + maxOf(1, item.number)
            if (item.title.isNotEmpty() || item.text.isNotEmpty()) {
                entries.getOrPut(item.key) { ArrayList() } += LiveEntry(item.title, item.text, item.postTime)
            }
        }

        val allKeys = counts.keys + entries.keys + media.keys
        return allKeys.associateWith { key ->
            val sortedEntries = entries[key]
                ?.sortedByDescending { it.postTime }
                ?.distinctBy { it.title to it.text }
                ?.take(5)
                .orEmpty()
            AppLiveData(
                count = counts[key] ?: 0,
                entries = sortedEntries,
                media = media[key],
            )
        }
    }
}

class BadgeNotificationListener : NotificationListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var recomputeJob: Job? = null

    override fun onListenerConnected() = scheduleRecompute(immediate = true)
    override fun onListenerDisconnected() {
        recomputeJob?.cancel()
        BadgeRepository.setLiveData(emptyMap())
    }
    override fun onNotificationPosted(sbn: StatusBarNotification?) = scheduleRecompute()
    override fun onNotificationRemoved(sbn: StatusBarNotification?) = scheduleRecompute()

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun scheduleRecompute(immediate: Boolean = false) {
        recomputeJob?.cancel()
        recomputeJob = scope.launch {
            if (!immediate) delay(80)
            recompute()
        }
    }

    private fun recompute() {
        val active = runCatching { activeNotifications }.getOrNull() ?: return
        val um = getSystemService(UserManager::class.java)
        val raw = ArrayList<RawNotification>(active.size)

        for (sbn in active) {
            val n = sbn.notification ?: continue
            val serial = runCatching { um?.getSerialNumberForUser(sbn.user) }.getOrNull() ?: 0L
            val key = "${sbn.packageName}#$serial"
            val extras = n.extras
            val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
            val plainText = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
            val bigText = extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
            val text = bigText.ifEmpty { plainText }

            val isMedia = n.category == Notification.CATEGORY_TRANSPORT ||
                extras?.containsKey(Notification.EXTRA_MEDIA_SESSION) == true
            val track = if (isMedia) activeMediaTrack(n, title, plainText) else null

            raw += RawNotification(
                key = key,
                flags = n.flags,
                number = n.number,
                title = title,
                text = text,
                postTime = sbn.postTime,
                isMedia = isMedia,
                media = track,
            )
        }

        BadgeRepository.setLiveData(BadgeRepository.aggregate(raw))
    }

    /** Returns the track only when playback is actively playing or buffering (ignores paused resumption cards). */
    private fun activeMediaTrack(n: Notification, fallbackTitle: String, fallbackArtist: String): MediaTrack? {
        val extras = n.extras
        val token: MediaSession.Token? = if (Build.VERSION.SDK_INT >= 33) {
            extras?.getParcelable(Notification.EXTRA_MEDIA_SESSION, MediaSession.Token::class.java)
        } else {
            @Suppress("DEPRECATION")
            extras?.getParcelable(Notification.EXTRA_MEDIA_SESSION)
        }

        if (token != null) {
            val controller = runCatching { MediaController(this, token) }.getOrNull()
            val state = controller?.playbackState?.state
            if (state != null && state != PlaybackState.STATE_PLAYING && state != PlaybackState.STATE_BUFFERING) {
                return null
            }
            val meta = controller?.metadata
            val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)?.trim().orEmpty().ifEmpty { fallbackTitle }
            val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)?.trim().orEmpty()
                .ifEmpty { fallbackArtist }
                .ifEmpty { extras?.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty() }
            return if (title.isNotEmpty()) MediaTrack(title, artist) else null
        }

        // Legacy transport notification without a MediaSession token: only treat as active if ongoing.
        if (n.flags and Notification.FLAG_ONGOING_EVENT == 0) return null
        val artist = fallbackArtist.ifEmpty {
            extras?.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()
        }
        return if (fallbackTitle.isNotEmpty()) MediaTrack(fallbackTitle, artist) else null
    }
}
