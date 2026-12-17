package com.antigravity.armatureoverlay.capture

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.exifinterface.media.ExifInterface
import com.antigravity.armatureoverlay.domain.ApertureConfig
import com.antigravity.armatureoverlay.domain.ArmatureConfig
import com.antigravity.armatureoverlay.domain.ArmatureVariant
import com.antigravity.armatureoverlay.domain.ColorMatrixMath
import com.antigravity.armatureoverlay.domain.FStopPreset
import com.antigravity.armatureoverlay.domain.FocusPointState
import com.antigravity.armatureoverlay.domain.ImageColorAdjustments
import com.antigravity.armatureoverlay.rendering.ArmatureRenderer
import com.antigravity.armatureoverlay.rendering.FStopBokehEngine
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

data class IntCropRect(
  val left: Int,
  val top: Int,
  val width: Int,
  val height: Int,
)

data class DualCaptureResult(
  val cleanUri: Uri,
  val overlayUri: Uri,
  val cleanDisplayName: String,
  val overlayDisplayName: String,
  val width: Int,
  val height: Int,
  val variant: ArmatureVariant,
  val fStop: FStopPreset,
  val capturedAtMillis: Long,
)

object DualPhotoCaptureSaver {

  private const val SUBFOLDER_NAME = "ArmatureOverlay"
  private const val JPEG_QUALITY = 95

  private val PRESERVED_EXIF_TAGS = listOf(
    ExifInterface.TAG_DATETIME,
    ExifInterface.TAG_DATETIME_ORIGINAL,
    ExifInterface.TAG_DATETIME_DIGITIZED,
    ExifInterface.TAG_SUBSEC_TIME_ORIGINAL,
    ExifInterface.TAG_MAKE,
    ExifInterface.TAG_MODEL,
    ExifInterface.TAG_SOFTWARE,
    ExifInterface.TAG_F_NUMBER,
    ExifInterface.TAG_EXPOSURE_TIME,
    ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY,
    ExifInterface.TAG_FOCAL_LENGTH,
    ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM,
    ExifInterface.TAG_WHITE_BALANCE,
    ExifInterface.TAG_FLASH,
    ExifInterface.TAG_EXPOSURE_BIAS_VALUE,
    ExifInterface.TAG_METERING_MODE,
    ExifInterface.TAG_GPS_LATITUDE,
    ExifInterface.TAG_GPS_LATITUDE_REF,
    ExifInterface.TAG_GPS_LONGITUDE,
    ExifInterface.TAG_GPS_LONGITUDE_REF,
    ExifInterface.TAG_GPS_ALTITUDE,
    ExifInterface.TAG_GPS_ALTITUDE_REF,
  )

  /**
   * Computes a centered crop rectangle within [srcWidth] x [srcHeight] matching [targetWidthToHeight].
   */
  fun computeCenterCropRect(
    srcWidth: Int,
    srcHeight: Int,
    targetWidthToHeight: Float,
  ): IntCropRect {
    if (srcWidth <= 0 || srcHeight <= 0 || targetWidthToHeight <= 0f) {
      return IntCropRect(0, 0, srcWidth.coerceAtLeast(1), srcHeight.coerceAtLeast(1))
    }
    val srcRatio = srcWidth.toFloat() / srcHeight.toFloat()
    return if (srcRatio > targetWidthToHeight) {
      // Source is wider than target -> crop left & right
      val cropWidth = (srcHeight * targetWidthToHeight).roundToInt().coerceIn(1, srcWidth)
      val left = (srcWidth - cropWidth) / 2
      IntCropRect(left = left, top = 0, width = cropWidth, height = srcHeight)
    } else {
      // Source is taller than target -> crop top & bottom
      val cropHeight = (srcWidth / targetWidthToHeight).roundToInt().coerceIn(1, srcHeight)
      val top = (srcHeight - cropHeight) / 2
      IntCropRect(left = 0, top = top, width = srcWidth, height = cropHeight)
    }
  }

  /**
   * Captures a single hardware-processed image from [imageCapture] and writes TWO copies to MediaStore:
   * 1. `IMG_<timestamp>_clean.jpg` (without overlay)
   * 2. `IMG_<timestamp>_armature.jpg` (with the Armature of the Rectangle baked in)
   */
  suspend fun captureDualPhotos(
    context: Context,
    imageCapture: ImageCapture,
    lensFacing: Int,
    config: ArmatureConfig,
    colorAdjustments: ImageColorAdjustments,
    apertureConfig: ApertureConfig,
    focusPoint: FocusPointState,
  ): DualCaptureResult {
    val tempFile = File(context.cacheDir, "raw_capture_${UUID.randomUUID()}.jpg")
    try {
      takeRawPhotoToFile(context, imageCapture, lensFacing, tempFile)
      return withContext(Dispatchers.IO) {
        processAndSaveDualCopies(
          context = context,
          rawFile = tempFile,
          config = config,
          colorAdjustments = colorAdjustments,
          apertureConfig = apertureConfig,
          focusPoint = focusPoint,
        )
      }
    } finally {
      tempFile.delete()
    }
  }

