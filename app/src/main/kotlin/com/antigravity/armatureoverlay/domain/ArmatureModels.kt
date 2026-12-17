package com.antigravity.armatureoverlay.domain

/**
 * Classical compositional variants of the Armature of the Rectangle.
 */
enum class ArmatureVariant(
  val title: String,
  val shortLabel: String,
  val description: String,
) {
  HARMONIC_14(
    title = "Harmonic Armature (14-Line)",
    shortLabel = "Harmonic 14",
    description = "2 main diagonals, 8 corner-to-midpoint lines, and 4 central diamond lines.",
  ),
  BOULEAU_COMPLETE(
    title = "Complete Armature (Bouleau 16-Line)",
    shortLabel = "Complete 16",
    description = "Charles Bouleau's full rectangle armature adding central vertical & horizontal medians.",
  ),
  DYNAMIC_SYMMETRY(
    title = "Dynamic Symmetry (Reciprocal)",
    shortLabel = "Reciprocal",
    description = "Jay Hambidge's main diagonals, 90° corner reciprocals, and harmonic Eye axes.",
  ),
  RABATMENT(
    title = "Rabatment of the Square",
    shortLabel = "Rabatment",
    description = "Main diagonals combined with inward-rotated end squares and their diagonals.",
  ),
}

/**
 * Canonical photographic and classical Dynamic Symmetry frame proportions.
 * Ratios are defined as longSide / shortSide (>= 1f) and adapt to portrait or landscape framing.
 */
enum class FrameAspectRatio(
  val label: String,
  val subtitle: String,
  val longToShortRatio: Float,
) {
  RATIO_4_3("4:3", "Sensor Native", 4f / 3f),
  RATIO_3_2("3:2", "35mm Classic", 3f / 2f),
  RATIO_GOLDEN("φ", "Golden 1.618", 1.618034f),
  RATIO_ROOT_2("√2", "Root-2 1.414", 1.4142135f),
  RATIO_16_9("16:9", "Cinema Wide", 16f / 9f),
  RATIO_1_1("1:1", "Square", 1f),
  ;

  fun widthToHeight(isLandscape: Boolean): Float =
    if (isLandscape) longToShortRatio else 1f / longToShortRatio
}

/**
 * High-visibility stroke color presets for live preview and rendered overlay copies.
 */
enum class OverlayColorPreset(
  val label: String,
  val argb: Int,
  val defaultHueDegrees: Float,
  val defaultBrightness: Float,
) {
  AMBER_GOLD("Gold", 0xFFFFD54F.toInt(), 45f, 0.65f),
  CRISP_WHITE("White", 0xFFFFFFFF.toInt(), 45f, 1.0f),
  CYAN("Cyan", 0xFF4DD0E1.toInt(), 187f, 0.59f),
  CORAL("Coral", 0xFFFF6E6E.toInt(), 0f, 0.72f),
  EMERALD("Green", 0xFF69F0AE.toInt(), 151f, 0.68f),
}

enum class LineRole {
  PRIMARY_DIAGONAL,
  MEDIAN,
  RECIPROCAL,
  SECONDARY,
}

data class ArmaturePoint(
  val x: Float,
  val y: Float,
)

data class ArmatureSegment(
  val start: ArmaturePoint,
  val end: ArmaturePoint,
  val role: LineRole,
)

data class ArmatureConfig(
  val variant: ArmatureVariant = ArmatureVariant.BOULEAU_COMPLETE,
  val aspectRatio: FrameAspectRatio = FrameAspectRatio.RATIO_4_3,
  val colorPreset: OverlayColorPreset = OverlayColorPreset.AMBER_GOLD,
  val useCustomHsl: Boolean = false,
  val customHueDegrees: Float = 45f,     // 0f .. 360f rainbow hue for armature lines
  val customBrightness: Float = 0.65f,   // 0.15f .. 1.0f lightness for armature lines
  val contrastHalo: Float = 0.50f,       // 0f .. 1.0f contrast backdrop halo behind lines
  val opacity: Float = 0.85f,
  val strokeScale: Float = 1.0f,
  val showFocalEyes: Boolean = true,
  val showBorder: Boolean = true,
  val previewVisible: Boolean = true,
) {
  val resolvedArgb: Int
    get() = if (useCustomHsl) {
      // Near-1.0 brightness smoothly transitions toward crisp white
      val sat = if (customBrightness > 0.92f) {
        ((1f - customBrightness) / 0.08f).coerceIn(0f, 1f) * 0.92f
      } else {
        0.92f
      }
      ColorMatrixMath.hslToArgb(
        hueDegrees = customHueDegrees,
        saturation = sat,
        lightness = customBrightness,
      )
    } else {
      colorPreset.argb
    }

  val isDarkStroke: Boolean
    get() = useCustomHsl && customBrightness < 0.40f
}
