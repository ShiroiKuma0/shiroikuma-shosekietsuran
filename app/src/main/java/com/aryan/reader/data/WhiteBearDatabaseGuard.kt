package com.aryan.reader.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import java.io.File

/**
 * Keeps a schema change from costing the library.
 *
 * On 2026-12-05 build 1.0.60+001 moved the database from schema 39 to 40 and then crashed; the
 * build put back over it knew only schema 39, and Room — told to fall back destructively —
 * dropped every table: 8,600 books lost their covers, authors, tags and reading positions in
 * one start. Two things would each have prevented that, and both are done here, **before** Room
 * sees the file:
 *
 * 1. **Before an upgrade**, the database is copied aside as `<name>.v<old version>.bak` (with
 *    its `-wal` and `-shm`). One copy per old version, the newest three kept.
 * 2. **On a database newer than this build**, the file is not handed to Room at all. It is moved
 *    aside as `<name>.v<its version>.newer`, so the build that wrote it finds it again, and the
 *    copy made in step 1 for *this* build's version — if there is one — is put back in its
 *    place. Without such a copy the app starts on an empty database, exactly as it would have
 *    after the wipe, but with the newer one still on disk.
 *
 * Everything is best-effort: a failure here leaves Room to do what it did before.
 */
internal object WhiteBearDatabaseGuard {
    private const val KEEP = 3
    private val SIDE_FILES = listOf("", "-wal", "-shm")

    fun beforeOpen(context: Context, name: String, version: Int) {
        runCatching {
            val db = context.getDatabasePath(name)
            if (!db.isFile) return
            val onDisk = versionOf(db) ?: return
            when {
                onDisk in 1 until version -> copyAside(db, onDisk)
                onDisk > version -> stepAside(db, onDisk, version)
            }
        }
    }

    /** Opened and closed properly, so the write-ahead log is folded into the file first. */
    private fun versionOf(db: File): Int? = runCatching {
        SQLiteDatabase.openDatabase(db.path, null, SQLiteDatabase.OPEN_READWRITE).use { it.version }
    }.getOrNull()

    private fun backupOf(db: File, version: Int) = File(db.parentFile, "${db.name}.v$version.bak")

    private fun copyAside(db: File, onDisk: Int) {
        val target = backupOf(db, onDisk)
        for (suffix in SIDE_FILES) {
            val from = File(db.path + suffix)
            val to = File(target.path + suffix)
            if (from.isFile) from.copyTo(to, overwrite = true) else to.delete()
        }
        // Oldest copies go; the books' own sidecars and 応用管理 cover anything further back.
        db.parentFile?.listFiles { f -> f.name.startsWith("${db.name}.v") && f.name.endsWith(".bak") }
            ?.sortedByDescending { it.lastModified() }
            ?.drop(KEEP)
            ?.forEach { old -> SIDE_FILES.forEach { File(old.path + it).delete() } }
    }

    private fun stepAside(db: File, onDisk: Int, version: Int) {
        val newer = File(db.parentFile, "${db.name}.v$onDisk.newer")
        for (suffix in SIDE_FILES) {
            val from = File(db.path + suffix)
            val to = File(newer.path + suffix)
            to.delete()
            if (from.isFile && !from.renameTo(to)) {
                from.copyTo(to, overwrite = true)
                from.delete()
            }
        }
        val backup = backupOf(db, version)
        if (backup.isFile) {
            for (suffix in SIDE_FILES) {
                val from = File(backup.path + suffix)
                if (from.isFile) from.copyTo(File(db.path + suffix), overwrite = true)
            }
        }
    }
}
