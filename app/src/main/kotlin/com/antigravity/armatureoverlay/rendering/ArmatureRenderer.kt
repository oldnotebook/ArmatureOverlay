package com.antigravity.armatureoverlay.rendering

import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.antigravity.armatureoverlay.domain.ArmatureConfig
import com.antigravity.armatureoverlay.domain.ArmatureGeometry
import com.antigravity.armatureoverlay.domain.LineRole
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Shared visual renderer for the Armature of the Rectangle across both:
 * 1. Jetpack Compose [DrawScope] (live camera preview)
 * 2. Android [AndroidCanvas] (high-resolution captured photo bitmap)
 *
 * Stroke widths and focal markers scale proportionally to `min(width, height)` so the exported
 * `_armature.jpg` image has identical line weights and contrast to the viewfinder.
 */
object ArmatureRenderer {

  private fun roleStrokeMultiplier(role: LineRole): Float =
    when (role) {
      LineRole.PRIMARY_DIAGONAL -> 1.35f
      LineRole.RECIPROCAL -> 1.0f
      LineRole.MEDIAN -> 0.95f
      LineRole.SECONDARY -> 0.85f
    }

  private fun roleAlphaMultiplier(role: LineRole): Float =
    when (role) {
      LineRole.PRIMARY_DIAGONAL -> 1.0f
      LineRole.RECIPROCAL -> 0.86f
      LineRole.MEDIAN -> 0.78f
      LineRole.SECONDARY -> 0.72f
    }

  fun DrawScope.drawArmatureOverlay(config: ArmatureConfig) {
    val width = size.width
    val height = size.height
    if (width <= 0f || height <= 0f) return

    val minDim = min(width, height)
    val baseStroke = (minDim / 360f).coerceAtLeast(1.2f) * config.strokeScale
    val baseColor = Color(config.resolvedArgb)
    val haloBaseColor = if (config.isDarkStroke) Color.White else Color.Black
    val haloStrength = config.contrastHalo.coerceIn(0f, 1f)
    val masterAlpha = config.opacity.coerceIn(0.1f, 1.0f)

    val segments = ArmatureGeometry.computeSegments(width, height, config.variant)

    // Pass 1: Adjustable contrast halo so lines remain legible over highlights or shadows
    if (haloStrength > 0.01f) {
      for (segment in segments) {
        val strokeWidth = baseStroke * roleStrokeMultiplier(segment.role)
        val shadowAlpha = (masterAlpha * roleAlphaMultiplier(segment.role) * haloStrength).coerceIn(0f, 1f)
        drawLine(
          color = haloBaseColor.copy(alpha = shadowAlpha),
          start = Offset(segment.start.x, segment.start.y),
          end = Offset(segment.end.x, segment.end.y),
          strokeWidth = strokeWidth + baseStroke * (0.5f + haloStrength * 0.9f),
          cap = StrokeCap.Round,
        )
      }
    }

    // Pass 2: Crisp colored armature strokes
    for (segment in segments) {
      val strokeWidth = baseStroke * roleStrokeMultiplier(segment.role)
      val lineAlpha = (masterAlpha * roleAlphaMultiplier(segment.role)).coerceIn(0f, 1f)
      drawLine(
        color = baseColor.copy(alpha = lineAlpha),
        start = Offset(segment.start.x, segment.start.y),
        end = Offset(segment.end.x, segment.end.y),
        strokeWidth = strokeWidth,
        cap = StrokeCap.Round,
      )
    }

    // Pass 3: Optional harmonic "Eyes" (focal intersection rings)
    if (config.showFocalEyes) {
      val focalPoints = ArmatureGeometry.computeFocalPoints(width, height, config.variant)
      val eyeRadius = baseStroke * 3.4f
      for (pt in focalPoints) {
        if (haloStrength > 0.01f) {
          drawCircle(
            color = haloBaseColor.copy(alpha = (masterAlpha * haloStrength).coerceIn(0f, 1f)),
            radius = eyeRadius,
            center = Offset(pt.x, pt.y),
            style = Stroke(width = baseStroke * (1.2f + haloStrength * 0.8f)),
          )
        }
        drawCircle(
          color = baseColor.copy(alpha = (masterAlpha * 0.95f).coerceIn(0f, 1f)),
          radius = eyeRadius,
          center = Offset(pt.x, pt.y),
          style = Stroke(width = baseStroke * 0.95f),
        )
      }
    }

    // Pass 4: Outer rectangle framing border
    if (config.showBorder) {
      val borderStroke = baseStroke * 1.4f
      val half = borderStroke * 0.5f
      drawRect(
        color = baseColor.copy(alpha = (masterAlpha * 0.9f).coerceIn(0f, 1f)),
        topLeft = Offset(half, half),
        size = Size((width - borderStroke).coerceAtLeast(0f), (height - borderStroke).coerceAtLeast(0f)),
        style = Stroke(width = borderStroke),
      )
    }
  }

