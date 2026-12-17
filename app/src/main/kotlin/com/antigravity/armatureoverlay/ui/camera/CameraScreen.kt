package com.antigravity.armatureoverlay.ui.camera

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.ColorMatrixColorFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CaptureRequest
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.OrientationEventListener
import android.view.Surface
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.camera2.interop.applyCamera2Interop
import androidx.camera.camera2.interop.cameraCharacteristics
import androidx.camera.compose.CameraXViewfinder
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceOrientedMeteringPointFactory
import androidx.camera.core.SurfaceRequest
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.viewfinder.compose.MutableCoordinateTransformer
import androidx.camera.viewfinder.core.ImplementationMode
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.FlashAuto
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.GridOff
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asComposeColorFilter
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.concurrent.futures.await
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.antigravity.armatureoverlay.domain.ArmatureVariant
import com.antigravity.armatureoverlay.domain.ColorMatrixMath
import com.antigravity.armatureoverlay.rendering.ArmatureRenderer.drawArmatureOverlay
import com.antigravity.armatureoverlay.rendering.FStopBokehEngine
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun CameraScreen(
  viewModel: CameraViewModel = viewModel(),
) {
  val context = LocalContext.current
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()

  val requiredPermissions = remember {
    buildList {
      add(Manifest.permission.CAMERA)
      if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
        add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
      }
    }
  }

  var permissionsGranted by remember {
    mutableStateOf(
      requiredPermissions.all { perm ->
        ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
      },
    )
  }

  val permissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestMultiplePermissions(),
  ) { result ->
    permissionsGranted = requiredPermissions.all { perm ->
      result[perm] == true ||
        ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
    }
  }

  LaunchedEffect(Unit) {
    if (!permissionsGranted) {
      permissionLauncher.launch(requiredPermissions.toTypedArray())
    }
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Color(0xFF0A0C10)),
  ) {
    if (!permissionsGranted) {
      PermissionRequiredContent(
        onRequestPermission = { permissionLauncher.launch(requiredPermissions.toTypedArray()) },
        onOpenAppSettings = {
          val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null),
          )
          context.startActivity(intent)
        },
      )
    } else {
      ActiveCameraContent(
        uiState = uiState,
        viewModel = viewModel,
      )
    }
  }
}

@Composable
private fun PermissionRequiredContent(
  onRequestPermission: () -> Unit,
  onOpenAppSettings: () -> Unit,
) {
  Column(
    modifier = Modifier
      .fillMaxSize()
      .safeDrawingPadding()
      .padding(32.dp),
    verticalArrangement = Arrangement.Center,
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Text(
      text = "Armature Overlay Camera",
      style = MaterialTheme.typography.headlineSmall,
      color = Color.White,
      fontWeight = FontWeight.Bold,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(12.dp))
    Text(
      text = "Camera access is needed to preview the Armature of the Rectangle live and save dual copies (one with the armature overlay and one clean copy).",
      style = MaterialTheme.typography.bodyMedium,
      color = Color(0xFFB8C0CC),
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(24.dp))
    Button(onClick = onRequestPermission) {
      Text("Grant Camera Permission")
    }
    Spacer(modifier = Modifier.height(12.dp))
    OutlinedButton(onClick = onOpenAppSettings) {
      Text("Open App Settings")
    }
  }
}

