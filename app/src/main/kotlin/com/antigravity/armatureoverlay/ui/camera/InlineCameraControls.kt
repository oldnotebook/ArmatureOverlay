package com.antigravity.armatureoverlay.ui.camera

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Camera
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.Exposure
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.antigravity.armatureoverlay.domain.ActiveInlineControl
import com.antigravity.armatureoverlay.domain.ApertureConfig
import com.antigravity.armatureoverlay.domain.FStopPreset
import com.antigravity.armatureoverlay.domain.ImageColorAdjustments
import com.antigravity.armatureoverlay.domain.TonePreset
import kotlin.math.abs
import kotlin.math.roundToInt

private val HUE_SHIFT_SPECTRUM = listOf(
  Color(0xFF00E5FF), // -180° Cyan
  Color(0xFF2979FF), // -120° Blue
  Color(0xFFD500F9), // -60° Magenta
  Color(0xFFFFFFFF), //   0° Neutral
  Color(0xFFFFEA00), // +60° Warm Yellow
  Color(0xFF00E676), // +120° Green
  Color(0xFF00E5FF), // +180° Cyan
)

@Composable
fun InlineCameraControlsBar(
  activeControl: ActiveInlineControl,
  colorAdjustments: ImageColorAdjustments,
  apertureConfig: ApertureConfig,
  hardwareApertures: List<Float>,
  evMin: Int,
  evMax: Int,
  evStep: Float,
  isHoldingCompare: Boolean,
  onSelectControl: (ActiveInlineControl) -> Unit,
  onExposureEvChanged: (Int) -> Unit,
  onBrightnessChanged: (Float) -> Unit,
  onContrastChanged: (Float) -> Unit,
  onHueChanged: (Float) -> Unit,
  onTonePresetSelected: (TonePreset) -> Unit,
  onFStopSelected: (FStopPreset) -> Unit,
  onFocusZoneScaleChanged: (Float) -> Unit,
  onCompareHeldChanged: (Boolean) -> Unit,
  onResetAll: () -> Unit,
) {
  val haptics = LocalHapticFeedback.current
  val hasEvSupport = evMin < evMax && evStep > 0f
  val anyEffectActive = colorAdjustments.isAnyModified || apertureConfig.fStop.hasOpticalEffect

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 10.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    // Expandable single inline scrubber (zero modal sheet / zero dimming over live preview)
    AnimatedVisibility(
      visible = activeControl != ActiveInlineControl.NONE,
      enter = expandVertically() + fadeIn(),
      exit = shrinkVertically() + fadeOut(),
    ) {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xE6151922),
        contentColor = Color.White,
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 2.dp),
      ) {
        when (activeControl) {
          ActiveInlineControl.F_STOP -> FStopInlineScrubber(
            apertureConfig = apertureConfig,
            hardwareApertures = hardwareApertures,
            onFStopSelected = { preset ->
              haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onFStopSelected(preset)
            },
            onFocusZoneScaleChanged = onFocusZoneScaleChanged,
          )

          ActiveInlineControl.EXPOSURE_EV -> if (hasEvSupport) {
            val currentEv = colorAdjustments.exposureEvIndex * evStep
            SingleValueScrubber(
              title = "Sensor Exposure (EV)",
              valueText = "%+.1f EV".format(currentEv),
              value = colorAdjustments.exposureEvIndex.toFloat(),
              valueRange = evMin.toFloat()..evMax.toFloat(),
              steps = (evMax - evMin - 1).coerceAtLeast(0),
              isZeroNeutral = colorAdjustments.exposureEvIndex == 0,
              spectrumTrack = false,
              onValueChange = { raw ->
                val nextIdx = raw.roundToInt().coerceIn(evMin, evMax)
                if (nextIdx != colorAdjustments.exposureEvIndex) {
                  if (nextIdx == 0) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                  } else {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  }
                  onExposureEvChanged(nextIdx)
                }
              },
              onResetZero = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onExposureEvChanged(0)
              },
            )
          }

          ActiveInlineControl.BRIGHTNESS -> SingleValueScrubber(
            title = "Photo Brightness",
            valueText = "%+d%%".format((colorAdjustments.brightness * 100f).roundToInt()),
            value = colorAdjustments.brightness,
            valueRange = -1f..1f,
            steps = 0,
            isZeroNeutral = abs(colorAdjustments.brightness) < 0.01f,
            spectrumTrack = false,
            onValueChange = { next ->
              val snapped = snapNearZero(next, threshold = 0.03f)
              if (snapped == 0f && colorAdjustments.brightness != 0f) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
              }
              onBrightnessChanged(snapped)
            },
            onResetZero = {
              haptics.performHapticFeedback(HapticFeedbackType.LongPress)
              onBrightnessChanged(0f)
            },
          )

          ActiveInlineControl.CONTRAST -> SingleValueScrubber(
            title = "Photo Contrast",
            valueText = "%+d%%".format((colorAdjustments.contrast * 100f).roundToInt()),
            value = colorAdjustments.contrast,
            valueRange = -1f..1f,
            steps = 0,
            isZeroNeutral = abs(colorAdjustments.contrast) < 0.01f,
            spectrumTrack = false,
            onValueChange = { next ->
              val snapped = snapNearZero(next, threshold = 0.03f)
              if (snapped == 0f && colorAdjustments.contrast != 0f) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
              }
              onContrastChanged(snapped)
            },
            onResetZero = {
              haptics.performHapticFeedback(HapticFeedbackType.LongPress)
              onContrastChanged(0f)
            },
          )

          ActiveInlineControl.HUE -> HueToneInlineScrubber(
            colorAdjustments = colorAdjustments,
            onHueChanged = { next ->
              val snapped = snapNearZero(next, threshold = 4f)
              if (snapped == 0f && colorAdjustments.hueDegrees != 0f) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
              }
              onHueChanged(snapped)
            },
            onTonePresetSelected = { preset ->
              haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onTonePresetSelected(preset)
            },
          )

          ActiveInlineControl.NONE -> Unit
        }
      }
    }

    // Compact horizontal pill strip for 1-tap selection
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(7.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      val nativeLabel = hardwareApertures.firstOrNull()?.let { "f/${"%.1f".format(it)}" } ?: "f-Stop"
      val fStopBadge = if (apertureConfig.fStop == FStopPreset.NATIVE) {
        nativeLabel
      } else {
        apertureConfig.fStop.label
      }

      InlineControlPill(
        icon = Icons.Default.Camera,
        label = fStopBadge,
        selected = activeControl == ActiveInlineControl.F_STOP,
        modified = apertureConfig.fStop != FStopPreset.NATIVE,
        onClick = { onSelectControl(ActiveInlineControl.F_STOP) },
      )

      if (hasEvSupport) {
        val evValue = colorAdjustments.exposureEvIndex * evStep
        val evLabel = if (colorAdjustments.exposureEvIndex == 0) {
          "EV"
        } else {
          "%+.1f".format(evValue)
        }
        InlineControlPill(
          icon = Icons.Default.Exposure,
          label = evLabel,
          selected = activeControl == ActiveInlineControl.EXPOSURE_EV,
          modified = colorAdjustments.exposureEvIndex != 0,
          onClick = { onSelectControl(ActiveInlineControl.EXPOSURE_EV) },
        )
      }

      InlineControlPill(
        icon = Icons.Default.Brightness6,
        label = "Bright",
        selected = activeControl == ActiveInlineControl.BRIGHTNESS,
        modified = abs(colorAdjustments.brightness) > 0.01f,
        onClick = { onSelectControl(ActiveInlineControl.BRIGHTNESS) },
      )

      InlineControlPill(
        icon = Icons.Default.Contrast,
        label = "Contrast",
        selected = activeControl == ActiveInlineControl.CONTRAST,
        modified = abs(colorAdjustments.contrast) > 0.01f,
        onClick = { onSelectControl(ActiveInlineControl.CONTRAST) },
      )

      InlineControlPill(
        icon = Icons.Default.Palette,
        label = if (colorAdjustments.activePreset == TonePreset.BW_VALUE) "B&W" else "Hue/Tone",
        selected = activeControl == ActiveInlineControl.HUE,
        modified = abs(colorAdjustments.hueDegrees) > 0.5f || abs(colorAdjustments.saturation) > 0.01f,
        onClick = { onSelectControl(ActiveInlineControl.HUE) },
      )

      if (anyEffectActive) {
        // Hold-to-Compare chip
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (isHoldingCompare) Color(0xFFFFD54F) else Color(0xFF232938))
            .pointerInput(Unit) {
              awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                onCompareHeldChanged(true)
                waitForUpOrCancellation()
                onCompareHeldChanged(false)
              }
            }
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .semantics(mergeDescendants = true) {
              contentDescription = "Press and hold to compare original unadjusted camera preview"
              role = Role.Button
            },
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              imageVector = Icons.Default.Compare,
              contentDescription = null,
              modifier = Modifier.size(15.dp),
              tint = if (isHoldingCompare) Color(0xFF10131A) else Color.White,
            )
            Text(
              text = "Compare",
              style = MaterialTheme.typography.labelSmall,
              color = if (isHoldingCompare) Color(0xFF10131A) else Color.White,
              fontWeight = FontWeight.Medium,
            )
          }
        }

        // Reset all adjustments chip
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0xFF232938))
            .clickable(onClick = onResetAll)
            .padding(horizontal = 9.dp, vertical = 6.dp)
            .semantics(mergeDescendants = true) {
              contentDescription = "Reset all photo adjustments and f-stop"
              role = Role.Button
            },
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              imageVector = Icons.Default.Refresh,
              contentDescription = null,
              modifier = Modifier.size(15.dp),
              tint = Color(0xFFFFD54F),
            )
            Text(
              text = "Reset",
              style = MaterialTheme.typography.labelSmall,
              color = Color(0xFFFFD54F),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun InlineControlPill(
  icon: ImageVector,
  label: String,
  selected: Boolean,
  modified: Boolean,
  onClick: () -> Unit,
) {
  val bg = when {
    selected -> Color(0xFF2E374B)
    else -> Color(0xFF171B24)
  }
  val borderColor = when {
    selected -> Color(0xFFFFD54F)
    modified -> Color(0x88FFD54F)
    else -> Color.White.copy(alpha = 0.14f)
  }

  Row(
    modifier = Modifier
      .clip(RoundedCornerShape(50))
      .background(bg)
      .border(1.dp, borderColor, RoundedCornerShape(50))
      .clickable(onClick = onClick)
      .padding(horizontal = 10.dp, vertical = 6.dp)
      .semantics(mergeDescendants = true) {
        role = Role.Button
      },
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      modifier = Modifier.size(15.dp),
      tint = if (selected || modified) Color(0xFFFFD54F) else Color(0xFFC5CCD6),
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = if (selected) Color.White else Color(0xFFD8DEE8),
      fontWeight = if (selected || modified) FontWeight.SemiBold else FontWeight.Normal,
    )
    if (modified) {
      Box(
        modifier = Modifier
          .size(5.dp)
          .clip(CircleShape)
          .background(Color(0xFFFFD54F)),
      )
    }
  }
}