  fun drawArmatureOnBitmapCanvas(
    canvas: AndroidCanvas,
    width: Int,
    height: Int,
    config: ArmatureConfig,
  ) {
    val w = width.toFloat()
    val h = height.toFloat()
    if (w <= 0f || h <= 0f) return

    val minDim = min(w, h)
    val baseStroke = (minDim / 360f).coerceAtLeast(1.5f) * config.strokeScale
    val masterAlpha = config.opacity.coerceIn(0.1f, 1.0f)
    val haloStrength = config.contrastHalo.coerceIn(0f, 1f)

    val argb = config.resolvedArgb
    val r = (argb shr 16) and 0xFF
    val g = (argb shr 8) and 0xFF
    val b = argb and 0xFF

    val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeCap = Paint.Cap.ROUND
      color = if (config.isDarkStroke) android.graphics.Color.WHITE else android.graphics.Color.BLACK
    }

    val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeCap = Paint.Cap.ROUND
    }

    val segments = ArmatureGeometry.computeSegments(w, h, config.variant)

    // Pass 1: Contrast halo
    if (haloStrength > 0.01f) {
      for (segment in segments) {
        val strokeWidth = baseStroke * roleStrokeMultiplier(segment.role)
        val shadowAlpha = (masterAlpha * roleAlphaMultiplier(segment.role) * haloStrength * 255f)
          .roundToInt()
          .coerceIn(0, 255)
        shadowPaint.alpha = shadowAlpha
        shadowPaint.strokeWidth = strokeWidth + baseStroke * (0.5f + haloStrength * 0.9f)
        canvas.drawLine(
          segment.start.x,
          segment.start.y,
          segment.end.x,
          segment.end.y,
          shadowPaint,
        )
      }
    }

    // Pass 2: Colored armature lines
    for (segment in segments) {
      val strokeWidth = baseStroke * roleStrokeMultiplier(segment.role)
      val alphaInt = (masterAlpha * roleAlphaMultiplier(segment.role) * 255f)
        .roundToInt()
        .coerceIn(0, 255)
      linePaint.color = android.graphics.Color.argb(alphaInt, r, g, b)
      linePaint.strokeWidth = strokeWidth
      canvas.drawLine(
        segment.start.x,
        segment.start.y,
        segment.end.x,
        segment.end.y,
        linePaint,
      )
    }

    // Pass 3: Harmonic "Eyes"
    if (config.showFocalEyes) {
      val focalPoints = ArmatureGeometry.computeFocalPoints(w, h, config.variant)
      val eyeRadius = baseStroke * 3.4f
      shadowPaint.alpha = (masterAlpha * haloStrength * 255f).roundToInt().coerceIn(0, 255)
      shadowPaint.strokeWidth = baseStroke * (1.2f + haloStrength * 0.8f)

      val eyeAlpha = (masterAlpha * 0.95f * 255f).roundToInt().coerceIn(0, 255)
      linePaint.color = android.graphics.Color.argb(eyeAlpha, r, g, b)
      linePaint.strokeWidth = baseStroke * 0.95f

      for (pt in focalPoints) {
        if (haloStrength > 0.01f) {
          canvas.drawCircle(pt.x, pt.y, eyeRadius, shadowPaint)
        }
        canvas.drawCircle(pt.x, pt.y, eyeRadius, linePaint)
      }
    }

    // Pass 4: Outer rectangle framing border
    if (config.showBorder) {
      val borderStroke = baseStroke * 1.4f
      val half = borderStroke * 0.5f
      val borderAlpha = (masterAlpha * 0.9f * 255f).roundToInt().coerceIn(0, 255)
      linePaint.color = android.graphics.Color.argb(borderAlpha, r, g, b)
      linePaint.strokeWidth = borderStroke
      canvas.drawRect(
        RectF(half, half, (w - half).coerceAtLeast(half), (h - half).coerceAtLeast(half)),
        linePaint,
      )
    }
  }
}
