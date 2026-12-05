package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.account.CloudMerge
import com.sulaymoniy.soalarm.account.Synced
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudMergeTest {
    @Test
    fun sameRecordSameDocumentOnEveryPhone() {
        val a = CloudMerge.docId("runs", listOf(1_700_000_000_000L))
        assertEquals(a, CloudMerge.docId("runs", listOf(1_700_000_000_000L)))
        assertNotEquals(a, CloudMerge.docId("runs", listOf(1_700_000_000_001L)))
        assertNotEquals(a, CloudMerge.docId("wake_log", listOf(1_700_000_000_000L)))
        // A null key part differs from the text "null".
        assertNotEquals(CloudMerge.docId("alarms", listOf(7, 0, 127, null)), CloudMerge.docId("alarms", listOf(7, 0, 127, "null")))
        assertFalse(a.contains('/'))
    }

    @Test
    fun uploadsOnlyChangesAndRemovesDeletedRecords() {
        val synced = mapOf("a" to Synced("h1", 1), "b" to Synced("h2", 1), "gone" to Synced("h3", 1))
        val plan = CloudMerge.plan(mapOf("a" to "h1", "b" to "h2-edited", "new" to "h4"), synced)
        assertEquals(setOf("b", "new"), plan.write)
        assertEquals(setOf("gone"), plan.delete)
        // A fresh phone (nothing synced yet) deletes nothing in the cloud.
        assertTrue(CloudMerge.plan(mapOf("x" to "h"), emptyMap()).delete.isEmpty())
    }

    @Test
    fun newestWinsOnRestore() {
        assertTrue(CloudMerge.cloudWins(null, 5)) // never synced here: the cloud copy is taken
        assertTrue(CloudMerge.cloudWins(4, 5))
        assertFalse(CloudMerge.cloudWins(5, 5))
        assertFalse(CloudMerge.cloudWins(9, 5)) // changed here since: keep this phone's
    }

    @Test
    fun routesOnlyWhenAskedFor() {
        assertEquals(setOf("route"), CloudMerge.excludedColumns("runs", backupRoutes = false))
        assertTrue(CloudMerge.excludedColumns("runs", backupRoutes = true).isEmpty())
        assertTrue(CloudMerge.excludedColumns("alarms", backupRoutes = false).isEmpty())
    }

    @Test
    fun newPhoneThatSaidNotNowKeepsTheBackupsSettings() {
        val current = mapOf("r/alarms_1" to "h1", "p/soalarm_settings" to "fresh", "p/dp_streak" to "zero")
        // "Not now" over an existing backup: records go up, the backup's settings/streak stay.
        assertEquals(setOf("r/alarms_1"), CloudMerge.uploadable(current, prefsSafe = false).keys)
        // After a restore (or with no backup at all) everything is backed up.
        assertEquals(current.keys, CloudMerge.uploadable(current, prefsSafe = true).keys)
        // Nothing synced for the left-out files, so nothing of them is deleted either.
        assertTrue(CloudMerge.plan(CloudMerge.uploadable(current, false), emptyMap()).delete.isEmpty())
    }
}
