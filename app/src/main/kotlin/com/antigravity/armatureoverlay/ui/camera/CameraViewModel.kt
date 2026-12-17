package com.antigravity.armatureoverlay.ui.camera

import android.content.Context
import android.content.IntentSender
import android.net.Uri
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.antigravity.armatureoverlay.capture.ArmatureGalleryRepository
import com.antigravity.armatureoverlay.capture.DualCaptureResult
import com.antigravity.armatureoverlay.capture.DualPhotoCaptureSaver
import com.antigravity.armatureoverlay.domain.ActiveInlineControl
import com.antigravity.armatureoverlay.domain.ApertureConfig
import com.antigravity.armatureoverlay.domain.ArmatureConfig
import com.antigravity.armatureoverlay.domain.ArmatureVariant
import com.antigravity.armatureoverlay.domain.FStopPreset
import com.antigravity.armatureoverlay.domain.FocusPointState
import com.antigravity.armatureoverlay.domain.FrameAspectRatio
import com.antigravity.armatureoverlay.domain.ImageColorAdjustments
import com.antigravity.armatureoverlay.domain.OverlayColorPreset
import com.antigravity.armatureoverlay.domain.TonePreset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CameraUiState(
  val armatureConfig: ArmatureConfig = ArmatureConfig(),
  val colorAdjustments: ImageColorAdjustments = ImageColorAdjustments(),
  val apertureConfig: ApertureConfig = ApertureConfig(),
  val focusState: FocusPointState = FocusPointState(),
  val activeInlineControl: ActiveInlineControl = ActiveInlineControl.NONE,
  val isHoldingCompare: Boolean = false,
  val hardwareApertures: List<Float> = emptyList(),
  val evRangeMin: Int = 0,
  val evRangeMax: Int = 0,
  val evStep: Float = 0f,
  val lensFacing: Int = CameraSelector.LENS_FACING_BACK,
  val flashMode: Int = ImageCapture.FLASH_MODE_OFF,
  val isCapturing: Boolean = false,
  val captureCount: Int = 0,
  val lastCapture: DualCaptureResult? = null,
  val galleryCaptures: List<DualCaptureResult> = emptyList(),
  val gallerySelectedIndex: Int = 0,
  val statusMessage: String? = null,
  val showSettingsSheet: Boolean = false,
  val showDualPreviewDialog: Boolean = false,
)

class CameraViewModel : ViewModel() {

  private val _uiState = MutableStateFlow(CameraUiState())
  val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()

  // --- Armature Overlay Geometry & Color (Hue, Brightness, Contrast Halo) ---

  fun setVariant(variant: ArmatureVariant) {
    _uiState.update { it.copy(armatureConfig = it.armatureConfig.copy(variant = variant)) }
  }

  fun setAspectRatio(aspectRatio: FrameAspectRatio) {
    _uiState.update { it.copy(armatureConfig = it.armatureConfig.copy(aspectRatio = aspectRatio)) }
  }

  fun setColorPreset(colorPreset: OverlayColorPreset) {
    _uiState.update {
      it.copy(
        armatureConfig = it.armatureConfig.copy(
          colorPreset = colorPreset,
          useCustomHsl = false,
          customHueDegrees = colorPreset.defaultHueDegrees,
          customBrightness = colorPreset.defaultBrightness,
        ),
      )
    }
  }

  fun setOverlayCustomHue(hueDegrees: Float) {
    _uiState.update {
      it.copy(
        armatureConfig = it.armatureConfig.copy(
          useCustomHsl = true,
          customHueDegrees = hueDegrees.coerceIn(0f, 360f),
        ),
      )
    }
  }

  fun setOverlayCustomBrightness(brightness: Float) {
    _uiState.update {
      it.copy(
        armatureConfig = it.armatureConfig.copy(
          useCustomHsl = true,
          customBrightness = brightness.coerceIn(0.15f, 1.0f),
        ),
      )
    }
  }

  fun setOverlayContrastHalo(halo: Float) {
    _uiState.update {
      it.copy(
        armatureConfig = it.armatureConfig.copy(
          contrastHalo = halo.coerceIn(0f, 1.0f),
        ),
      )
    }
  }

  fun setOpacity(opacity: Float) {
    _uiState.update {
      it.copy(armatureConfig = it.armatureConfig.copy(opacity = opacity.coerceIn(0.15f, 1.0f)))
    }
  }

  fun setStrokeScale(strokeScale: Float) {
    _uiState.update {
      it.copy(armatureConfig = it.armatureConfig.copy(strokeScale = strokeScale.coerceIn(0.5f, 2.5f)))
    }
  }

  fun setShowFocalEyes(show: Boolean) {
    _uiState.update { it.copy(armatureConfig = it.armatureConfig.copy(showFocalEyes = show)) }
  }