@Composable
private fun SingleValueScrubber(
  title: String,
  valueText: String,
  value: Float,
  valueRange: ClosedFloatingPointRange<Float>,
  steps: Int,
  isZeroNeutral: Boolean,
  spectrumTrack: Boolean,
  onValueChange: (Float) -> Unit,
  onResetZero: () -> Unit,
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 14.dp, vertical = 8.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        color = Color(0xFFB8C0CC),
      )
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = valueText,
          style = MaterialTheme.typography.labelLarge,
          color = Color(0xFFFFD54F),
          fontWeight = FontWeight.SemiBold,
        )
        if (!isZeroNeutral) {
          Text(
            text = "Zero",
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            modifier = Modifier
              .clip(RoundedCornerShape(8.dp))
              .background(Color(0xFF2B3242))
              .clickable(onClick = onResetZero)
              .padding(horizontal = 7.dp, vertical = 3.dp),
          )
        }
      }
    }

    Box(contentAlignment = Alignment.Center) {
      if (spectrumTrack) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(Brush.horizontalGradient(HUE_SHIFT_SPECTRUM)),
        )
      }
      Slider(
        value = value,
        onValueChange = onValueChange,
        valueRange = valueRange,
        steps = steps,
        colors = if (spectrumTrack) {
          SliderDefaults.colors(
            thumbColor = Color.White,
            activeTrackColor = Color.Transparent,
            inactiveTrackColor = Color.Transparent,
          )
        } else {
          SliderDefaults.colors(
            thumbColor = Color(0xFFFFD54F),
            activeTrackColor = Color(0xFFFFD54F),
            inactiveTrackColor = Color(0xFF333B4D),
          )
        },
      )
    }
  }
}

