package com.antigravity.armatureoverlay.domain

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Quick compositional tonal presets useful alongside the Armature of the Rectangle
 * (especially B&W Value / Notan study for checking light/shadow masses along diagonals).
 */
enum class TonePreset(
  val label: String,
  val brightness: Float,
  val contrast: Float,
  val hueDegrees: Float,
  val saturation: Float,
) {
  NATURAL("Natural", 0f, 0f, 0f, 0f),
  BW_VALUE("B&W Value", 0.03f, 0.35f, 0f, -1f),
  HIGH_CONTRAST("Punchy", 0f, 0.42f, 0f, 0.12f),
  WARM_FILM("Warm", 0.04f, 0.12f, -8f, 0.15f),
  COOL_TONE("Cool", 0f, 0.10f, 10f, -0.08f),
}

/**
 * Which live camera parameter is currently open in the inline unobstructed scrubber bar.
 */
enum class ActiveInlineControl(val label: String) {
  NONE(""),
  EXPOSURE_EV("Exposure EV"),
  BRIGHTNESS("Photo Brightness"),
  CONTRAST("Photo Contrast"),
  HUE("Photo Hue"),
  F_STOP("f-Stop Aperture"),
}

/**
 * Real-time image color & exposure adjustments applied to both the live viewfinder
 * and captured high-resolution photos.
 */
data class ImageColorAdjustments(
  val exposureEvIndex: Int = 0,
  val brightness: Float = 0f,   // -1f .. +1f (0f = neutral)
  val contrast: Float = 0f,     // -1f .. +1f (0f = neutral)
  val hueDegrees: Float = 0f,   // -180f .. +180f (0f = neutral)
  val saturation: Float = 0f,   // -1f .. +1f (-1f = B&W value study, 0f = neutral)
  val activePreset: TonePreset? = TonePreset.NATURAL,
) {
  val hasMatrixAdjustments: Boolean
    get() = abs(brightness) > 1e-3f ||
      abs(contrast) > 1e-3f ||
      abs(hueDegrees) > 0.1f ||
      abs(saturation) > 1e-3f

  val isAnyModified: Boolean
    get() = exposureEvIndex != 0 || hasMatrixAdjustments
}

/**
 * Pure 4x5 Android/Compose ColorMatrix math and HSL color conversion utilities.
 * Shared between live GPU Compose rendering and high-res JPEG Bitmap rendering.
 */
object ColorMatrixMath {

  private const val LUM_R = 0.2126f
  private const val LUM_G = 0.7152f
  private const val LUM_B = 0.0722f

  val IDENTITY: FloatArray = floatArrayOf(
    1f, 0f, 0f, 0f, 0f,
    0f, 1f, 0f, 0f, 0f,
    0f, 0f, 1f, 0f, 0f,
    0f, 0f, 0f, 1f, 0f,
  )

  /**
   * Builds a 20-element 4x5 row-major color matrix combining saturation, luminance-preserving
   * hue rotation, contrast around mid-gray (127.5), and additive brightness.
   */
  fun buildColorMatrix(adjustments: ImageColorAdjustments): FloatArray {
    if (!adjustments.hasMatrixAdjustments) {
      return IDENTITY.copyOf()
    }

    val satMatrix = buildSaturationMatrix(adjustments.saturation.coerceIn(-1f, 1f))
    val hueMatrix = buildHueRotationMatrix(adjustments.hueDegrees.coerceIn(-180f, 180f))
    val bcMatrix = buildBrightnessContrastMatrix(
      brightness = adjustments.brightness.coerceIn(-1f, 1f),
      contrast = adjustments.contrast.coerceIn(-1f, 1f),
    )

    val hueAfterSat = multiply4x5(hueMatrix, satMatrix)
    return multiply4x5(bcMatrix, hueAfterSat)
  }

  /**
   * Applies a 4x5 [matrix] to an `(r, g, b)` pixel in `0..255` range (useful for unit testing).
   */
  fun transformRgb(matrix: FloatArray, r: Int, g: Int, b: Int): Triple<Int, Int, Int> {
    val rf = r.toFloat()
    val gf = g.toFloat()
    val bf = b.toFloat()
    val outR = (matrix[0] * rf + matrix[1] * gf + matrix[2] * bf + matrix[4]).roundToInt().coerceIn(0, 255)
    val outG = (matrix[5] * rf + matrix[6] * gf + matrix[7] * bf + matrix[9]).roundToInt().coerceIn(0, 255)
    val outB = (matrix[10] * rf + matrix[11] * gf + matrix[12] * bf + matrix[14]).roundToInt().coerceIn(0, 255)
    return Triple(outR, outG, outB)
  }