@OptIn(ExperimentalCamera2Interop::class)
@Composable
private fun ActiveCameraContent(
  uiState: CameraUiState,
  viewModel: CameraViewModel,
) {
  val context = LocalContext.current
  val view = LocalView.current
  val density = LocalDensity.current
  val haptics = LocalHapticFeedback.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val coroutineScope = rememberCoroutineScope()

  var surfaceRequest by remember { mutableStateOf<SurfaceRequest?>(null) }
  var activeCamera by remember { mutableStateOf<Camera?>(null) }
  var hasFrontCamera by remember { mutableStateOf(false) }
  var zoomRatio by remember { mutableFloatStateOf(1f) }
  val shutterFlashAlpha = remember { Animatable(0f) }

  val previewUseCase = remember {
    Preview.Builder().build().apply {
      setSurfaceProvider { request -> surfaceRequest = request }
    }
  }

  val imageCaptureUseCase = remember {
    ImageCapture.Builder()
      .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
      .build()
  }

  val coordinateTransformer = remember { MutableCoordinateTransformer() }

  // Helper to trigger hardware Focus & Metering (either auto-canceling tap AF or locked AF/AE)
  fun triggerCameraFocus(
    framePxWidth: Float,
    framePxHeight: Float,
    normX: Float,
    normY: Float,
    lockFocus: Boolean,
  ) {
    val req = surfaceRequest ?: return
    val cam = activeCamera ?: return
    val tapOffset = Offset(normX * framePxWidth, normY * framePxHeight)
    val surfaceCoords = with(coordinateTransformer) { tapOffset.transform() }
    val factory = SurfaceOrientedMeteringPointFactory(
      req.resolution.width.toFloat(),
      req.resolution.height.toFloat(),
    )
    val point = factory.createPoint(surfaceCoords.x, surfaceCoords.y)
    val builder = FocusMeteringAction.Builder(
      point,
      FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE,
    )
    if (lockFocus) {
      builder.disableAutoCancel()
    }
    cam.cameraControl.startFocusAndMetering(builder.build())
  }

  // Keep flash mode synchronized
  LaunchedEffect(uiState.flashMode) {
    imageCaptureUseCase.flashMode = uiState.flashMode
  }

  // Keep hardware Exposure Compensation (EV) synchronized
  LaunchedEffect(activeCamera, uiState.colorAdjustments.exposureEvIndex, uiState.isHoldingCompare) {
    val cam = activeCamera ?: return@LaunchedEffect
    val exposureState = cam.cameraInfo.exposureState
    if (exposureState.isExposureCompensationSupported) {
      val targetEv = if (uiState.isHoldingCompare) 0 else uiState.colorAdjustments.exposureEvIndex
      val clamped = targetEv.coerceIn(
        exposureState.exposureCompensationRange.lower,
        exposureState.exposureCompensationRange.upper,
      )
      cam.cameraControl.setExposureCompensationIndex(clamped)
    }
  }

  // If the device supports physical variable apertures via Camera2Interop, drive LENS_APERTURE too
  LaunchedEffect(activeCamera, uiState.apertureConfig.fStop, uiState.hardwareApertures) {
    val cam = activeCamera ?: return@LaunchedEffect
    if (uiState.hardwareApertures.size > 1) {
      val desiredF = uiState.apertureConfig.fStop.fNumber
      if (desiredF == null) {
        cam.cameraControl.applyCamera2Interop {
          clearCaptureRequestOption(CaptureRequest.LENS_APERTURE)
        }
      } else {
        val nearestHwAperture = uiState.hardwareApertures.minByOrNull { abs(it - desiredF) }
        if (nearestHwAperture != null) {
          cam.cameraControl.applyCamera2Interop {
            setCaptureRequestOption(CaptureRequest.LENS_APERTURE, nearestHwAperture)
          }
        }
      }
    }
  }

  // Track physical device orientation for accurate JPEG EXIF orientation
  var deviceRotation by remember {
    mutableIntStateOf(view.display?.rotation ?: Surface.ROTATION_0)
  }
  DisposableEffect(context) {
    val listener = object : OrientationEventListener(context) {
      override fun onOrientationChanged(orientation: Int) {
        if (orientation == ORIENTATION_UNKNOWN) return
        val newRotation = when (orientation) {
          in 45..134 -> Surface.ROTATION_270
          in 135..224 -> Surface.ROTATION_180
          in 225..314 -> Surface.ROTATION_90
          else -> Surface.ROTATION_0
        }
        if (newRotation != deviceRotation) {
          deviceRotation = newRotation
          imageCaptureUseCase.targetRotation = newRotation
        }
      }
    }
    listener.enable()
    onDispose { listener.disable() }
  }

  // Bind CameraX lifecycle and inspect hardware EV & Aperture capabilities
  LaunchedEffect(lifecycleOwner, uiState.lensFacing) {
    val cameraProvider = ProcessCameraProvider.getInstance(context).await()
    hasFrontCamera = runCatching {
      cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
    }.getOrDefault(false)

    val selector = CameraSelector.Builder()
      .requireLensFacing(uiState.lensFacing)
      .build()

    val displayRotation = view.display?.rotation ?: Surface.ROTATION_0
    previewUseCase.targetRotation = displayRotation
    imageCaptureUseCase.targetRotation = deviceRotation

    cameraProvider.unbindAll()
    runCatching {
      cameraProvider.bindToLifecycle(
        lifecycleOwner,
        selector,
        previewUseCase,
        imageCaptureUseCase,
      )
    }.onSuccess { camera ->
      activeCamera = camera
      zoomRatio = camera.cameraInfo.zoomState.value?.zoomRatio ?: 1f

      val exposure = camera.cameraInfo.exposureState
      val evMin = if (exposure.isExposureCompensationSupported) exposure.exposureCompensationRange.lower else 0
      val evMax = if (exposure.isExposureCompensationSupported) exposure.exposureCompensationRange.upper else 0
      val evStep = if (exposure.isExposureCompensationSupported) exposure.exposureCompensationStep.toFloat() else 0f

      val apertures = runCatching {
        camera.cameraInfo.cameraCharacteristics
          .get(CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES)
          ?.toList()
          .orEmpty()
      }.getOrDefault(emptyList())

      viewModel.onCameraCapabilitiesUpdated(
        evMin = evMin,
        evMax = evMax,
        evStep = evStep,
        apertures = apertures,
      )
    }
  }

  // Auto-dismiss transient toast banner
  LaunchedEffect(uiState.statusMessage) {
    if (uiState.statusMessage != null) {
      delay(2800)
      viewModel.clearStatusMessage()
    }
  }

  // Auto-fade focus reticle after 2.6s ONLY when unlocked (stays pinned while Focus Lock is active!)
  LaunchedEffect(uiState.focusState.normX, uiState.focusState.normY, uiState.focusState.isLocked, uiState.focusState.showReticle) {
    if (uiState.focusState.showReticle && !uiState.focusState.isLocked) {
      delay(2600)
      viewModel.dismissReticleIfUnlocked()
    }
  }

  // Load existing photos from Pictures/ArmatureOverlay on startup
  LaunchedEffect(Unit) {
    viewModel.refreshGallery(context)
  }

  val activeThumbUri = uiState.lastCapture?.overlayUri ?: uiState.galleryCaptures.firstOrNull()?.overlayUri
  val lastOverlayThumb = rememberThumbnailBitmap(activeThumbUri, maxDimension = 256)

  Column(
    modifier = Modifier
      .fillMaxSize()
      .safeDrawingPadding(),
  ) {
    // 1. Top Camera Control Bar (Flash, Active Spec Pill, Focus Lock Button, Grid Toggle, Lens Switch)
    TopCameraBar(
      uiState = uiState,
      hasFrontCamera = hasFrontCamera,
      zoomRatio = zoomRatio,
      onCycleFlash = viewModel::cycleFlashMode,
      onOpenSettings = { viewModel.setShowSettingsSheet(true) },
      onToggleFocusLock = {
        val cam = activeCamera
        val nextLock = !uiState.focusState.isLocked
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        viewModel.setFocusLocked(nextLock)
        if (nextLock) {
          val req = surfaceRequest
          if (req != null && cam != null) {
            // Lock at current normalized focus coordinate (defaults to frame center 0.5, 0.5)
            val factory = SurfaceOrientedMeteringPointFactory(1f, 1f)
            val pt = factory.createPoint(uiState.focusState.normX, uiState.focusState.normY)
            val action = FocusMeteringAction.Builder(
              pt,
              FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE,
            ).disableAutoCancel().build()
            cam.cameraControl.startFocusAndMetering(action)
          }
        } else {
          cam?.cameraControl?.cancelFocusAndMetering()
        }
      },
      onTogglePreviewOverlay = viewModel::togglePreviewOverlayVisible,
      onSwitchLens = viewModel::toggleLensFacing,
    )

    // 2. Center Framed Viewfinder + Live Color/Bokeh Effect + Armature of the Rectangle Overlay
    BoxWithConstraints(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .padding(horizontal = 8.dp, vertical = 2.dp),
      contentAlignment = Alignment.Center,
    ) {
      val containerW = maxWidth
      val containerH = maxHeight
      val isWindowLandscape = containerW >= containerH
      val frameRatio = uiState.armatureConfig.aspectRatio.widthToHeight(isWindowLandscape)

      val containerRatio =
        if (containerH.value > 0f) containerW.value / containerH.value else 1f
      val frameWidth = if (containerRatio > frameRatio) containerH * frameRatio else containerW
      val frameHeight = if (containerRatio > frameRatio) containerH else containerW / frameRatio

      val frameWidthPx = with(density) { frameWidth.toPx() }.coerceAtLeast(1f)
      val frameHeightPx = with(density) { frameHeight.toPx() }.coerceAtLeast(1f)

      // Prepare live GPU ColorFilter & Android 13+ AGSL f-stop Bokeh RenderEffect
      val activeAdjustments = if (uiState.isHoldingCompare) null else uiState.colorAdjustments
      val composeColorFilter = remember(activeAdjustments) {
        if (activeAdjustments != null && activeAdjustments.hasMatrixAdjustments) {
          val matrix = ColorMatrixMath.buildColorMatrix(activeAdjustments)
          ColorMatrixColorFilter(matrix).asComposeColorFilter()
        } else {
          null
        }
      }
      val liveBokehEffect = remember(
        frameWidthPx,
        frameHeightPx,
        uiState.apertureConfig,
        uiState.focusState.normX,
        uiState.focusState.normY,
        activeAdjustments,
        uiState.isHoldingCompare,
      ) {
        if (uiState.isHoldingCompare) {
          null
        } else {
          FStopBokehEngine.createLiveBokehRenderEffect(
            widthPx = frameWidthPx,
            heightPx = frameHeightPx,
            apertureConfig = uiState.apertureConfig,
            focusNormX = uiState.focusState.normX,
            focusNormY = uiState.focusState.normY,
            colorAdjustments = activeAdjustments,
          )
        }
      }

      Box(
        modifier = Modifier
          .width(frameWidth)
          .height(frameHeight)
          .clipToBounds()
          .background(Color.Black)
          .pointerInput(surfaceRequest, activeCamera, frameWidthPx, frameHeightPx) {
            detectTapGestures(
              onTap = { tapOffset ->
                val normX = (tapOffset.x / frameWidthPx).coerceIn(0f, 1f)
                val normY = (tapOffset.y / frameHeightPx).coerceIn(0f, 1f)
                // Keep lock if user already engaged Focus Lock; otherwise standard tap-to-focus
                val keepLock = uiState.focusState.isLocked
                viewModel.updateFocusSelection(normX, normY, locked = keepLock)
                triggerCameraFocus(frameWidthPx, frameHeightPx, normX, normY, lockFocus = keepLock)
              },
              onLongPress = { pressOffset ->
                // Long-press anywhere on viewfinder engages hardware AF/AE Focus Lock!
                val normX = (pressOffset.x / frameWidthPx).coerceIn(0f, 1f)
                val normY = (pressOffset.y / frameHeightPx).coerceIn(0f, 1f)
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                viewModel.updateFocusSelection(normX, normY, locked = true)
                triggerCameraFocus(frameWidthPx, frameHeightPx, normX, normY, lockFocus = true)
              },
            )
          }
          .pointerInput(activeCamera) {
            detectTransformGestures { _, _, zoomChange, _ ->
              val cam = activeCamera ?: return@detectTransformGestures
              val zoomState = cam.cameraInfo.zoomState.value ?: return@detectTransformGestures
              val updated = (zoomRatio * zoomChange).coerceIn(
                zoomState.minZoomRatio,
                zoomState.maxZoomRatio,
              )
              zoomRatio = updated
              cam.cameraControl.setZoomRatio(updated)
            }
          },
      ) {
        // Embedded GPU texture mode allows live ColorFilter & AGSL f-stop Bokeh RenderEffect!
        surfaceRequest?.let { request ->
          CameraXViewfinder(
            surfaceRequest = request,
            implementationMode = ImplementationMode.EMBEDDED,
            coordinateTransformer = coordinateTransformer,
            contentScale = ContentScale.Crop,
            modifier = Modifier
              .fillMaxSize()
              .graphicsLayer {
                if (liveBokehEffect != null) {
                  compositingStrategy = CompositingStrategy.Offscreen
                  renderEffect = liveBokehEffect
                } else if (composeColorFilter != null) {
                  compositingStrategy = CompositingStrategy.Offscreen
                  colorFilter = composeColorFilter
                }
              },
          )
        }

        // Live Armature of the Rectangle Canvas Overlay (stays razor-sharp above bokeh & photo grade)
        if (uiState.armatureConfig.previewVisible) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            drawArmatureOverlay(uiState.armatureConfig)
          }
        }

        // Subtle dashed focal-plane boundary guide when f-stop shallow DoF + reticle are active
        if (uiState.apertureConfig.fStop.blurStrength > 0.005f && uiState.focusState.showReticle) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            val minDim = min(size.width, size.height)
            val clearR =
              minDim * uiState.apertureConfig.fStop.clearZoneRatio * uiState.apertureConfig.focusZoneScale
            drawCircle(
              color = Color(0x88FFD54F),
              radius = clearR,
              center = Offset(
                uiState.focusState.normX * size.width,
                uiState.focusState.normY * size.height,
              ),
              style = Stroke(
                width = 1.2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f),
              ),
            )
          }
        }

        // Focus Reticle + Quick Lock Chip
        if (uiState.focusState.showReticle) {
          FocusReticleOverlay(
            focusNormX = uiState.focusState.normX,
            focusNormY = uiState.focusState.normY,
            isLocked = uiState.focusState.isLocked,
            frameWidthPx = frameWidthPx,
            frameHeightPx = frameHeightPx,
            onToggleLockAtCurrentPoint = {
              val nextLock = !uiState.focusState.isLocked
              haptics.performHapticFeedback(HapticFeedbackType.LongPress)
              viewModel.setFocusLocked(nextLock)
              if (nextLock) {
                triggerCameraFocus(
                  frameWidthPx,
                  frameHeightPx,
                  uiState.focusState.normX,
                  uiState.focusState.normY,
                  lockFocus = true,
                )
              } else {
                activeCamera?.cameraControl?.cancelFocusAndMetering()
              }
            },
          )
        }

        // Pinned top-center AF/AE LOCK badge when focus is locked
        if (uiState.focusState.isLocked) {
          Surface(
            shape = RoundedCornerShape(50),
            color = Color(0xE6FFD54F),
            contentColor = Color(0xFF10131A),
            modifier = Modifier
              .align(Alignment.TopCenter)
              .padding(top = 10.dp)
              .clip(RoundedCornerShape(50))
              .clickable {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                viewModel.setFocusLocked(false)
                activeCamera?.cameraControl?.cancelFocusAndMetering()
              },
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
              Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
              )
              Text(
                text = "AF/AE LOCKED · Tap to unlock",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
              )
            }
          }
        }

        // Brief white shutter flash feedback
        if (shutterFlashAlpha.value > 0.01f) {
          Box(
            modifier = Modifier
              .fillMaxSize()
              .background(Color.White.copy(alpha = shutterFlashAlpha.value)),
          )
        }
      }

      // Floating status toast inside viewfinder bottom
      androidx.compose.animation.AnimatedVisibility(
        visible = uiState.statusMessage != null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .padding(bottom = 10.dp, start = 16.dp, end = 16.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = Color(0xDD181C24),
          contentColor = Color.White,
        ) {
          Text(
            text = uiState.statusMessage.orEmpty(),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            textAlign = TextAlign.Center,
          )
        }
      }
    }

    // 3. Inline Photo Brightness / Contrast / Hue / EV / f-Stop Scrubber Strip
    InlineCameraControlsBar(
      activeControl = uiState.activeInlineControl,
      colorAdjustments = uiState.colorAdjustments,
      apertureConfig = uiState.apertureConfig,
      hardwareApertures = uiState.hardwareApertures,
      evMin = uiState.evRangeMin,
      evMax = uiState.evRangeMax,
      evStep = uiState.evStep,
      isHoldingCompare = uiState.isHoldingCompare,
      onSelectControl = viewModel::toggleInlineControl,
      onExposureEvChanged = viewModel::setExposureEvIndex,
      onBrightnessChanged = viewModel::setPhotoBrightness,
      onContrastChanged = viewModel::setPhotoContrast,
      onHueChanged = viewModel::setPhotoHue,
      onTonePresetSelected = viewModel::applyTonePreset,
      onFStopSelected = viewModel::setFStopPreset,
      onFocusZoneScaleChanged = viewModel::setFocusZoneScale,
      onCompareHeldChanged = viewModel::setHoldingCompare,
      onResetAll = viewModel::resetAllPhotoEffects,
    )

    // 4. Quick Armature Variant Selector Strip
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState())
        .padding(horizontal = 10.dp, vertical = 2.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      ArmatureVariant.entries.forEach { variant ->
        val selected = uiState.armatureConfig.variant == variant
        FilterChip(
          selected = selected,
          onClick = { viewModel.setVariant(variant) },
          label = { Text(variant.shortLabel) },
          colors = FilterChipDefaults.filterChipColors(
            containerColor = Color(0xFF171B24),
            labelColor = Color(0xFFC5CCD6),
            selectedContainerColor = Color(0xFF2E3648),
            selectedLabelColor = Color(0xFFFFD54F),
          ),
        )
      }
    }

    val allCaptures = if (uiState.galleryCaptures.isNotEmpty()) {
      uiState.galleryCaptures
    } else {
      listOfNotNull(uiState.lastCapture)
    }

    // 5. Bottom Shutter & Dual-Copy Gallery Bar
    BottomShutterBar(
      isCapturing = uiState.isCapturing,
      hasCapture = allCaptures.isNotEmpty(),
      thumbnail = lastOverlayThumb,
      onOpenDualPreview = {
        if (allCaptures.isNotEmpty()) {
          viewModel.openGallery(0)
        }
      },
      onShutterClick = {
        coroutineScope.launch {
          shutterFlashAlpha.snapTo(0.65f)
          shutterFlashAlpha.animateTo(0f, animationSpec = tween(durationMillis = 220))
        }
        viewModel.captureDualPhoto(
          context = context,
          imageCapture = imageCaptureUseCase,
        )
      },
      onOpenSettings = { viewModel.setShowSettingsSheet(true) },
    )
  }

  if (uiState.showSettingsSheet) {
    ArmatureSettingsSheet(
      config = uiState.armatureConfig,
      onVariantSelected = viewModel::setVariant,
      onAspectRatioSelected = viewModel::setAspectRatio,
      onColorSelected = viewModel::setColorPreset,
      onCustomHueChanged = viewModel::setOverlayCustomHue,
      onCustomBrightnessChanged = viewModel::setOverlayCustomBrightness,
      onContrastHaloChanged = viewModel::setOverlayContrastHalo,
      onOpacityChanged = viewModel::setOpacity,
      onStrokeScaleChanged = viewModel::setStrokeScale,
      onShowFocalEyesChanged = viewModel::setShowFocalEyes,
      onShowBorderChanged = viewModel::setShowBorder,
      onDismiss = { viewModel.setShowSettingsSheet(false) },
    )
  }

  val allCaptures = if (uiState.galleryCaptures.isNotEmpty()) {
    uiState.galleryCaptures
  } else {
    listOfNotNull(uiState.lastCapture)
  }
  if (uiState.showDualPreviewDialog && allCaptures.isNotEmpty()) {
    DualCapturePreviewDialog(
      captures = allCaptures,
      initialIndex = uiState.gallerySelectedIndex,
      onDismiss = { viewModel.setShowDualPreviewDialog(false) },
      onDeletePhotos = { uris, onNeedPermission ->
        viewModel.deletePhotos(
          context = context,
          uris = uris,
          onNeedPermission = onNeedPermission,
        )
      },
      onDeleteConfirmed = {
        viewModel.refreshGallery(context)
      },
    )
  }
}

