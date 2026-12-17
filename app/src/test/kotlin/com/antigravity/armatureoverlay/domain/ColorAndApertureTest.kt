package com.antigravity.armatureoverlay.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import kotlin.math.abs

@RunWith(JUnit4::class)
class ColorAndApertureTest {

  @Test
  fun neutralAdjustments_produceExactIdentityColorMatrix() {
    val matrix = ColorMatrixMath.buildColorMatrix(ImageColorAdjustments())
    assertEquals(
      Triple(64, 128, 220),
      ColorMatrixMath.transformRgb(matrix, 64, 128, 220),
    )
  }

  @Test
  fun contrastAdjustment_pivotsCleanlyAroundMidGray() {
    val highContrast = ColorMatrixMath.buildColorMatrix(
      ImageColorAdjustments(contrast = 0.8f),
    )
    val midGray = ColorMatrixMath.transformRgb(highContrast, 128, 128, 128)
    assertTrue(abs(midGray.first - 128) <= 1)

    val bright = ColorMatrixMath.transformRgb(highContrast, 200, 200, 200)
    val dark = ColorMatrixMath.transformRgb(highContrast, 50, 50, 50)
    assertTrue(bright.first > 200)
    assertTrue(dark.first < 50)
  }

  @Test
  fun hueRotation_preservesNeutralGraysAndRotatesChroma() {
    val rotated = ColorMatrixMath.buildColorMatrix(
      ImageColorAdjustments(hueDegrees = 120f),
    )
    // Neutral gray must remain neutral gray for any hue rotation angle
    val gray = ColorMatrixMath.transformRgb(rotated, 150, 150, 150)
    assertTrue(abs(gray.first - 150) <= 1)
    assertTrue(abs(gray.second - 150) <= 1)
    assertTrue(abs(gray.third - 150) <= 1)

    // Pure red rotated +120° shifts dominant channel from R toward G
    val shiftedRed = ColorMatrixMath.transformRgb(rotated, 240, 20, 20)
    assertTrue(shiftedRed.second > shiftedRed.first)
  }

  @Test
  fun bwValuePreset_producesMonochromeOutput() {
    val bwAdjustments = ImageColorAdjustments(
      brightness = TonePreset.BW_VALUE.brightness,
      contrast = TonePreset.BW_VALUE.contrast,
      hueDegrees = TonePreset.BW_VALUE.hueDegrees,
      saturation = TonePreset.BW_VALUE.saturation,
    )
    val matrix = ColorMatrixMath.buildColorMatrix(bwAdjustments)
    val out = ColorMatrixMath.transformRgb(matrix, 230, 80, 35)
    assertEquals(out.first, out.second)
    assertEquals(out.second, out.third)
  }

  @Test
  fun overlayCustomHsl_resolvesExpectedRgbAndHaloPolarity() {
    // Pure red hue (0°), full saturation, 50% lightness
    val redArgb = ColorMatrixMath.hslToArgb(0f, 1f, 0.5f)
    assertEquals(0xFF, (redArgb shr 16) and 0xFF)
    assertEquals(0x00, (redArgb shr 8) and 0xFF)
    assertEquals(0x00, redArgb and 0xFF)

    val darkConfig = ArmatureConfig(useCustomHsl = true, customHueDegrees = 200f, customBrightness = 0.22f)
    assertTrue(darkConfig.isDarkStroke)

    val brightConfig = ArmatureConfig(useCustomHsl = true, customHueDegrees = 45f, customBrightness = 0.75f)
    assertFalse(brightConfig.isDarkStroke)
  }

  @Test
  fun fStopPresets_blurStrengthDecreasesMonotonicallyAsStoppedDown() {
    val opticalStops = listOf(
      FStopPreset.F1_4,
      FStopPreset.F2_0,
      FStopPreset.F2_8,
      FStopPreset.F4_0,
      FStopPreset.F5_6,
      FStopPreset.F8_0,
      FStopPreset.F11,
      FStopPreset.F16,
    )
    for (i in 0 until opticalStops.lastIndex) {
      assertTrue(
        "Expected ${opticalStops[i]} blur >= ${opticalStops[i + 1]}",
        opticalStops[i].blurStrength > opticalStops[i + 1].blurStrength,
      )
    }
    assertFalse(FStopPreset.NATIVE.hasOpticalEffect)
    assertFalse(FStopPreset.F16.hasOpticalEffect)
    assertTrue(FStopPreset.F1_4.hasOpticalEffect)
  }
}
