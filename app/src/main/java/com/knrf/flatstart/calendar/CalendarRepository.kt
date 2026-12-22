package com.knrf.flatstart.calendar

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Immutable
data class CalendarEvent(
    val title: String,
    val startMillis: Long,
    val endMillis: Long,
    val allDay: Boolean,
)

object CalendarRepository {
    const val permission: String = Manifest.permission.READ_CALENDAR
    private val UTC: TimeZone = TimeZone.getTimeZone("UTC")

    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    /** Midnight UTC for the user's current local calendar date (for comparing Android all-day timestamps). */
    internal fun utcMidnightForLocalDate(now: Long, localTz: TimeZone = TimeZone.getDefault()): Long {
        val local = Calendar.getInstance(localTz).apply { timeInMillis = now }
        return Calendar.getInstance(UTC).apply {
            clear()
            set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH), 0, 0, 0)
        }.timeInMillis
    }

    /** Converts an all-day UTC timestamp into local midnight of that same calendar date for sorting. */
    internal fun effectiveLocalStart(event: CalendarEvent, localTz: TimeZone = TimeZone.getDefault()): Long {
        if (!event.allDay) return event.startMillis
        val utc = Calendar.getInstance(UTC).apply { timeInMillis = event.startMillis }
        return Calendar.getInstance(localTz).apply {
            clear()
            set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH), 0, 0, 0)
        }.timeInMillis
    }

    /** Filters out ended events (using UTC date boundaries for all-day events) and returns the earliest upcoming one. */
    internal fun pickNext(
        events: List<CalendarEvent>,
        now: Long,
        localTz: TimeZone = TimeZone.getDefault(),
    ): CalendarEvent? {
        val todayUtc = utcMidnightForLocalDate(now, localTz)
        return events
            .filter { ev ->
                ev.title.isNotEmpty() && if (ev.allDay) ev.endMillis > todayUtc else ev.endMillis > now
            }
            .minByOrNull { effectiveLocalStart(it, localTz) }
    }

    /** Formats e.g. "today · 3:30 pm", "tomorrow · all day", or "wed · 10:00". */
    fun formatWhen(
        event: CalendarEvent,
        now: Long,
        is24: Boolean,
        locale: Locale = Locale.getDefault(),
        localTz: TimeZone = TimeZone.getDefault(),
    ): String {
        val localKeyFmt = SimpleDateFormat("yyyyMMdd", locale).apply { timeZone = localTz }
        val todayCal = Calendar.getInstance(localTz).apply { timeInMillis = now }
        val todayKey = localKeyFmt.format(todayCal.time)
        val tomorrowCal = (todayCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
        val tomorrowKey = localKeyFmt.format(tomorrowCal.time)

        val evTz = if (event.allDay) UTC else localTz
        val evKeyFmt = SimpleDateFormat("yyyyMMdd", locale).apply { timeZone = evTz }
        val dayFmt = SimpleDateFormat("EEE", locale).apply { timeZone = evTz }
        val evDate = Date(event.startMillis)
        val evKey = evKeyFmt.format(evDate)

        val prefix = when (evKey) {
            todayKey -> "today"
            tomorrowKey -> "tomorrow"
            else -> dayFmt.format(evDate).lowercase(locale)
        }
        if (event.allDay) return "$prefix · all day"
        val timeFmt = SimpleDateFormat(if (is24) "H:mm" else "h:mm a", locale).apply { timeZone = localTz }
        return "$prefix · ${timeFmt.format(evDate).lowercase(locale)}"
    }

    /** Returns the next upcoming calendar event within the next 7 days. Call off the main thread. */
    fun nextEvent(context: Context, now: Long = System.currentTimeMillis()): CalendarEvent? {
        if (!hasPermission(context)) return null
        val tz = TimeZone.getDefault()
        // Query from the earlier of `now` and local-date UTC midnight so all-day events west of UTC aren't missed.
        val queryStart = minOf(now, utcMidnightForLocalDate(now, tz))
        val queryEnd = now + 7L * 24L * 60L * 60L * 1000L
        val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(builder, queryStart)
        ContentUris.appendId(builder, queryEnd)
        val projection = arrayOf(
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
        )
        val candidates = ArrayList<CalendarEvent>()
        runCatching {
            context.contentResolver.query(
                builder.build(),
                projection,
                null,
                null,
                "${CalendarContract.Instances.BEGIN} ASC",
            )?.use { c ->
                val titleIdx = c.getColumnIndexOrThrow(CalendarContract.Instances.TITLE)
                val beginIdx = c.getColumnIndexOrThrow(CalendarContract.Instances.BEGIN)
                val endIdx = c.getColumnIndexOrThrow(CalendarContract.Instances.END)
                val allDayIdx = c.getColumnIndexOrThrow(CalendarContract.Instances.ALL_DAY)
                while (c.moveToNext() && candidates.size < 32) {
                    val title = c.getString(titleIdx)?.trim().orEmpty()
                    if (title.isEmpty()) continue
                    candidates += CalendarEvent(
                        title = title,
                        startMillis = c.getLong(beginIdx),
                        endMillis = c.getLong(endIdx),
                        allDay = c.getInt(allDayIdx) != 0,
                    )
                }
            }
        }
        return pickNext(candidates, now, tz)
    }
}
