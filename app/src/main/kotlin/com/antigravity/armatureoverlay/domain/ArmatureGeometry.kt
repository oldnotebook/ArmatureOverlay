package com.antigravity.armatureoverlay.domain

import kotlin.math.abs

/**
 * Pure geometric engine computing exact coordinates for the Armature of the Rectangle.
 * Shared between the live Compose viewfinder overlay and high-resolution JPEG bitmap rendering
 * so the saved overlay photo matches the camera preview identically.
 */
object ArmatureGeometry {

  fun computeSegments(
    width: Float,
    height: Float,
    variant: ArmatureVariant,
  ): List<ArmatureSegment> {
    if (width <= 0f || height <= 0f) return emptyList()

    val tl = ArmaturePoint(0f, 0f)
    val tr = ArmaturePoint(width, 0f)
    val br = ArmaturePoint(width, height)
    val bl = ArmaturePoint(0f, height)

    val mt = ArmaturePoint(width * 0.5f, 0f)
    val mr = ArmaturePoint(width, height * 0.5f)
    val mb = ArmaturePoint(width * 0.5f, height)
    val ml = ArmaturePoint(0f, height * 0.5f)

    return when (variant) {
      ArmatureVariant.HARMONIC_14 -> buildHarmonicSegments(
        tl = tl,
        tr = tr,
        br = br,
        bl = bl,
        mt = mt,
        mr = mr,
        mb = mb,
        ml = ml,
        includeMedians = false,
      )

      ArmatureVariant.BOULEAU_COMPLETE -> buildHarmonicSegments(
        tl = tl,
        tr = tr,
        br = br,
        bl = bl,
        mt = mt,
        mr = mr,
        mb = mb,
        ml = ml,
        includeMedians = true,
      )

      ArmatureVariant.DYNAMIC_SYMMETRY -> buildDynamicSymmetrySegments(
        width = width,
        height = height,
        tl = tl,
        tr = tr,
        br = br,
        bl = bl,
      )

      ArmatureVariant.RABATMENT -> buildRabatmentSegments(
        width = width,
        height = height,
        tl = tl,
        tr = tr,
        br = br,
        bl = bl,
      )
    }
  }

  /**
   * Computes primary compositional focal points ("Eyes" of the rectangle) where major diagonals
   * and reciprocals intersect.
   */
  fun computeFocalPoints(
    width: Float,
    height: Float,
    variant: ArmatureVariant,
  ): List<ArmaturePoint> {
    if (width <= 0f || height <= 0f) return emptyList()

    return when (variant) {
      ArmatureVariant.HARMONIC_14,
      ArmatureVariant.BOULEAU_COMPLETE -> {
        // In Bouleau's Harmonic Armature, main diagonals intersect corner-to-midpoint lines
        // at exact 1/3 & 2/3 proportions, and intersect the central diamond at 1/4 & 3/4.
        // We highlight the 4 primary harmonic third intersections ("Eyes").
        val x1 = width / 3f
        val x2 = width * 2f / 3f
        val y1 = height / 3f
        val y2 = height * 2f / 3f
        listOf(
          ArmaturePoint(x1, y1),
          ArmaturePoint(x2, y1),
          ArmaturePoint(x1, y2),
          ArmaturePoint(x2, y2),
        )
      }

      ArmatureVariant.DYNAMIC_SYMMETRY -> {
        val denom = width * width + height * height
        val xNear = (width * height * height) / denom
        val xFar = width - xNear
        val yNear = (height * width * width) / denom
        val yFar = height - yNear
        if (abs(xFar - xNear) < 1e-3f && abs(yFar - yNear) < 1e-3f) {
          listOf(ArmaturePoint(width * 0.5f, height * 0.5f))
        } else {
          listOf(
            ArmaturePoint(xNear, yFar),
            ArmaturePoint(xFar, yFar),
            ArmaturePoint(xNear, yNear),
            ArmaturePoint(xFar, yNear),
          )
        }
      }

      ArmatureVariant.RABATMENT -> {
        if (abs(width - height) < 1e-3f) {
          listOf(ArmaturePoint(width * 0.5f, height * 0.5f))
        } else if (width > height) {
          // Intersections of main diagonals with the two vertical rabatment lines x = H and x = W - H
          val s = height
          val yAtS = (height * s) / width
          listOf(
            ArmaturePoint(s, yAtS),
            ArmaturePoint(s, height - yAtS),
            ArmaturePoint(width - s, yAtS),
            ArmaturePoint(width - s, height - yAtS),
          )
        } else {
          // Portrait: horizontal rabatment lines y = W and y = H - W
          val s = width
          val xAtS = (width * s) / height
          listOf(
            ArmaturePoint(xAtS, s),
            ArmaturePoint(width - xAtS, s),
            ArmaturePoint(xAtS, height - s),
            ArmaturePoint(width - xAtS, height - s),
          )
        }
      }
    }
  }

