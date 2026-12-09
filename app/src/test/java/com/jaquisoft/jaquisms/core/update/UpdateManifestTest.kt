package com.jaquisoft.jaquisms.core.update

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateManifestTest {

    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    private val sample = """
        {
          "version": "1.0.3",
          "versionCode": 4,
          "channel": "stable",
          "status": "available",
          "minSdk": 26,
          "sizeBytes": 3941421,
          "downloadUrl": "https://pub-32f1b85b672b4ec0a1c51cb08dd67067.r2.dev/jaquisms/releases/1.0.3/JaquiSMS-1.0.3.apk",
          "sha256": "6c0c7f5023f7c96c1c45bb1b1b10dad7ed11363331519bd60ecf8d3102cd6132",
          "releaseNotes": {
            "es": ["Corrección de sesión", "Actualizaciones dentro de la app"],
            "en": ["Session fix", "In-app updates"]
          }
        }
    """.trimIndent()

    @Test
    fun `parses the published manifest format`() {
        val manifest = json.decodeFromString(UpdateManifest.serializer(), sample)

        assertEquals("1.0.3", manifest.version)
        assertEquals(4, manifest.versionCode)
        assertEquals(3941421L, manifest.sizeBytes)
        assertEquals(
            "https://pub-32f1b85b672b4ec0a1c51cb08dd67067.r2.dev/jaquisms/releases/1.0.3/JaquiSMS-1.0.3.apk",
            manifest.downloadUrl,
        )
        assertEquals(2, manifest.notesFor("es").size)
        assertEquals("In-app updates", manifest.notesFor("en").last())
    }

    @Test
    fun `notes follow the spanish language tag`() {
        val manifest = json.decodeFromString(UpdateManifest.serializer(), sample)

        assertEquals("Corrección de sesión", manifest.notesFor("es-CO").first())
        assertEquals("Session fix", manifest.notesFor("en-US").first())
    }

    @Test
    fun `version comparison only accepts newer version codes`() {
        val manifest = json.decodeFromString(UpdateManifest.serializer(), sample)

        assertTrue(manifest.isNewerThan(3))
        assertFalse(manifest.isNewerThan(4))
        assertFalse(manifest.isNewerThan(5))
    }

    @Test
    fun `tolerates missing optional fields`() {
        val manifest = json.decodeFromString(
            UpdateManifest.serializer(),
            """{"version":"1.0.4","versionCode":5,"downloadUrl":"https://x","sha256":"abc"}""",
        )

        assertEquals(null, manifest.sizeBytes)
        assertTrue(manifest.notesFor("es").isEmpty())
    }
}