  /**
   * Converts HSL (`hueDegrees` in `0..360`, `saturation` in `0..1`, `lightness` in `0..1`)
   * to an opaque `0xFFRRGGBB` ARGB integer for custom overlay line hue & brightness control.
   */
  fun hslToArgb(
    hueDegrees: Float,
    saturation: Float,
    lightness: Float,
  ): Int {
    val h = ((hueDegrees % 360f) + 360f) % 360f
    val s = saturation.coerceIn(0f, 1f)
    val l = lightness.coerceIn(0f, 1f)

    val c = (1f - abs(2f * l - 1f)) * s
    val x = c * (1f - abs((h / 60f) % 2f - 1f))
    val m = l - c * 0.5f

    val (r1, g1, b1) = when {
      h < 60f -> Triple(c, x, 0f)
      h < 120f -> Triple(x, c, 0f)
      h < 180f -> Triple(0f, c, x)
      h < 240f -> Triple(0f, x, c)
      h < 300f -> Triple(x, 0f, c)
      else -> Triple(c, 0f, x)
    }

    val r = ((r1 + m) * 255f).roundToInt().coerceIn(0, 255)
    val g = ((g1 + m) * 255f).roundToInt().coerceIn(0, 255)
    val b = ((b1 + m) * 255f).roundToInt().coerceIn(0, 255)
    return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
  }

  private fun buildSaturationMatrix(saturationDelta: Float): FloatArray {
    val s = (1f + saturationDelta).coerceIn(0f, 2f)
    val inv = 1f - s
    val r = inv * LUM_R
    val g = inv * LUM_G
    val b = inv * LUM_B
    return floatArrayOf(
      r + s, g, b, 0f, 0f,
      r, g + s, b, 0f, 0f,
      r, g, b + s, 0f, 0f,
      0f, 0f, 0f, 1f, 0f,
    )
  }

  private fun buildHueRotationMatrix(degrees: Float): FloatArray {
    if (abs(degrees) < 1e-3f) return IDENTITY.copyOf()
    val rad = (degrees.toDouble() * PI) / 180.0
    val cosVal = cos(rad).toFloat()
    val sinVal = sin(rad).toFloat()

    // W3C / SVG luminance-preserving RGB hue rotation matrix
    return floatArrayOf(
      0.213f + cosVal * 0.787f - sinVal * 0.213f,
      0.715f - cosVal * 0.715f - sinVal * 0.715f,
      0.072f - cosVal * 0.072f + sinVal * 0.928f,
      0f,
      0f,

      0.213f - cosVal * 0.213f + sinVal * 0.143f,
      0.715f + cosVal * 0.285f + sinVal * 0.140f,
      0.072f - cosVal * 0.072f - sinVal * 0.283f,
      0f,
      0f,

      0.213f - cosVal * 0.213f - sinVal * 0.787f,
      0.715f - cosVal * 0.715f + sinVal * 0.715f,
      0.072f + cosVal * 0.928f + sinVal * 0.072f,
      0f,
      0f,

      0f, 0f, 0f, 1f, 0f,
    )
  }

  private fun buildBrightnessContrastMatrix(
    brightness: Float,
    contrast: Float,
  ): FloatArray {
    // Contrast factor: -1 -> 0.35x, 0 -> 1.0x, +1 -> 2.0x
    val c = if (contrast >= 0f) {
      1f + contrast
    } else {
      1f + contrast * 0.65f
    }
    // Pivot contrast around mid-gray 127.5, plus additive brightness (-110 .. +110)
    val translate = 127.5f * (1f - c) + (brightness * 110f)

    return floatArrayOf(
      c, 0f, 0f, 0f, translate,
      0f, c, 0f, 0f, translate,
      0f, 0f, c, 0f, translate,
      0f, 0f, 0f, 1f, 0f,
    )
  }

  /**
   * Concatenates two 4x5 color matrices (`result = a * b`, applying `b` first then `a`).
   */
  fun multiply4x5(a: FloatArray, b: FloatArray): FloatArray {
    val out = FloatArray(20)
    for (row in 0 until 4) {
      val rOff = row * 5
      for (col in 0 until 4) {
        out[rOff + col] =
          a[rOff + 0] * b[0 + col] +
            a[rOff + 1] * b[5 + col] +
            a[rOff + 2] * b[10 + col] +
            a[rOff + 3] * b[15 + col]
      }
      out[rOff + 4] =
        a[rOff + 0] * b[4] +
          a[rOff + 1] * b[9] +
          a[rOff + 2] * b[14] +
          a[rOff + 3] * b[19] +
          a[rOff + 4]
    }
    return out
  }
}
