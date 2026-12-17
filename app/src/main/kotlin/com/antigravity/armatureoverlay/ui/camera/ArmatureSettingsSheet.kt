package com.antigravity.armatureoverlay.ui.camera

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.antigravity.armatureoverlay.domain.ArmatureConfig
import com.antigravity.armatureoverlay.domain.ArmatureVariant
import com.antigravity.armatureoverlay.domain.ColorMatrixMath
import com.antigravity.armatureoverlay.domain.FrameAspectRatio
import com.antigravity.armatureoverlay.domain.OverlayColorPreset
import kotlin.math.roundToInt

private val OVERLAY_RAINBOW_HUES = listOf(
  Color(0xFFFF3B30), // 0° Red
  Color(0xFFFFCC00), // 60° Yellow
  Color(0xFF34C759), // 120° Green
  Color(0xFF00C7BE), // 180° Cyan
  Color(0xFF007AFF), // 240° Blue
  Color(0xFFAF52DE), // 300° Magenta
  Color(0xFFFF3B30), // 360° Red
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArmatureSettingsSheet(
  config: ArmatureConfig,
  onVariantSelected: (ArmatureVariant) -> Unit,
  onAspectRatioSelected: (FrameAspectRatio) -> Unit,
  onColorSelected: (OverlayColorPreset) -> Unit,
  onCustomHueChanged: (Float) -> Unit,
  onCustomBrightnessChanged: (Float) -> Unit,
  onContrastHaloChanged: (Float) -> Unit,
  onOpacityChanged: (Float) -> Unit,
  onStrokeScaleChanged: (Float) -> Unit,
  onShowFocalEyesChanged: (Boolean) -> Unit,
  onShowBorderChanged: (Boolean) -> Unit,
  onDismiss: () -> Unit,
) {
  // Transparent scrim keeps the live camera preview bright and unobstructed while tuning the grid
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    scrimColor = Color.Transparent,
    containerColor = Color(0xF2151921),
    contentColor = Color.White,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .height(420.dp)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp)
        .navigationBarsPadding()
        .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Armature & Overlay Appearance",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
        )
        Box(
          modifier = Modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(Color(config.resolvedArgb))
            .border(1.5.dp, Color.White, CircleShape),
        )
      }

      // 1. Rectangle Proportion (Aspect Ratio)
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = "Rectangle Proportion",
          style = MaterialTheme.typography.labelLarge,
          color = Color(0xFFB8C0CC),
        )
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FrameAspectRatio.entries.forEach { ratio ->
            FilterChip(
              selected = ratio == config.aspectRatio,
              onClick = { onAspectRatioSelected(ratio) },
              label = { Text("${ratio.label} · ${ratio.subtitle}") },
            )
          }
        }
      }

      // 2. Overlay Color Swatches + Custom Hue, Brightness & Contrast Halo
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Overlay Presets & Custom Hue / Brightness / Contrast",
          style = MaterialTheme.typography.labelLarge,
          color = Color(0xFFB8C0CC),
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          OverlayColorPreset.entries.forEach { preset ->
            val selected = !config.useCustomHsl && preset == config.colorPreset
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable { onColorSelected(preset) }
                .padding(4.dp)
                .semantics(mergeDescendants = true) {},
            ) {
              Box(
                modifier = Modifier
                  .size(30.dp)
                  .clip(CircleShape)
                  .background(Color(preset.argb))
                  .border(
                    width = if (selected) 3.dp else 1.dp,
                    color = if (selected) Color.White else Color.White.copy(alpha = 0.35f),
                    shape = CircleShape,
                  ),
              )
              Spacer(modifier = Modifier.height(3.dp))
              Text(
                text = preset.label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) Color.White else Color(0xFFA2ACBA),
              )
            }
          }
        }

        // Overlay Hue (0° - 360° Rainbow Track)
        Column {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "Overlay Hue",
              style = MaterialTheme.typography.labelMedium,
              color = Color(0xFFB8C0CC),
            )
            Text(
              text = "${config.customHueDegrees.roundToInt()}°",
              style = MaterialTheme.typography.labelMedium,
            )
          }
          Box(contentAlignment = Alignment.Center) {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Brush.horizontalGradient(OVERLAY_RAINBOW_HUES)),
            )
            Slider(
              value = config.customHueDegrees,
              onValueChange = onCustomHueChanged,
              valueRange = 0f..360f,
              colors = SliderDefaults.colors(
                thumbColor = Color(config.resolvedArgb),
                activeTrackColor = Color.Transparent,
                inactiveTrackColor = Color.Transparent,
              ),
            )
          }
        }

        // Overlay Brightness / Lightness (Dark Ink -> Pure Hue -> Crisp White)
        val pureHueColor = Color(ColorMatrixMath.hslToArgb(config.customHueDegrees, 0.92f, 0.5f))
        Column {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "Overlay Brightness",
              style = MaterialTheme.typography.labelMedium,
              color = Color(0xFFB8C0CC),
            )
            Text(
              text = "${(config.customBrightness * 100).roundToInt()}%",
              style = MaterialTheme.typography.labelMedium,
            )
          }
          Box(contentAlignment = Alignment.Center) {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(
                  Brush.horizontalGradient(
                    listOf(Color(0xFF1A1A1A), pureHueColor, Color.White),
                  ),
                ),
            )
            Slider(
              value = config.customBrightness,
              onValueChange = onCustomBrightnessChanged,
              valueRange = 0.15f..1.0f,
              colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = Color.Transparent,
                inactiveTrackColor = Color.Transparent,
              ),
            )
          }
        }

        // Overlay Contrast Halo (Edge backdrop contrast against bright skies or shadows)
        Column {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "Overlay Contrast Halo",
              style = MaterialTheme.typography.labelMedium,
              color = Color(0xFFB8C0CC),
            )
            Text(
              text = "${(config.contrastHalo * 100).roundToInt()}%",
              style = MaterialTheme.typography.labelMedium,
            )
          }
          Slider(
            value = config.contrastHalo,
            onValueChange = onContrastHaloChanged,
            valueRange = 0f..1f,
          )
        }
      }

      // 3. Opacity & Line Weight Sliders
      Column {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = "Line Opacity",
            style = MaterialTheme.typography.labelMedium,
            color = Color(0xFFB8C0CC),
          )
          Text(
            text = "${(config.opacity * 100).roundToInt()}%",
            style = MaterialTheme.typography.labelMedium,
          )
        }
        Slider(
          value = config.opacity,
          onValueChange = onOpacityChanged,
          valueRange = 0.2f..1.0f,
        )
      }

      Column {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = "Stroke Thickness",
            style = MaterialTheme.typography.labelMedium,
            color = Color(0xFFB8C0CC),
          )
          Text(
            text = "${"%.1f".format(config.strokeScale)}×",
            style = MaterialTheme.typography.labelMedium,
          )
        }
        Slider(
          value = config.strokeScale,
          onValueChange = onStrokeScaleChanged,
          valueRange = 0.5f..2.2f,
        )
      }

      // 4. Armature Geometry Variant
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Armature Construction",
          style = MaterialTheme.typography.labelLarge,
          color = Color(0xFFB8C0CC),
        )
        ArmatureVariant.entries.forEach { variant ->
          val selected = variant == config.variant
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .background(if (selected) Color(0xFF252B38) else Color(0xFF1D212B))
              .clickable { onVariantSelected(variant) }
              .padding(horizontal = 12.dp, vertical = 10.dp)
              .semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
          ) {
            RadioButton(
              selected = selected,
              onClick = null,
            )
            Column(
              modifier = Modifier
                .weight(1f)
                .padding(start = 10.dp),
            ) {
              Text(
                text = variant.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
              )
              Text(
                text = variant.description,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFA2ACBA),
              )
            }
          }
        }
      }

      // 5. Focal Eyes & Framing Border switches
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clickable { onShowFocalEyesChanged(!config.showFocalEyes) }
          .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Highlight Harmonic \"Eyes\"",
            style = MaterialTheme.typography.bodyMedium,
          )
          Text(
            text = "Mark primary diagonal & reciprocal focal intersections",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFA2ACBA),
          )
        }
        Switch(
          checked = config.showFocalEyes,
          onCheckedChange = null,
        )
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clickable { onShowBorderChanged(!config.showBorder) }
          .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Outer Rectangle Border",
            style = MaterialTheme.typography.bodyMedium,
          )
          Text(
            text = "Draw crisp perimeter border around the active frame",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFA2ACBA),
          )
        }
        Switch(
          checked = config.showBorder,
          onCheckedChange = null,
        )
      }
    }
  }
}