@Composable
private fun HueToneInlineScrubber(
  colorAdjustments: ImageColorAdjustments,
  onHueChanged: (Float) -> Unit,
  onTonePresetSelected: (TonePreset) -> Unit,
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(bottom = 6.dp),
  ) {
    SingleValueScrubber(
      title = "Photo Hue Shift",
      valueText = "%+d°".format(colorAdjustments.hueDegrees.roundToInt()),
      value = colorAdjustments.hueDegrees,
      valueRange = -180f..180f,
      steps = 0,
      isZeroNeutral = abs(colorAdjustments.hueDegrees) < 0.5f,
      spectrumTrack = true,
      onValueChange = onHueChanged,
      onResetZero = { onHueChanged(0f) },
    )

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState())
        .padding(horizontal = 14.dp),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      TonePreset.entries.forEach { preset ->
        val selected = colorAdjustments.activePreset == preset
        FilterChip(
          selected = selected,
          onClick = { onTonePresetSelected(preset) },
          label = {
            Text(
              text = preset.label,
              style = MaterialTheme.typography.labelSmall,
            )
          },
          colors = FilterChipDefaults.filterChipColors(
            containerColor = Color(0xFF1E2430),
            labelColor = Color(0xFFC5CCD6),
            selectedContainerColor = Color(0xFF323C52),
            selectedLabelColor = Color(0xFFFFD54F),
          ),
        )
      }
    }
  }
}