  private fun buildHarmonicSegments(
    tl: ArmaturePoint,
    tr: ArmaturePoint,
    br: ArmaturePoint,
    bl: ArmaturePoint,
    mt: ArmaturePoint,
    mr: ArmaturePoint,
    mb: ArmaturePoint,
    ml: ArmaturePoint,
    includeMedians: Boolean,
  ): List<ArmatureSegment> = buildList {
    // 1. Two main corner-to-corner diagonals
    add(ArmatureSegment(tl, br, LineRole.PRIMARY_DIAGONAL))
    add(ArmatureSegment(tr, bl, LineRole.PRIMARY_DIAGONAL))

    // 2. Optional vertical and horizontal medians (2 lines in Bouleau's 16-line complete armature)
    if (includeMedians) {
      add(ArmatureSegment(mt, mb, LineRole.MEDIAN))
      add(ArmatureSegment(ml, mr, LineRole.MEDIAN))
    }

    // 3. Eight corner-to-opposite-midpoint lines
    add(ArmatureSegment(tl, mb, LineRole.RECIPROCAL))
    add(ArmatureSegment(tl, mr, LineRole.RECIPROCAL))
    add(ArmatureSegment(tr, mb, LineRole.RECIPROCAL))
    add(ArmatureSegment(tr, ml, LineRole.RECIPROCAL))
    add(ArmatureSegment(bl, mt, LineRole.RECIPROCAL))
    add(ArmatureSegment(bl, mr, LineRole.RECIPROCAL))
    add(ArmatureSegment(br, mt, LineRole.RECIPROCAL))
    add(ArmatureSegment(br, ml, LineRole.RECIPROCAL))

    // 4. Four central diamond (lozenge) lines joining adjacent midpoints
    add(ArmatureSegment(mt, mr, LineRole.SECONDARY))
    add(ArmatureSegment(mr, mb, LineRole.SECONDARY))
    add(ArmatureSegment(mb, ml, LineRole.SECONDARY))
    add(ArmatureSegment(ml, mt, LineRole.SECONDARY))
  }