  private suspend fun takeRawPhotoToFile(
    context: Context,
    imageCapture: ImageCapture,
    lensFacing: Int,
    tempFile: File,
  ) = suspendCancellableCoroutine { continuation ->
    val metadata = ImageCapture.Metadata().apply {
      isReversedHorizontal = (lensFacing == CameraSelector.LENS_FACING_FRONT)
    }
    val outputOptions = ImageCapture.OutputFileOptions.Builder(tempFile)
      .setMetadata(metadata)
      .build()

    imageCapture.takePicture(
      outputOptions,
      ContextCompat.getMainExecutor(context),
      object : ImageCapture.OnImageSavedCallback {
        override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
          if (continuation.isActive) {
            continuation.resume(Unit)
          }
        }

        override fun onError(exception: ImageCaptureException) {
          if (continuation.isActive) {
            continuation.resumeWithException(exception)
          }
        }
      },
    )
  }

  private fun processAndSaveDualCopies(
    context: Context,
    rawFile: File,
    config: ArmatureConfig,
    colorAdjustments: ImageColorAdjustments,
    apertureConfig: ApertureConfig,
    focusPoint: FocusPointState,
  ): DualCaptureResult {
    val sourceExif = ExifInterface(rawFile.absolutePath)
    val orientation = sourceExif.getAttributeInt(
      ExifInterface.TAG_ORIENTATION,
      ExifInterface.ORIENTATION_NORMAL,
    )
    val exifSnapshot = captureExifAttributes(sourceExif)

    val decodeOptions = BitmapFactory.Options().apply {
      inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    val rawBitmap = BitmapFactory.decodeFile(rawFile.absolutePath, decodeOptions)
      ?: throw IOException("Failed to decode captured photo.")

    val uprightBitmap = applyExifOrientation(rawBitmap, orientation)
    if (uprightBitmap !== rawBitmap) {
      rawBitmap.recycle()
    }

    val isLandscape = uprightBitmap.width >= uprightBitmap.height
    val targetRatio = config.aspectRatio.widthToHeight(isLandscape)
    val crop = computeCenterCropRect(
      srcWidth = uprightBitmap.width,
      srcHeight = uprightBitmap.height,
      targetWidthToHeight = targetRatio,
    )

    // Create a single mutable working bitmap of the exact framed rectangle to avoid allocating
    // two full-resolution bitmaps in memory simultaneously.
    val workingBitmap = Bitmap.createBitmap(
      crop.width,
      crop.height,
      Bitmap.Config.ARGB_8888,
    )
    val bitmapCanvas = Canvas(workingBitmap)
    val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
      if (colorAdjustments.hasMatrixAdjustments) {
        colorFilter = ColorMatrixColorFilter(ColorMatrixMath.buildColorMatrix(colorAdjustments))
      }
    }
    bitmapCanvas.drawBitmap(
      uprightBitmap,
      Rect(crop.left, crop.top, crop.left + crop.width, crop.top + crop.height),
      Rect(0, 0, crop.width, crop.height),
      paint,
    )
    uprightBitmap.recycle()

    // Apply optical f-stop depth-of-field bokeh & wide-open vignette around the active focus point
    if (apertureConfig.fStop.hasOpticalEffect) {
      FStopBokehEngine.applyFStopEffectToBitmap(
        targetBitmap = workingBitmap,
        apertureConfig = apertureConfig,
        focusNormX = focusPoint.normX,
        focusNormY = focusPoint.normY,
      )
    }

    val now = System.currentTimeMillis()
    val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date(now))
    val cleanName = "IMG_${timestamp}_clean.jpg"
    val overlayName = "IMG_${timestamp}_armature.jpg"

    try {
      // 1. Save clean copy first (graded + f-stop optical effect, WITHOUT armature lines)
      val cleanUri = saveBitmapToMediaStore(
        context = context,
        bitmap = workingBitmap,
        displayName = cleanName,
        exifAttributes = exifSnapshot,
      )

      // 2. Render the crisp Armature of the Rectangle onto the working bitmap and save second copy
      ArmatureRenderer.drawArmatureOnBitmapCanvas(
        canvas = bitmapCanvas,
        width = workingBitmap.width,
        height = workingBitmap.height,
        config = config,
      )
      val overlayUri = saveBitmapToMediaStore(
        context = context,
        bitmap = workingBitmap,
        displayName = overlayName,
        exifAttributes = exifSnapshot,
      )

      return DualCaptureResult(
        cleanUri = cleanUri,
        overlayUri = overlayUri,
        cleanDisplayName = cleanName,
        overlayDisplayName = overlayName,
        width = workingBitmap.width,
        height = workingBitmap.height,
        variant = config.variant,
        fStop = apertureConfig.fStop,
        capturedAtMillis = now,
      )
    } finally {
      workingBitmap.recycle()
    }
  }

  private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
    val matrix = Matrix()
    when (orientation) {
      ExifInterface.ORIENTATION_NORMAL,
      ExifInterface.ORIENTATION_UNDEFINED -> return bitmap
      ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
      ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
      ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
        matrix.setRotate(180f)
        matrix.postScale(-1f, 1f)
      }
      ExifInterface.ORIENTATION_TRANSPOSE -> {
        matrix.setRotate(90f)
        matrix.postScale(-1f, 1f)
      }
      ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
      ExifInterface.ORIENTATION_TRANSVERSE -> {
        matrix.setRotate(-90f)
        matrix.postScale(-1f, 1f)
      }
      ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
      else -> return bitmap
    }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
  }

  private fun captureExifAttributes(sourceExif: ExifInterface): Map<String, String> =
    buildMap {
      for (tag in PRESERVED_EXIF_TAGS) {
        val value = sourceExif.getAttribute(tag)
        if (!value.isNullOrEmpty()) {
          put(tag, value)
        }
      }
    }

  private fun writeExifAttributes(
    targetExif: ExifInterface,
    exifAttributes: Map<String, String>,
    width: Int,
    height: Int,
  ) {
    for ((tag, value) in exifAttributes) {
      targetExif.setAttribute(tag, value)
    }
    targetExif.setAttribute(
      ExifInterface.TAG_ORIENTATION,
      ExifInterface.ORIENTATION_NORMAL.toString(),
    )
    targetExif.setAttribute(ExifInterface.TAG_IMAGE_WIDTH, width.toString())
    targetExif.setAttribute(ExifInterface.TAG_IMAGE_LENGTH, height.toString())
    targetExif.saveAttributes()
  }

  private fun saveBitmapToMediaStore(
    context: Context,
    bitmap: Bitmap,
    displayName: String,
    exifAttributes: Map<String, String>,
  ): Uri {
    val resolver: ContentResolver = context.contentResolver

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      val relativePath = "${Environment.DIRECTORY_PICTURES}/$SUBFOLDER_NAME"
      val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
        put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
        put(MediaStore.Images.Media.RELATIVE_PATH, relativePath)
        put(MediaStore.Images.Media.WIDTH, bitmap.width)
        put(MediaStore.Images.Media.HEIGHT, bitmap.height)
        put(MediaStore.Images.Media.IS_PENDING, 1)
      }

      val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        ?: throw IOException("Unable to create MediaStore entry for $displayName")

      try {
        resolver.openOutputStream(uri)?.use { out ->
          if (!bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)) {
            throw IOException("Failed to compress $displayName")
          }
          out.flush()
        } ?: throw IOException("Unable to open output stream for $displayName")

        resolver.openFileDescriptor(uri, "rw")?.use { pfd ->
          val exif = ExifInterface(pfd.fileDescriptor)
          writeExifAttributes(exif, exifAttributes, bitmap.width, bitmap.height)
        }

        val publishValues = ContentValues().apply {
          put(MediaStore.Images.Media.IS_PENDING, 0)
        }
        resolver.update(uri, publishValues, null, null)
        return uri
      } catch (t: Throwable) {
        resolver.delete(uri, null, null)
        throw t
      }
    } else {
      @Suppress("DEPRECATION")
      val picturesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
      val targetDir = File(picturesDir, SUBFOLDER_NAME).apply { mkdirs() }
      val outFile = File(targetDir, displayName)

      FileOutputStream(outFile).use { out ->
        if (!bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)) {
          throw IOException("Failed to compress $displayName")
        }
        out.flush()
      }

      val exif = ExifInterface(outFile.absolutePath)
      writeExifAttributes(exif, exifAttributes, bitmap.width, bitmap.height)

      @Suppress("DEPRECATION")
      val legacyValues = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
        put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
        put(MediaStore.Images.Media.DATA, outFile.absolutePath)
        put(MediaStore.Images.Media.WIDTH, bitmap.width)
        put(MediaStore.Images.Media.HEIGHT, bitmap.height)
      }
      val insertedUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, legacyValues)
      MediaScannerConnection.scanFile(
        context,
        arrayOf(outFile.absolutePath),
        arrayOf("image/jpeg"),
        null,
      )
      return insertedUri ?: outFile.toUri()
    }
  }
}
