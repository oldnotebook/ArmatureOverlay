package com.antigravity.armatureoverlay.domain

/**
 * Optical f-stop presets controlling depth-of-field bokeh falloff and subtle wide-open lens vignette.
 * [NATIVE] uses the device camera's physical optics without synthetic blur.
 */
enum class FStopPreset(
  val label: String,
  val fNumber: Float?,
  val blurStrength: Float,     // 0f (sharp edge-to-edge) .. 1f (creamy f/1.4 shallow DoF)
  val clearZoneRatio: Float,   // Clear focal radius as a fraction of min(width, height)
  val falloffRatio: Float,     // Transition feather radius as a fraction of min(width, height)
  val vignetteStrength: Float, // Natural cos^4 optical corner shading when wide open
) {
  NATIVE("Native", null, 0f, 1f, 0.5f, 0f),
  F1_4("f/1.4", 1.4f, 1.00f, 0.16f, 0.30f, 0.22f),
  F2_0("f/2.0", 2.0f, 0.78f, 0.20f, 0.32f, 0.16f),
  F2_8("f/2.8", 2.8f, 0.58f, 0.24f, 0.34f, 0.11f),
  F4_0("f/4.0", 4.0f, 0.40f, 0.29f, 0.36f, 0.07f),
  F5_6("f/5.6", 5.6f, 0.25f, 0.35f, 0.38f, 0.04f),
  F8_0("f/8.0", 8.0f, 0.13f, 0.42f, 0.40f, 0.02f),
  F11("f/11", 11.0f, 0.05f, 0.50f, 0.42f, 0f),
  F16("f/16", 16.0f, 0f, 1.0f, 0.5f, 0f),
  ;

  val hasOpticalEffect: Boolean
    get() = blurStrength > 0.005f || vignetteStrength > 0.005f
}

data class ApertureConfig(
  val fStop: FStopPreset = FStopPreset.NATIVE,
  val focusZoneScale: Float = 1.0f, // 0.6f .. 1.8f multiplier on sharp focal plane radius
  val opticalVignette: Boolean = true,
)

/**
 * Tracks the normalized focus coordinate (`0..1` within the framed rectangle) and whether
 * hardware AF/AE lock (`FocusMeteringAction.Builder.disableAutoCancel()`) is engaged.
 */
data class FocusPointState(
  val normX: Float = 0.5f,
  val normY: Float = 0.5f,
  val isLocked: Boolean = false,
  val showReticle: Boolean = false,
)
