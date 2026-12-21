package com.knrf.flatstart.calendar

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat

@Immutable
data class CalendarEvent(
    val title: String,
    val startMillis: Long,
    val allDay: Boolean,
)

object CalendarRepository {
    const val permission: String = Manifest.permission.READ_CALENDAR

    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    /** Returns the next upcoming calendar event within the next 7 days. Call off the main thread. */
    fun nextEvent(context: Context, now: Long = System.currentTimeMillis()): CalendarEvent? {
        if (!hasPermission(context)) return null
        val end = now + 7L * 24L * 60L * 60L * 1000L
        val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(builder, now)
        ContentUris.appendId(builder, end)
        val projection = arrayOf(
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
        )
        return runCatching {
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
                while (c.moveToNext()) {
                    val title = c.getString(titleIdx)?.trim().orEmpty()
                    val begin = c.getLong(beginIdx)
                    val evEnd = c.getLong(endIdx)
                    if (title.isEmpty() || evEnd <= now) continue
                    return@use CalendarEvent(title, begin, c.getInt(allDayIdx) != 0)
                }
                null
            }
        }.getOrNull()
    }
}