  private fun buildDynamicSymmetrySegments(
    width: Float,
    height: Float,
    tl: ArmaturePoint,
    tr: ArmaturePoint,
    br: ArmaturePoint,
    bl: ArmaturePoint,
  ): List<ArmatureSegment> = buildList {
    // 1. Two main diagonals
    add(ArmatureSegment(tl, br, LineRole.PRIMARY_DIAGONAL))
    add(ArmatureSegment(tr, bl, LineRole.PRIMARY_DIAGONAL))

    // If nearly square, reciprocals coincide with main diagonals; add medians instead
    if (abs(width - height) < 1e-3f) {
      add(ArmatureSegment(ArmaturePoint(width * 0.5f, 0f), ArmaturePoint(width * 0.5f, height), LineRole.MEDIAN))
      add(ArmatureSegment(ArmaturePoint(0f, height * 0.5f), ArmaturePoint(width, height * 0.5f), LineRole.MEDIAN))
      return@buildList
    }

    // 2. Four 90-degree reciprocal diagonals from each corner perpendicular to the main diagonals
    if (width >= height) {
      val offset = (height * height) / width
      add(ArmatureSegment(bl, ArmaturePoint(offset, 0f), LineRole.RECIPROCAL))
      add(ArmatureSegment(tl, ArmaturePoint(offset, height), LineRole.RECIPROCAL))
      add(ArmatureSegment(br, ArmaturePoint(width - offset, 0f), LineRole.RECIPROCAL))
      add(ArmatureSegment(tr, ArmaturePoint(width - offset, height), LineRole.RECIPROCAL))
    } else {
      val offset = (width * width) / height
      add(ArmatureSegment(tl, ArmaturePoint(width, offset), LineRole.RECIPROCAL))
      add(ArmatureSegment(tr, ArmaturePoint(0f, offset), LineRole.RECIPROCAL))
      add(ArmatureSegment(bl, ArmaturePoint(width, height - offset), LineRole.RECIPROCAL))
      add(ArmatureSegment(br, ArmaturePoint(0f, height - offset), LineRole.RECIPROCAL))
    }

    // 3. Four harmonic axes passing vertically and horizontally through the 4 "Eyes"
    val denom = width * width + height * height
    val xNear = (width * height * height) / denom
    val xFar = width - xNear
    val yNear = (height * width * width) / denom
    val yFar = height - yNear

    add(ArmatureSegment(ArmaturePoint(xNear, 0f), ArmaturePoint(xNear, height), LineRole.SECONDARY))
    add(ArmatureSegment(ArmaturePoint(xFar, 0f), ArmaturePoint(xFar, height), LineRole.SECONDARY))
    add(ArmatureSegment(ArmaturePoint(0f, yNear), ArmaturePoint(width, yNear), LineRole.SECONDARY))
    add(ArmatureSegment(ArmaturePoint(0f, yFar), ArmaturePoint(width, yFar), LineRole.SECONDARY))
  }

  private fun buildRabatmentSegments(
    width: Float,
    height: Float,
    tl: ArmaturePoint,
    tr: ArmaturePoint,
    br: ArmaturePoint,
    bl: ArmaturePoint,
  ): List<ArmatureSegment> = buildList {
    // 1. Two main diagonals
    add(ArmatureSegment(tl, br, LineRole.PRIMARY_DIAGONAL))
    add(ArmatureSegment(tr, bl, LineRole.PRIMARY_DIAGONAL))

    if (abs(width - height) < 1e-3f) {
      return@buildList
    }

    if (width > height) {
      val s = height
      val leftTop = ArmaturePoint(s, 0f)
      val leftBottom = ArmaturePoint(s, height)
      val rightTop = ArmaturePoint(width - s, 0f)
      val rightBottom = ArmaturePoint(width - s, height)

      // Two rabatment verticals
      add(ArmatureSegment(leftTop, leftBottom, LineRole.MEDIAN))
      add(ArmatureSegment(rightTop, rightBottom, LineRole.MEDIAN))

      // Four diagonals of the two rabatted squares
      add(ArmatureSegment(tl, leftBottom, LineRole.RECIPROCAL))
      add(ArmatureSegment(bl, leftTop, LineRole.RECIPROCAL))
      add(ArmatureSegment(rightTop, br, LineRole.RECIPROCAL))
      add(ArmatureSegment(rightBottom, tr, LineRole.RECIPROCAL))
    } else {
      val s = width
      val topLeft = ArmaturePoint(0f, s)
      val topRight = ArmaturePoint(width, s)
      val bottomLeft = ArmaturePoint(0f, height - s)
      val bottomRight = ArmaturePoint(width, height - s)

      // Two rabatment horizontals
      add(ArmatureSegment(topLeft, topRight, LineRole.MEDIAN))
      add(ArmatureSegment(bottomLeft, bottomRight, LineRole.MEDIAN))

      // Four diagonals of the two rabatted squares
      add(ArmatureSegment(tl, topRight, LineRole.RECIPROCAL))
      add(ArmatureSegment(tr, topLeft, LineRole.RECIPROCAL))
      add(ArmatureSegment(bottomLeft, br, LineRole.RECIPROCAL))
      add(ArmatureSegment(bottomRight, bl, LineRole.RECIPROCAL))
    }
  }
}
