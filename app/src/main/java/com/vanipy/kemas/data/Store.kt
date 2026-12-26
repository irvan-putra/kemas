package com.vanipy.kemas.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

@Serializable
data class Area(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Serializable
data class Session(
    val id: String = UUID.randomUUID().toString(),
    val areaId: String,
    val beforePath: String,
    val afterPath: String? = null,
    val overlayPath: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null,
    val changedPercent: Float? = null,
    val verdict: String? = null,
    val clutterSummary: String? = null,
    val sample: Boolean = false,
)

@Serializable
private data class Db(
    val areas: List<Area> = emptyList(),
    val sessions: List<Session> = emptyList(),
    // Set once the bundled sample has been seeded, so deleting it does not bring it back on the
    // next launch: seeding on an empty store would otherwise re-add it the moment the last area
    // is deleted.
    val seeded: Boolean = false,
)

/**
 * Removes the photo files a deleted check leaves behind: its BEFORE photo, and the AFTER photo and
 * overlay when it had them. A file that is already gone is not a failure - the record was what
 * said it existed, and the record is gone with it.
 */
fun deletePhotos(sessions: List<Session>) {
    sessions.forEach { session ->
        listOfNotNull(session.beforePath, session.afterPath, session.overlayPath).forEach { path ->
            File(path).delete()
        }
    }
}

class Store(private val file: File) {
    // encodeDefaults so a record saved in the same millisecond it was made keeps
    // its own createdAt instead of being re-stamped when it is read back.
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = true }
    private var db: Db = load()

    private fun load(): Db =
        if (file.exists()) runCatching { json.decodeFromString<Db>(file.readText()) }.getOrDefault(Db())
        else Db()

    @Synchronized
    private fun save() {
        file.writeText(json.encodeToString(db))
    }

    @Synchronized
    fun areas(): List<Area> = db.areas

    @Synchronized
    fun sessionsFor(areaId: String): List<Session> =
        db.sessions.filter { it.areaId == areaId }.sortedByDescending { it.createdAt }

    @Synchronized
    fun session(id: String): Session? = db.sessions.firstOrNull { it.id == id }

    @Synchronized
    fun openSessionFor(areaId: String): Session? =
        db.sessions.filter { it.areaId == areaId && it.afterPath == null }.maxByOrNull { it.createdAt }

    /** Whether the bundled sample has already been seeded into this store. */
    @Synchronized
    fun seeded(): Boolean = db.seeded

    /** Records that the sample has been seeded, so it is not added again once it is deleted. */
    @Synchronized
    fun markSeeded() {
        if (db.seeded) return
        db = db.copy(seeded = true)
        save()
    }

    @Synchronized
    fun addArea(name: String): Area {
        val area = Area(name = name.trim())
        db = db.copy(areas = db.areas + area)
        save()
        return area
    }

    @Synchronized
    fun createSession(
        areaId: String,
        beforePath: String,
        sample: Boolean = false,
        // When a check was made. A default of the clock, and a parameter so a test can say when:
        // two checks made in the same millisecond have no order between them, and the widget's
        // "newest check" is decided by that order.
        createdAt: Long = System.currentTimeMillis(),
    ): Session {
        val session = Session(
            areaId = areaId,
            beforePath = beforePath,
            sample = sample,
            createdAt = createdAt,
        )
        db = db.copy(sessions = db.sessions + session)
        save()
        return session
    }

    @Synchronized
    fun completeSession(id: String, afterPath: String, overlayPath: String?, changedPercent: Float, verdict: String?, clutterSummary: String? = null) {
        db = db.copy(
            sessions = db.sessions.map {
                if (it.id == id) it.copy(
                    afterPath = afterPath,
                    overlayPath = overlayPath,
                    completedAt = System.currentTimeMillis(),
                    changedPercent = changedPercent,
                    verdict = verdict,
                    clutterSummary = clutterSummary,
                ) else it
            }
        )
        save()
    }

    /**
     * Removes one check, finished or still waiting for its AFTER photo, and hands back what it was
     * so the photos it held can be removed with it. A check that is not there returns null and
     * changes nothing.
     */
    @Synchronized
    fun deleteSession(id: String): Session? {
        val removed = db.sessions.firstOrNull { it.id == id } ?: return null
        db = db.copy(sessions = db.sessions.filterNot { it.id == id })
        save()
        return removed
    }

    /**
     * Removes an area and every check in it, including one still waiting for its AFTER photo, and
     * returns those checks so their photos can be removed too.
     */
    @Synchronized
    fun deleteArea(id: String): List<Session> {
        val removed = db.sessions.filter { it.areaId == id }
        db = db.copy(
            areas = db.areas.filterNot { it.id == id },
            sessions = db.sessions.filterNot { it.areaId == id },
        )
        save()
        return removed
    }

    /** Consecutive days (ending today or yesterday) with at least one completed session. */
    @Synchronized
    fun streakDays(now: Long = System.currentTimeMillis()): Int {
        val dayMillis = 86_400_000L
        fun dayOf(ts: Long): Long = ts / dayMillis
        val days = db.sessions.filter { !it.sample }.mapNotNull { it.completedAt }.map(::dayOf).toSet()
        if (days.isEmpty()) return 0
        var cursor = dayOf(now)
        if (cursor !in days) cursor -= 1
        if (cursor !in days) return 0
        var streak = 0
        while (cursor in days) {
            streak++
            cursor -= 1
        }
        return streak
    }
}
