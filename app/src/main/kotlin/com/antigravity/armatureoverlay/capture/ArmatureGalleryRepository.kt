package com.antigravity.armatureoverlay.capture

import android.app.RecoverableSecurityException
import android.content.ContentUris
import android.content.Context
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.antigravity.armatureoverlay.domain.ArmatureVariant
import com.antigravity.armatureoverlay.domain.FStopPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class DeleteResult(
  val deletedCount: Int,
  val unpermittedUris: List<Uri> = emptyList(),
  val intentSender: IntentSender? = null,
)

/**
 * Scans MediaStore for captured photo pairs saved to `Pictures/ArmatureOverlay`.
 * Groups corresponding clean (`_clean.jpg`) and armature overlay (`_armature.jpg`) files
 * into [DualCaptureResult] items sorted newest first.
 */
object ArmatureGalleryRepository {

  private const val SUBFOLDER = "ArmatureOverlay"

  suspend fun queryCapturedPhotoPairs(context: Context): List<DualCaptureResult> =
    withContext(Dispatchers.IO) {
      val resolver = context.contentResolver
      val collectionUri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI

      val projection = mutableListOf(
        MediaStore.Images.Media._ID,
        MediaStore.Images.Media.DISPLAY_NAME,
        MediaStore.Images.Media.DATE_ADDED,
        MediaStore.Images.Media.WIDTH,
        MediaStore.Images.Media.HEIGHT,
      ).apply {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          add(MediaStore.Images.Media.RELATIVE_PATH)
        } else {
          add(MediaStore.Images.Media.DATA)
        }
      }.toTypedArray()

      val sortOrder = "${MediaStore.Images.Media.DATE_ADDED} DESC, ${MediaStore.Images.Media._ID} DESC"

      data class RawItem(
        val id: Long,
        val uri: Uri,
        val displayName: String,
        val dateAddedSec: Long,
        val width: Int,
        val height: Int,
        val pathOrRelative: String,
      )

      val items = mutableListOf<RawItem>()

      runCatching {
        resolver.query(collectionUri, projection, null, null, sortOrder)?.use { cursor ->
          val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
          val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
          val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
          val wCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH)
          val hCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT)
          val pathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            cursor.getColumnIndex(MediaStore.Images.Media.RELATIVE_PATH)
          } else {
            cursor.getColumnIndex(MediaStore.Images.Media.DATA)
          }

          while (cursor.moveToNext()) {
            val id = cursor.getLong(idCol)
            val name = cursor.getString(nameCol) ?: ""
            val dateSec = cursor.getLong(dateCol)
            val w = cursor.getInt(wCol)
            val h = cursor.getInt(hCol)
            val path = if (pathCol >= 0) cursor.getString(pathCol) ?: "" else ""

            val inSubfolder = path.contains(SUBFOLDER, ignoreCase = true) ||
              name.contains("_armature.jpg", ignoreCase = true) ||
              name.contains("_clean.jpg", ignoreCase = true)

            if (inSubfolder && (name.endsWith(".jpg", ignoreCase = true) || name.endsWith(".jpeg", ignoreCase = true))) {
              val uri = ContentUris.withAppendedId(collectionUri, id)
              items.add(RawItem(id, uri, name, dateSec, w, h, path))
            }
          }
        }
      }

      // Group into clean/armature pairs using base timestamp key
      // e.g. IMG_20261214_220241_660_armature.jpg and IMG_20261214_220241_660_clean.jpg
      // share base key "IMG_20261214_220241_660"
      val pairRegex = Regex("^(IMG_.*?)(?:_(?:armature|clean))?\\.jpe?g$", RegexOption.IGNORE_CASE)

      val grouped = linkedMapOf<String, MutableList<RawItem>>()
      for (item in items) {
        val match = pairRegex.matchEntire(item.displayName)
        val baseKey = match?.groupValues?.get(1) ?: item.displayName.substringBeforeLast('.')
        grouped.getOrPut(baseKey) { mutableListOf() }.add(item)
      }

      grouped.values.mapNotNull { group ->
        val armatureItem = group.firstOrNull { it.displayName.contains("armature", ignoreCase = true) }
        val cleanItem = group.firstOrNull { it.displayName.contains("clean", ignoreCase = true) }

        val overlay = armatureItem ?: group.firstOrNull() ?: return@mapNotNull null
        val clean = cleanItem ?: armatureItem ?: group.firstOrNull() ?: return@mapNotNull null

        val w = if (overlay.width > 0) overlay.width else if (clean.width > 0) clean.width else 1920
        val h = if (overlay.height > 0) overlay.height else if (clean.height > 0) clean.height else 1080
        val timeMillis = maxOf(overlay.dateAddedSec, clean.dateAddedSec) * 1000L

        DualCaptureResult(
          cleanUri = clean.uri,
          overlayUri = overlay.uri,
          cleanDisplayName = clean.displayName,
          overlayDisplayName = overlay.displayName,
          width = w,
          height = h,
          variant = ArmatureVariant.BOULEAU_COMPLETE,
          fStop = FStopPreset.NATIVE,
          capturedAtMillis = if (timeMillis > 0) timeMillis else System.currentTimeMillis(),
        )
      }
    }

  /**
   * Deletes one or more photo URIs from MediaStore.
   * If a URI requires platform security confirmation (e.g. on Android 10+),
   * returns [DeleteResult.intentSender] so the host activity can request user permission.
   */
  suspend fun deletePhotos(
    context: Context,
    uris: List<Uri>,
  ): DeleteResult = withContext(Dispatchers.IO) {
    if (uris.isEmpty()) {
      return@withContext DeleteResult(deletedCount = 0)
    }

    val resolver = context.contentResolver
    var deletedCount = 0
    val unpermittedUris = mutableListOf<Uri>()
    var recoverableSender: IntentSender? = null

    for (uri in uris) {
      try {
        val rows = resolver.delete(uri, null, null)
        if (rows > 0) {
          deletedCount += rows
        } else {
          unpermittedUris.add(uri)
        }
      } catch (e: SecurityException) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && e is RecoverableSecurityException) {
          recoverableSender = e.userAction.actionIntent.intentSender
        }
        unpermittedUris.add(uri)
      }
    }

    if (unpermittedUris.isNotEmpty() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      runCatching {
        recoverableSender = MediaStore.createDeleteRequest(resolver, unpermittedUris).intentSender
      }
    }

    DeleteResult(
      deletedCount = deletedCount,
      unpermittedUris = unpermittedUris,
      intentSender = recoverableSender,
    )
  }
}
