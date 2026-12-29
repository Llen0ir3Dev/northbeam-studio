package dev.northbeam.model

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StudioModelTest {
    @Test
    fun qualityLabelMatchesReferenceProfiles() {
        assertEquals("720p30", QualityProfile(1280, 720, 30, 3000).label)
        assertEquals("1080p60", QualityProfile(1920, 1080, 60, 8000).label)
    }

    @Test
    fun textAndImageLayersRoundTripThroughDataStoreSerialization() {
        val scene = Scene(
            id = "scene-test",
            name = "Main",
            layers = listOf(
                Layer.Camera(id = "camera"),
                Layer.Text(
                    id = "text-1",
                    name = "LIVE NOW",
                    content = "LIVE NOW",
                    fontSizeSp = 42f,
                    outlineWidth = 4f,
                    transform = Transform(x = 0.5f, y = 0.22f),
                ),
                Layer.Image(
                    id = "image-1",
                    name = "Sticker",
                    uri = "content://media/external/images/media/1",
                    transform = Transform(x = 0.7f, y = 0.4f, scale = 0.5f, visible = false),
                ),
            ),
        )
        val json = Json { encodeDefaults = true }
        val restored = json.decodeFromString<Scene>(json.encodeToString(Scene.serializer(), scene))
        assertEquals(scene, restored)
        assertFalse((restored.layers[2] as Layer.Image).transform.visible)
        assertTrue((restored.layers[1] as Layer.Text).transform.visible)
    }
}