@Composable
private fun FocusReticleOverlay(
  focusNormX: Float,
  focusNormY: Float,
  isLocked: Boolean,
  frameWidthPx: Float,
  frameHeightPx: Float,
  onToggleLockAtCurrentPoint: () -> Unit,
) {
  val density = LocalDensity.current
  val ringSize = 62.dp
  val halfPx = with(density) { (ringSize / 2).roundToPx() }
  val centerX = (focusNormX * frameWidthPx).roundToInt()
  val centerY = (focusNormY * frameHeightPx).roundToInt()

  // Focus Ring
  Box(
    modifier = Modifier
      .offset {
        IntOffset(
          x = (centerX - halfPx).coerceIn(0, (frameWidthPx.roundToInt() - halfPx * 2).coerceAtLeast(0)),
          y = (centerY - halfPx).coerceIn(0, (frameHeightPx.roundToInt() - halfPx * 2).coerceAtLeast(0)),
        )
      }
      .size(ringSize)
      .border(
        width = if (isLocked) 2.5.dp else 1.8.dp,
        color = if (isLocked) Color(0xFFFFD54F) else Color.White,
        shape = if (isLocked) RoundedCornerShape(10.dp) else CircleShape,
      ),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier = Modifier
        .size(6.dp)
        .clip(CircleShape)
        .background(Color(0xFFFFD54F)),
    )
  }

  // Side control cluster next to reticle: 1-tap Lock/Unlock chip
  val placeOnLeft = focusNormX > 0.72f
  val sideOffsetX = if (placeOnLeft) {
    centerX - halfPx - with(density) { 42.dp.roundToPx() }
  } else {
    centerX + halfPx + with(density) { 10.dp.roundToPx() }
  }

  Box(
    modifier = Modifier
      .offset {
        IntOffset(
          x = sideOffsetX.coerceIn(4, (frameWidthPx.roundToInt() - 40).coerceAtLeast(4)),
          y = (centerY - halfPx).coerceIn(8, (frameHeightPx.roundToInt() - 40).coerceAtLeast(8)),
        )
      }
      .size(32.dp)
      .clip(CircleShape)
      .background(if (isLocked) Color(0xFFFFD54F) else Color(0xCC161A24))
      .border(1.dp, Color(0xFFFFD54F), CircleShape)
      .clickable(onClick = onToggleLockAtCurrentPoint)
      .semantics {
        contentDescription = if (isLocked) "Unlock focus" else "Lock focus at this point"
        role = Role.Button
      },
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      imageVector = if (isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
      contentDescription = null,
      modifier = Modifier.size(16.dp),
      tint = if (isLocked) Color(0xFF10131A) else Color(0xFFFFD54F),
    )
  }
}

