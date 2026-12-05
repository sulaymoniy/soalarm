package com.sulaymoniy.soalarm.account

import java.security.MessageDigest

/** What was last uploaded for one cloud document: its content hash and when it changed. */
data class Synced(val hash: String, val updatedAt: Long)

/** The writes and deletes one backup needs. */
data class UploadPlan(val write: Set<String>, val delete: Set<String>)

/**
 * The rules of cloud backup, kept apart from Firestore so they can be unit tested.
 * Every record is one document whose id comes from the same "natural key" the file import uses
 * (an alarm's time/days/label, a wake-up's date and ring time, a run's start time…), so the
 * same record on two phones is the same document.
 */
object CloudMerge {
    fun sha1(text: String): String =
        MessageDigest.getInstance("SHA-1").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }

    /** Firestore document id for a record: "runs_3f2a…" (no slashes, stable across phones). */
    fun docId(table: String, naturalKey: List<Any?>): String = table + "_" + sha1(naturalKey.joinToString("\u0001") { it?.toString() ?: "\u0000" }).take(32)

    /** Which documents to write (new or changed since the last upload) and delete (gone from the phone). */
    fun plan(current: Map<String, String>, synced: Map<String, Synced>): UploadPlan = UploadPlan(
        write = current.filter { (id, hash) -> synced[id]?.hash != hash }.keys,
        delete = synced.keys - current.keys,
    )

    /** Restore: the cloud copy replaces the phone's only when it's newer (unknown local = oldest). */
    fun cloudWins(localUpdatedAt: Long?, cloudUpdatedAt: Long): Boolean = cloudUpdatedAt > (localUpdatedAt ?: 0L)

    /**
     * Ids one backup may upload. Settings files ("p/…": settings, streak, soap, promises) are
     * left out while [prefsSafe] is false: a new phone that chose "Not now" over an existing
     * backup would otherwise overwrite the backup's streak and settings with its fresh ones.
     */
    fun uploadable(current: Map<String, String>, prefsSafe: Boolean): Map<String, String> =
        if (prefsSafe) current else current.filterKeys { !it.startsWith("p/") }

    /** Columns never sent: GPS routes unless the user asked for them. */
    fun excludedColumns(table: String, backupRoutes: Boolean): Set<String> =
        if (table == "runs" && !backupRoutes) setOf("route") else emptySet()
}
