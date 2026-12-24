package com.vanipy.kemas.data

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Each record's own serializer, used directly.
 *
 * The store serialises the whole database, and the generated database serializer reaches its
 * children's serializers by their instance, so `Area.serializer()` and `Session.serializer()` are
 * never called by the app itself. They are still part of the app's own source line, and a record
 * that cannot be serialised on its own would be a real problem the day one is stored separately -
 * so this uses them, rather than leaving them as generated code nothing calls.
 */
class SerializersTest {
    // The store's own settings, so a round-trip here means the same thing it does in the app.
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test
    fun `an area round-trips through its own serializer`() {
        val area = Area(name = "Kitchen counter")
        val encoded = json.encodeToString(Area.serializer(), area)
        assertTrue(encoded, encoded.contains("Kitchen counter"))
        assertEquals(area, json.decodeFromString(Area.serializer(), encoded))
    }

    @Test
    fun `a session round-trips through its own serializer`() {
        val session = Session(areaId = "area-1", beforePath = "/photos/before.jpg", sample = true)
        val encoded = json.encodeToString(Session.serializer(), session)
        assertTrue(encoded, encoded.contains("/photos/before.jpg"))
        assertEquals(session, json.decodeFromString(Session.serializer(), encoded))
    }
}
