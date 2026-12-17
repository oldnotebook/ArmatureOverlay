package com.antigravity.armatureoverlay.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class ArmatureGalleryTest {

  @Test
  fun pairRegex_extractsBaseTimestampKeyCorrectly() {
    val pairRegex = Regex("^(IMG_.*?)(?:_(?:armature|clean))?\\.jpe?g$", RegexOption.IGNORE_CASE)

    val cleanName = "IMG_20261214_220241_660_clean.jpg"
    val armatureName = "IMG_20261214_220241_660_armature.jpg"

    val matchClean = pairRegex.matchEntire(cleanName)
    val matchArmature = pairRegex.matchEntire(armatureName)

    assertEquals("IMG_20261214_220241_660", matchClean?.groupValues?.get(1))
    assertEquals("IMG_20261214_220241_660", matchArmature?.groupValues?.get(1))
    assertEquals(matchClean?.groupValues?.get(1), matchArmature?.groupValues?.get(1))
  }

  @Test
  fun pairRegex_handlesCaseInsensitiveExtensions() {
    val pairRegex = Regex("^(IMG_.*?)(?:_(?:armature|clean))?\\.jpe?g$", RegexOption.IGNORE_CASE)

    val upperName = "IMG_20261215_010203_123_ARMATURE.JPEG"
    val match = pairRegex.matchEntire(upperName)
    assertTrue(match != null)
    assertEquals("IMG_20261215_010203_123", match?.groupValues?.get(1))
  }

  @Test
  fun deleteResult_defaultInitializesCleanly() {
    val result = DeleteResult(deletedCount = 3)
    assertEquals(3, result.deletedCount)
    assertTrue(result.unpermittedUris.isEmpty())
    assertEquals(null, result.intentSender)
  }
}