@Composable
private fun FStopInlineScrubber(
  apertureConfig: ApertureConfig,
  hardwareApertures: List<Float>,
  onFStopSelected: (FStopPreset) -> Unit,
  onFocusZoneScaleChanged: (Float) -> Unit,
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 12.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    val hwNote = hardwareApertures.firstOrNull()?.let { "Lens f/${"%.1f".format(it)}" } ?: "Lens Native"
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "Aperture Depth-of-Field ($hwNote)",
        style = MaterialTheme.typography.labelMedium,
        color = Color(0xFFB8C0CC),
      )
      Text(
        text = apertureConfig.fStop.label,
        style = MaterialTheme.typography.labelLarge,
        color = Color(0xFFFFD54F),
        fontWeight = FontWeight.SemiBold,
      )
    }

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      FStopPreset.entries.forEach { preset ->
        val selected = apertureConfig.fStop == preset
        FilterChip(
          selected = selected,
          onClick = { onFStopSelected(preset) },
          label = { Text(preset.label) },
          colors = FilterChipDefaults.filterChipColors(
            containerColor = Color(0xFF1F2532),
            labelColor = Color(0xFFD0D7E2),
            selectedContainerColor = Color(0xFF364057),
            selectedLabelColor = Color(0xFFFFD54F),
          ),
        )
      }
    }

    if (apertureConfig.fStop.blurStrength > 0.005f) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "Focus Zone",
          style = MaterialTheme.typography.labelSmall,
          color = Color(0xFFA2ACBA),
        )
        Slider(
          value = apertureConfig.focusZoneScale,
          onValueChange = onFocusZoneScaleChanged,
          valueRange = 0.6f..1.8f,
          modifier = Modifier.weight(1f),
          colors = SliderDefaults.colors(
            thumbColor = Color(0xFFFFD54F),
            activeTrackColor = Color(0xFFFFD54F),
            inactiveTrackColor = Color(0xFF333B4D),
          ),
        )
        Spacer(modifier = Modifier.width(2.dp))
        Text(
          text = "${"%.1f".format(apertureConfig.focusZoneScale)}×",
          style = MaterialTheme.typography.labelSmall,
          color = Color.White,
        )
      }
    }
  }
}

private fun snapNearZero(value: Float, threshold: Float): Float =
  if (abs(value) <= threshold) 0f else value
