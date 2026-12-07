package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.ring.Wallpapers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperCatalogTest {

    @Test
    fun everyCategoryHasAtLeastEight() {
        Wallpapers.IMAGES.forEach { (realm, pics) -> assertTrue("$realm", pics.size >= 8) }
        assertTrue(Wallpapers.GRADIENTS.size >= 8)
        val ids = Wallpapers.IMAGES.values.flatten().map { it.id }
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun removedWallpapersFallBackToTheDefault() {
        assertEquals("SPACE" to "space_andromeda", Wallpapers.normalize("LEGENDS", "legend_lion"))
        assertEquals("SPACE" to "space_andromeda", Wallpapers.normalize("SUCCESS", "anything"))
        assertEquals("SPACE" to "space_andromeda", Wallpapers.normalize("ANIMAL", "gone_id"))
    }

    @Test
    fun movedWallpapersKeepTheirPicture() {
        assertEquals("LANDSCAPE" to "nature_glacier", Wallpapers.normalize("NATURE", "nature_glacier"))
        assertEquals("SPACE" to "nature_everest", Wallpapers.normalize("NATURE", "nature_everest"))
        assertEquals("SIMPLE", Wallpapers.normalize("COLOR", "nope").first)
        assertEquals("ANIMAL" to "animal_fox", Wallpapers.normalize("ANIMAL", "animal_fox"))
    }
}
