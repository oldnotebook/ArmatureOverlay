package com.antigravity.armatureoverlay.capture

import com.antigravity.armatureoverlay.domain.FrameAspectRatio
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class DualPhotoCaptureSaverTest {

  @Test
  fun computeCenterCropRect_preservesFullResolutionWhenSensorMatches4By3() {
    val crop = DualPhotoCaptureSaver.computeCenterCropRect(
      srcWidth = 4000,
      srcHeight = 3000,
      targetWidthToHeight = FrameAspectRatio.RATIO_4_3.widthToHeight(isLandscape = true),
    )
    assertEquals(0, crop.left)
    assertEquals(0, crop.top)
    assertEquals(4000, crop.width)
    assertEquals(3000, crop.height)
  }

  @Test
  fun computeCenterCropRect_cropsPortraitToSquareCentered() {
    val crop = DualPhotoCaptureSaver.computeCenterCropRect(
      srcWidth = 3000,
      srcHeight = 4000,
      targetWidthToHeight = FrameAspectRatio.RATIO_1_1.widthToHeight(isLandscape = false),
    )
    assertEquals(0, crop.left)
    assertEquals(500, crop.top)
    assertEquals(3000, crop.width)
    assertEquals(3000, crop.height)
  }

  @Test
  fun computeCenterCropRect_cropsLandscapeTo16By9Centered() {
    val crop = DualPhotoCaptureSaver.computeCenterCropRect(
      srcWidth = 4000,
      srcHeight = 3000,
      targetWidthToHeight = FrameAspectRatio.RATIO_16_9.widthToHeight(isLandscape = true),
    )
    assertEquals(0, crop.left)
    assertEquals(375, crop.top)
    assertEquals(4000, crop.width)
    assertEquals(2250, crop.height)
  }
}
