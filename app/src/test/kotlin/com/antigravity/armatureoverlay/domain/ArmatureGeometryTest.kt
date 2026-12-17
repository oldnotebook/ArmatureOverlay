package com.antigravity.armatureoverlay.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import kotlin.math.abs

@RunWith(JUnit4::class)
class ArmatureGeometryTest {

  @Test
  fun harmonic14_generatesExact14SegmentsWithinBounds() {
    val width = 1200f
    val height = 900f
    val segments = ArmatureGeometry.computeSegments(width, height, ArmatureVariant.HARMONIC_14)

    assertEquals(14, segments.size)
    assertEquals(2, segments.count { it.role == LineRole.PRIMARY_DIAGONAL })
    assertEquals(8, segments.count { it.role == LineRole.RECIPROCAL })
    assertEquals(4, segments.count { it.role == LineRole.SECONDARY })

    for (seg in segments) {
      assertTrue(seg.start.x in 0f..width)
      assertTrue(seg.start.y in 0f..height)
      assertTrue(seg.end.x in 0f..width)
      assertTrue(seg.end.y in 0f..height)
    }

    val eyes = ArmatureGeometry.computeFocalPoints(width, height, ArmatureVariant.HARMONIC_14)
    assertEquals(4, eyes.size)
    assertEquals(400f, eyes[0].x, 1e-2f)
    assertEquals(300f, eyes[0].y, 1e-2f)
  }

  @Test
  fun bouleauComplete_generates16SegmentsIncludingMedians() {
    val segments = ArmatureGeometry.computeSegments(900f, 1200f, ArmatureVariant.BOULEAU_COMPLETE)
    assertEquals(16, segments.size)
    assertEquals(2, segments.count { it.role == LineRole.MEDIAN })
  }

  @Test
  fun dynamicSymmetry_reciprocalsArePerpendicularToMainDiagonals_landscapeAndPortrait() {
    for ((w, h) in listOf(1500f to 1000f, 1000f to 1500f, 1618f to 1000f)) {
      val segments = ArmatureGeometry.computeSegments(w, h, ArmatureVariant.DYNAMIC_SYMMETRY)
      assertEquals(10, segments.size)

      val reciprocals = segments.filter { it.role == LineRole.RECIPROCAL }
      assertEquals(4, reciprocals.size)

      // Each reciprocal must be perpendicular to one of the two main diagonals: (±w, h)
      for (rec in reciprocals) {
        val dx = rec.end.x - rec.start.x
        val dy = rec.end.y - rec.start.y
        val dotDiag1 = abs(dx * w + dy * h)
        val dotDiag2 = abs(dx * (-w) + dy * h)
        assertTrue(
          "Expected reciprocal ($dx, $dy) to be 90° perpendicular to a main diagonal in ${w}x${h}",
          minOf(dotDiag1, dotDiag2) < 1f,
        )
      }
    }
  }

  @Test
  fun rabatment_constructsInwardSquaresAndDiagonals() {
    val landscape = ArmatureGeometry.computeSegments(1200f, 800f, ArmatureVariant.RABATMENT)
    assertEquals(8, landscape.size)

    val portrait = ArmatureGeometry.computeSegments(800f, 1200f, ArmatureVariant.RABATMENT)
    assertEquals(8, portrait.size)
  }

  @Test
  fun armatureConfig_defaultsToBouleauCompleteArmature() {
    val config = ArmatureConfig()
    assertEquals(ArmatureVariant.BOULEAU_COMPLETE, config.variant)
  }
}