@Composable
private fun TopCameraBar(
  uiState: CameraUiState,
  hasFrontCamera: Boolean,
  zoomRatio: Float,
  onCycleFlash: () -> Unit,
  onOpenSettings: () -> Unit,
  onToggleFocusLock: () -> Unit,
  onTogglePreviewOverlay: () -> Unit,
  onSwitchLens: () -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 8.dp, vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      IconButton(onClick = onCycleFlash) {
        val (icon, desc) = when (uiState.flashMode) {
          ImageCapture.FLASH_MODE_AUTO -> Icons.Default.FlashAuto to "Flash Auto"
          ImageCapture.FLASH_MODE_ON -> Icons.Default.FlashOn to "Flash On"
          else -> Icons.Default.FlashOff to "Flash Off"
        }
        Icon(
          imageVector = icon,
          contentDescription = desc,
          tint = if (uiState.flashMode == ImageCapture.FLASH_MODE_OFF) Color.White else Color(0xFFFFD54F),
        )
      }

      IconButton(onClick = onToggleFocusLock) {
        Icon(
          imageVector = if (uiState.focusState.isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
          contentDescription = if (uiState.focusState.isLocked) {
            "Unlock AF/AE focus"
          } else {
            "Lock AF/AE focus"
          },
          tint = if (uiState.focusState.isLocked) Color(0xFFFFD54F) else Color.White,
        )
      }
    }

    // Center active Armature & Proportion badge
    Surface(
      shape = RoundedCornerShape(50),
      color = Color(0xFF1A1E28),
      contentColor = Color.White,
      modifier = Modifier
        .clip(RoundedCornerShape(50))
        .clickable(onClick = onOpenSettings)
        .semantics(mergeDescendants = true) {},
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Box(
          modifier = Modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(Color(uiState.armatureConfig.resolvedArgb)),
        )
        Text(
          text = "${uiState.armatureConfig.variant.shortLabel} · ${uiState.armatureConfig.aspectRatio.label}",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Medium,
        )
        if (zoomRatio > 1.05f) {
          Text(
            text = "${"%.1f".format(zoomRatio)}×",
            style = MaterialTheme.typography.labelMedium,
            color = Color(0xFFFFD54F),
          )
        }
      }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
      IconButton(onClick = onTogglePreviewOverlay) {
        Icon(
          imageVector = if (uiState.armatureConfig.previewVisible) Icons.Default.GridOn else Icons.Default.GridOff,
          contentDescription = if (uiState.armatureConfig.previewVisible) {
            "Hide preview armature"
          } else {
            "Show preview armature"
          },
          tint = if (uiState.armatureConfig.previewVisible) Color(0xFFFFD54F) else Color(0xFF8E98A8),
        )
      }

      if (hasFrontCamera) {
        IconButton(onClick = onSwitchLens) {
          Icon(
            imageVector = Icons.Default.Cameraswitch,
            contentDescription = "Switch camera lens",
            tint = Color.White,
          )
        }
      }
    }
  }
}