  fun setShowBorder(show: Boolean) {
    _uiState.update { it.copy(armatureConfig = it.armatureConfig.copy(showBorder = show)) }
  }

  fun togglePreviewOverlayVisible() {
    _uiState.update { state ->
      val next = !state.armatureConfig.previewVisible
      state.copy(
        armatureConfig = state.armatureConfig.copy(previewVisible = next),
        statusMessage = if (next) {
          "Preview armature visible"
        } else {
          "Preview hidden (shutter still saves clean + armature pair)"
        },
      )
    }
  }

  // --- Camera Photo Brightness, Contrast, Hue & Hardware EV ---

  fun toggleInlineControl(control: ActiveInlineControl) {
    _uiState.update { state ->
      val next = if (state.activeInlineControl == control) ActiveInlineControl.NONE else control
      state.copy(activeInlineControl = next)
    }
  }

  fun setHoldingCompare(holding: Boolean) {
    _uiState.update { it.copy(isHoldingCompare = holding) }
  }

  fun onCameraCapabilitiesUpdated(
    evMin: Int,
    evMax: Int,
    evStep: Float,
    apertures: List<Float>,
  ) {
    _uiState.update { state ->
      val clampedEv = state.colorAdjustments.exposureEvIndex.coerceIn(evMin, evMax)
      state.copy(
        evRangeMin = evMin,
        evRangeMax = evMax,
        evStep = evStep,
        hardwareApertures = apertures,
        colorAdjustments = state.colorAdjustments.copy(exposureEvIndex = clampedEv),
      )
    }
  }

  fun setExposureEvIndex(evIndex: Int) {
    _uiState.update { state ->
      val clamped = evIndex.coerceIn(state.evRangeMin, state.evRangeMax)
      state.copy(
        colorAdjustments = state.colorAdjustments.copy(exposureEvIndex = clamped),
      )
    }
  }

  fun setPhotoBrightness(value: Float) {
    _uiState.update { state ->
      state.copy(
        colorAdjustments = state.colorAdjustments.copy(
          brightness = value.coerceIn(-1f, 1f),
          activePreset = null,
        ),
      )
    }
  }

  fun setPhotoContrast(value: Float) {
    _uiState.update { state ->
      state.copy(
        colorAdjustments = state.colorAdjustments.copy(
          contrast = value.coerceIn(-1f, 1f),
          activePreset = null,
        ),
      )
    }
  }

  fun setPhotoHue(degrees: Float) {
    _uiState.update { state ->
      state.copy(
        colorAdjustments = state.colorAdjustments.copy(
          hueDegrees = degrees.coerceIn(-180f, 180f),
          activePreset = null,
        ),
      )
    }
  }

  fun applyTonePreset(preset: TonePreset) {
    _uiState.update { state ->
      state.copy(
        colorAdjustments = state.colorAdjustments.copy(
          brightness = preset.brightness,
          contrast = preset.contrast,
          hueDegrees = preset.hueDegrees,
          saturation = preset.saturation,
          activePreset = preset,
        ),
      )
    }
  }

  fun resetAllPhotoEffects() {
    _uiState.update { state ->
      state.copy(
        colorAdjustments = ImageColorAdjustments(),
        apertureConfig = ApertureConfig(),
        statusMessage = "Reset photo adjustments & f-stop to Native",
      )
    }
  }

  // --- f-Stop Optical Depth-of-Field Controls ---

  fun setFStopPreset(preset: FStopPreset) {
    _uiState.update { state ->
      state.copy(
        apertureConfig = state.apertureConfig.copy(fStop = preset),
      )
    }
  }

  fun setFocusZoneScale(scale: Float) {
    _uiState.update { state ->
      state.copy(
        apertureConfig = state.apertureConfig.copy(focusZoneScale = scale.coerceIn(0.6f, 1.8f)),
      )
    }
  }

  // --- Focus Point & AF/AE Focus Lock ---

  fun updateFocusSelection(
    normX: Float,
    normY: Float,
    locked: Boolean,
  ) {
    _uiState.update { state ->
      state.copy(
        focusState = FocusPointState(
          normX = normX.coerceIn(0f, 1f),
          normY = normY.coerceIn(0f, 1f),
          isLocked = locked,
          showReticle = true,
        ),
        statusMessage = if (locked) "AF/AE Focus Locked" else null,
      )
    }
  }

  fun setFocusLocked(locked: Boolean) {
    _uiState.update { state ->
      state.copy(
        focusState = state.focusState.copy(
          isLocked = locked,
          showReticle = locked || state.focusState.showReticle,
        ),
        statusMessage = if (locked) "AF/AE Focus Locked" else "Continuous Autofocus resumed",
      )
    }
  }

