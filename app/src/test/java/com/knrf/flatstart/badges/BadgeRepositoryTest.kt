package com.knrf.flatstart.badges

import android.app.Notification
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BadgeRepositoryTest {
    @Test fun isolatesPersonalAndWorkProfiles() {
        val items = listOf(
            RawNotification("com.slack#0", 0, 1, "Personal", "Hey", 100L, false),
            RawNotification("com.slack#10", 0, 2, "Boss", "Standup", 200L, false),
        )
        val out = BadgeRepository.aggregate(items)
        assertEquals(1, out["com.slack#0"]?.count)
        assertEquals("Personal", out["com.slack#0"]?.entries?.single()?.title)
        assertEquals(2, out["com.slack#10"]?.count)
        assertEquals("Boss", out["com.slack#10"]?.entries?.single()?.title)
    }

    @Test fun skipsSummariesOngoingAndPausedMedia() {
        val items = listOf(
            RawNotification("com.msg#0", Notification.FLAG_GROUP_SUMMARY, 3, "Summary", "3 msgs", 300L, false),
            RawNotification("com.msg#0", Notification.FLAG_ONGOING_EVENT, 1, "Ongoing", "Syncing", 200L, false),
            RawNotification("com.msg#0", 0, 0, "Alice", "Hello", 100L, false),
            RawNotification("com.music#0", 0, 0, "Paused Song", "Artist", 400L, isMedia = true, media = null),
            RawNotification("com.radio#0", 0, 0, "Live Song", "Band", 500L, isMedia = true, media = MediaTrack("Live Song", "Band")),
        )
        val out = BadgeRepository.aggregate(items)
        assertEquals(1, out["com.msg#0"]?.count)
        assertEquals(listOf("Alice"), out["com.msg#0"]?.entries?.map { it.title })
        assertNull(out["com.music#0"])
        assertEquals(MediaTrack("Live Song", "Band"), out["com.radio#0"]?.media)
    }

    @Test fun keepsNewestFiveUniqueEntries() {
        val items = (1..7).map { i ->
            RawNotification("com.chat#0", 0, 1, "User $i", "Msg $i", i * 100L, false)
        } + RawNotification("com.chat#0", 0, 1, "User 7", "Msg 7", 650L, false)
        val out = BadgeRepository.aggregate(items)["com.chat#0"]!!
        assertEquals(8, out.count)
        assertEquals(listOf("User 7", "User 6", "User 5", "User 4", "User 3"), out.entries.map { it.title })
    }
}