@Composable
private fun BottomShutterBar(
  isCapturing: Boolean,
  hasCapture: Boolean,
  thumbnail: androidx.compose.ui.graphics.ImageBitmap?,
  onOpenDualPreview: () -> Unit,
  onShutterClick: () -> Unit,
  onOpenSettings: () -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 28.dp, vertical = 10.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    // Left: Dual-copy thumbnail preview button ("2×" badge)
    Box(
      modifier = Modifier
        .size(52.dp)
        .clip(RoundedCornerShape(14.dp))
        .background(Color(0xFF1A1E28))
        .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
        .clickable(enabled = hasCapture, onClick = onOpenDualPreview)
        .semantics(mergeDescendants = true) {
          contentDescription = if (hasCapture) {
            "Inspect last captured clean and armature photo pair"
          } else {
            "No photos captured yet"
          }
          role = Role.Button
        },
      contentAlignment = Alignment.Center,
    ) {
      if (thumbnail != null) {
        Image(
          bitmap = thumbnail,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
        Box(
          modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(3.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xCC000000))
            .padding(horizontal = 4.dp, vertical = 1.dp),
        ) {
          Text(
            text = "2×",
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFFFD54F),
            fontWeight = FontWeight.Bold,
          )
        }
      } else {
        Icon(
          imageVector = Icons.Default.PhotoLibrary,
          contentDescription = null,
          tint = Color(0xFF7D8696),
        )
      }
    }

    // Center: Concentric Shutter Button (Dual Capture)
    Box(
      modifier = Modifier
        .size(74.dp)
        .clip(CircleShape)
        .border(4.dp, Color.White, CircleShape)
        .clickable(enabled = !isCapturing, onClick = onShutterClick)
        .padding(6.dp)
        .semantics {
          contentDescription = "Take photo and save both clean and armature copies"
          role = Role.Button
        },
      contentAlignment = Alignment.Center,
    ) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .clip(CircleShape)
          .background(if (isCapturing) Color(0xFF9EA6B4) else Color.White),
        contentAlignment = Alignment.Center,
      ) {
        if (isCapturing) {
          CircularProgressIndicator(
            modifier = Modifier.size(26.dp),
            strokeWidth = 3.dp,
            color = Color(0xFF12151C),
          )
        }
      }
    }

    // Right: Armature & Overlay Settings Sheet Trigger
    Box(
      modifier = Modifier
        .size(52.dp)
        .clip(CircleShape)
        .background(Color(0xFF1A1E28))
        .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
        .clickable(onClick = onOpenSettings)
        .semantics {
          contentDescription = "Customize Armature of the Rectangle and overlay appearance"
          role = Role.Button
        },
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = Icons.Default.Tune,
        contentDescription = null,
        tint = Color.White,
      )
    }
  }
}