  fun dismissReticleIfUnlocked() {
    _uiState.update { state ->
      if (state.focusState.isLocked) {
        state
      } else {
        state.copy(focusState = state.focusState.copy(showReticle = false))
      }
    }
  }

  // --- Lens, Flash, Sheets & Capture ---

  fun toggleLensFacing() {
    _uiState.update { state ->
      val nextLens = if (state.lensFacing == CameraSelector.LENS_FACING_BACK) {
        CameraSelector.LENS_FACING_FRONT
      } else {
        CameraSelector.LENS_FACING_BACK
      }
      state.copy(
        lensFacing = nextLens,
        focusState = FocusPointState(),
      )
    }
  }

  fun cycleFlashMode() {
    _uiState.update { state ->
      val nextFlash = when (state.flashMode) {
        ImageCapture.FLASH_MODE_OFF -> ImageCapture.FLASH_MODE_AUTO
        ImageCapture.FLASH_MODE_AUTO -> ImageCapture.FLASH_MODE_ON
        else -> ImageCapture.FLASH_MODE_OFF
      }
      state.copy(flashMode = nextFlash)
    }
  }

  fun setShowSettingsSheet(show: Boolean) {
    _uiState.update { it.copy(showSettingsSheet = show) }
  }

  fun setShowDualPreviewDialog(show: Boolean) {
    _uiState.update { it.copy(showDualPreviewDialog = show) }
  }

  fun refreshGallery(context: Context) {
    viewModelScope.launch {
      val captures = ArmatureGalleryRepository.queryCapturedPhotoPairs(context)
      _uiState.update { state ->
        val latest = state.lastCapture ?: captures.firstOrNull()
        state.copy(
          galleryCaptures = captures,
          lastCapture = latest,
        )
      }
    }
  }

  fun openGallery(index: Int = 0) {
    _uiState.update { state ->
      val count = state.galleryCaptures.size
      state.copy(
        gallerySelectedIndex = if (count > 0) index.coerceIn(0, count - 1) else 0,
        showDualPreviewDialog = true,
      )
    }
  }

  fun clearStatusMessage() {
    _uiState.update { it.copy(statusMessage = null) }
  }

  fun deletePhotos(
    context: Context,
    uris: List<Uri>,
    onNeedPermission: ((IntentSender) -> Unit)? = null,
    onCompleted: ((Int) -> Unit)? = null,
  ) {
    if (uris.isEmpty()) return
    viewModelScope.launch {
      val result = ArmatureGalleryRepository.deletePhotos(context, uris)
      if (result.intentSender != null) {
        onNeedPermission?.invoke(result.intentSender)
      } else {
        val count = result.deletedCount
        val msg = if (count > 0) {
          "Deleted $count photo${if (count > 1) "s" else ""}"
        } else {
          "No photos were deleted"
        }
        val captures = ArmatureGalleryRepository.queryCapturedPhotoPairs(context)
        _uiState.update { state ->
          state.copy(
            galleryCaptures = captures,
            lastCapture = captures.firstOrNull(),
            statusMessage = msg,
            showDualPreviewDialog = captures.isNotEmpty(),
          )
        }
        onCompleted?.invoke(count)
      }
    }
  }

  fun captureDualPhoto(
    context: Context,
    imageCapture: ImageCapture,
  ) {
    val snapshot = _uiState.value
    if (snapshot.isCapturing) return

    _uiState.update { it.copy(isCapturing = true, statusMessage = null) }

    viewModelScope.launch {
      runCatching {
        DualPhotoCaptureSaver.captureDualPhotos(
          context = context.applicationContext,
          imageCapture = imageCapture,
          lensFacing = snapshot.lensFacing,
          config = snapshot.armatureConfig,
          colorAdjustments = snapshot.colorAdjustments,
          apertureConfig = snapshot.apertureConfig,
          focusPoint = snapshot.focusState,
        )
      }.onSuccess { result ->
        _uiState.update { state ->
          val updatedList = listOf(result) + state.galleryCaptures.filterNot { it.overlayUri == result.overlayUri }
          state.copy(
            isCapturing = false,
            captureCount = state.captureCount + 1,
            lastCapture = result,
            galleryCaptures = updatedList,
            gallerySelectedIndex = 0,
            statusMessage = "Saved 2 photos (clean + armature) to Pictures/ArmatureOverlay",
          )
        }
        refreshGallery(context)
      }.onFailure { error ->
        _uiState.update { state ->
          state.copy(
            isCapturing = false,
            statusMessage = "Capture failed: ${error.localizedMessage ?: "Unknown error"}",
          )
        }
      }
    }
  }
}
