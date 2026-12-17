package com.antigravity.armatureoverlay.ui.camera

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.antigravity.armatureoverlay.capture.DualCaptureResult
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class GalleryFilterMode {
  ALL,
  ARMATURE_ONLY,
  CLEAN_ONLY,
}

data class GalleryPhotoPage(
  val uri: Uri,
  val displayName: String,
  val isArmatureOverlay: Boolean,
  val pair: DualCaptureResult,
)

@Composable
fun rememberThumbnailBitmap(uri: Uri?, maxDimension: Int = 1024): ImageBitmap? {
  val context = LocalContext.current
  var imageBitmap by remember(uri) { mutableStateOf<ImageBitmap?>(null) }

  LaunchedEffect(uri) {
    if (uri == null) {
      imageBitmap = null
      return@LaunchedEffect
    }
    imageBitmap = withContext(Dispatchers.IO) {
      runCatching {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
          BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        var sampleSize = 1
        while (
          boundsOpts.outWidth / sampleSize > maxDimension ||
          boundsOpts.outHeight / sampleSize > maxDimension
        ) {
          sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        context.contentResolver.openInputStream(uri)?.use { stream ->
          BitmapFactory.decodeStream(stream, null, decodeOpts)?.asImageBitmap()
        }
      }.getOrNull()
    }
  }
  return imageBitmap
}

@Composable
fun DualCapturePreviewDialog(
  captures: List<DualCaptureResult>,
  initialIndex: Int = 0,
  onDismiss: () -> Unit,
  onDeletePhotos: (uris: List<Uri>, onNeedPermission: (IntentSender) -> Unit) -> Unit = { _, _ -> },
  onDeleteConfirmed: () -> Unit = {},
) {
  if (captures.isEmpty()) return

  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  var filterMode by remember { mutableStateOf(GalleryFilterMode.ALL) }

  // Deletion and Multi-Selection State
  var localDeletedUris by remember { mutableStateOf(setOf<Uri>()) }
  var isSelectionMode by remember { mutableStateOf(false) }
  var selectedUris by remember { mutableStateOf(setOf<Uri>()) }
  var showSingleDeleteDialog by remember { mutableStateOf(false) }
  var showBatchDeleteDialog by remember { mutableStateOf(false) }

  // System launcher for RecoverableSecurityException on Android 10+
  val deleteLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.StartIntentSenderForResult(),
  ) { result ->
    if (result.resultCode == Activity.RESULT_OK) {
      onDeleteConfirmed()
    }
  }

  // Build list of all individual photos, excluding locally deleted ones
  val allPages = remember(captures, localDeletedUris) {
    buildList {
      for (capture in captures) {
        if (capture.overlayUri !in localDeletedUris) {
          add(
            GalleryPhotoPage(
              uri = capture.overlayUri,
              displayName = capture.overlayDisplayName,
              isArmatureOverlay = true,
              pair = capture,
            ),
          )
        }
        if (capture.cleanUri != capture.overlayUri && capture.cleanUri !in localDeletedUris) {
          add(
            GalleryPhotoPage(
              uri = capture.cleanUri,
              displayName = capture.cleanDisplayName,
              isArmatureOverlay = false,
              pair = capture,
            ),
          )
        }
      }
    }
  }

  val displayPages = remember(allPages, filterMode) {
    when (filterMode) {
      GalleryFilterMode.ALL -> allPages
      GalleryFilterMode.ARMATURE_ONLY -> allPages.filter { it.isArmatureOverlay }
      GalleryFilterMode.CLEAN_ONLY -> allPages.filter { !it.isArmatureOverlay }
    }
  }

  // Close dialog if all photos have been deleted
  LaunchedEffect(displayPages.isEmpty()) {
    if (displayPages.isEmpty()) {
      onDismiss()
    }
  }

  if (displayPages.isEmpty()) return

  val safeInitial = (initialIndex * 2).coerceIn(0, displayPages.size - 1)
  val pagerState = rememberPagerState(initialPage = safeInitial) { displayPages.size }
  val filmstripState = rememberLazyListState()

  // Track if current page is zoomed in, so we can disable HorizontalPager drag when panning inside photo
  var isCurrentPageZoomed by remember { mutableStateOf(false) }

  // Scroll filmstrip to keep active photo thumbnail in view
  LaunchedEffect(pagerState.currentPage) {
    isCurrentPageZoomed = false
    filmstripState.animateScrollToItem(pagerState.currentPage.coerceIn(0, (displayPages.size - 1).coerceAtLeast(0)))
  }

  val currentPage = displayPages.getOrNull(pagerState.currentPage) ?: displayPages.first()

  // Execution helper for deletion
  val executeDelete = { urisToDelete: List<Uri> ->
    localDeletedUris = localDeletedUris + urisToDelete
    selectedUris = selectedUris - urisToDelete.toSet()
    onDeletePhotos(urisToDelete) { sender ->
      val request = IntentSenderRequest.Builder(sender).build()
      deleteLauncher.launch(request)
    }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier = Modifier
        .fillMaxSize()
        .padding(10.dp),
      shape = RoundedCornerShape(24.dp),
      color = Color(0xFF12151C),
      contentColor = Color.White,
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(12.dp),
      ) {
        // TOP HEADER: Standard Review Header vs Multi-Select Header
        if (!isSelectionMode) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  text = "Captured Photos",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.SemiBold,
                )
                if (displayPages.size > 1) {
                  Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF262C3A),
                  ) {
                    Text(
                      text = "${pagerState.currentPage + 1} of ${displayPages.size}",
                      style = MaterialTheme.typography.labelSmall,
                      color = Color(0xFFFFD54F),
                      fontWeight = FontWeight.Bold,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                  }
                }
              }
              val formattedDate = remember(currentPage.pair.capturedAtMillis) {
                SimpleDateFormat("MMM d, yyyy · h:mm:ss a", Locale.getDefault())
                  .format(Date(currentPage.pair.capturedAtMillis))
              }
              Text(
                text = "$formattedDate · ${currentPage.pair.width} × ${currentPage.pair.height}",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFA2ACBA),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
              TextButton(
                onClick = {
                  isSelectionMode = true
                  selectedUris = setOf(currentPage.uri)
                },
                contentPadding = PaddingValues(horizontal = 8.dp),
              ) {
                Text("Select", color = Color(0xFFFFD54F), fontWeight = FontWeight.SemiBold)
              }
              IconButton(onClick = { showSingleDeleteDialog = true }) {
                Icon(
                  Icons.Default.Delete,
                  contentDescription = "Delete photo",
                  tint = Color(0xFFFF6B6B),
                  modifier = Modifier.size(22.dp),
                )
              }
              IconButton(onClick = onDismiss) {
                Icon(Icons.Default.Close, contentDescription = "Close gallery preview")
              }
            }
          }
        } else {
          // Multi-Select Mode Header
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.weight(1f),
            ) {
              Text(
                text = if (selectedUris.isEmpty()) "Select Photos" else "${selectedUris.size} selected",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (selectedUris.isEmpty()) Color.White else Color(0xFFFFD54F),
              )
              val allCurrentlySelected = displayPages.all { it.uri in selectedUris }
              TextButton(
                onClick = {
                  selectedUris = if (allCurrentlySelected) {
                    emptySet()
                  } else {
                    displayPages.map { it.uri }.toSet()
                  }
                },
                contentPadding = PaddingValues(horizontal = 6.dp),
              ) {
                Text(
                  text = if (allCurrentlySelected) "Deselect All" else "Select All",
                  style = MaterialTheme.typography.labelMedium,
                  color = Color(0xFFFFD54F),
                )
              }
            }

            TextButton(
              onClick = {
                isSelectionMode = false
                selectedUris = emptySet()
              },
              contentPadding = PaddingValues(horizontal = 8.dp),
            ) {
              Text("Cancel", color = Color.White)
            }
          }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Filter / View Mode Chips: All (both), Armature Only, Clean Only
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FilterChip(
            selected = filterMode == GalleryFilterMode.ALL,
            onClick = { filterMode = GalleryFilterMode.ALL },
            label = { Text("All (${allPages.size})") },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = Color(0xFF2D3546),
              selectedLabelColor = Color(0xFFFFD54F),
            ),
          )
          FilterChip(
            selected = filterMode == GalleryFilterMode.ARMATURE_ONLY,
            onClick = { filterMode = GalleryFilterMode.ARMATURE_ONLY },
            label = { Text("Armature (${allPages.count { it.isArmatureOverlay }})") },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = Color(0xFF2D3546),
              selectedLabelColor = Color(0xFFFFD54F),
            ),
          )
          FilterChip(
            selected = filterMode == GalleryFilterMode.CLEAN_ONLY,
            onClick = { filterMode = GalleryFilterMode.CLEAN_ONLY },
            label = { Text("Clean (${allPages.count { !it.isArmatureOverlay }})") },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = Color(0xFF2D3546),
              selectedLabelColor = Color(0xFFFFD54F),
            ),
          )
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Main Photo Box with Zoomable/Pannable Image & Swiping
        Box(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF090B0E)),
          contentAlignment = Alignment.Center,
        ) {
          HorizontalPager(
            state = pagerState,
            userScrollEnabled = !isCurrentPageZoomed,
            modifier = Modifier.fillMaxSize(),
          ) { pageIndex ->
            val page = displayPages[pageIndex]
            val pageBitmap = rememberThumbnailBitmap(page.uri, maxDimension = 1600)

            ZoomablePhotoView(
              bitmap = pageBitmap,
              displayName = page.displayName,
              onZoomChanged = { zoomed ->
                if (pageIndex == pagerState.currentPage) {
                  isCurrentPageZoomed = zoomed
                }
              },
              modifier = Modifier.fillMaxSize(),
            )
          }

          // Floating badge indicator on top of image: With Armature vs Clean
          Surface(
            modifier = Modifier
              .align(Alignment.TopCenter)
              .padding(top = 10.dp),
            shape = RoundedCornerShape(16.dp),
            color = Color(0xDD121620),
            border = BorderStroke(
              1.dp,
              if (currentPage.isArmatureOverlay) Color(0x66FFD54F) else Color(0x33FFFFFF),
            ),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            ) {
              Icon(
                imageVector = if (currentPage.isArmatureOverlay) Icons.Default.GridOn else Icons.Default.Photo,
                contentDescription = null,
                tint = if (currentPage.isArmatureOverlay) Color(0xFFFFD54F) else Color(0xFFA2ACBA),
                modifier = Modifier.size(15.dp),
              )
              Text(
                text = if (currentPage.isArmatureOverlay) "With Armature Overlay" else "Clean (No Overlay)",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (currentPage.isArmatureOverlay) Color(0xFFFFD54F) else Color.White,
              )
            }
          }

          // Checkbox toggle in top-right when in multi-select mode
          if (isSelectionMode) {
            val isCurrentSelected = currentPage.uri in selectedUris
            IconButton(
              onClick = {
                selectedUris = if (isCurrentSelected) {
                  selectedUris - currentPage.uri
                } else {
                  selectedUris + currentPage.uri
                }
              },
              modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
                .size(42.dp)
                .clip(CircleShape)
                .background(if (isCurrentSelected) Color(0xFFFFD54F) else Color(0xCC121620)),
            ) {
              Icon(
                imageVector = if (isCurrentSelected) Icons.Default.CheckCircle else Icons.Outlined.Circle,
                contentDescription = if (isCurrentSelected) "Deselect photo" else "Select photo",
                tint = if (isCurrentSelected) Color.Black else Color.White,
                modifier = Modifier.size(26.dp),
              )
            }
          }

          // Left Chevron for 1-tap previous navigation
          if (pagerState.currentPage > 0) {
            IconButton(
              onClick = {
                coroutineScope.launch {
                  pagerState.animateScrollToPage(pagerState.currentPage - 1)
                }
              },
              modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 6.dp)
                .size(38.dp)
                .clip(CircleShape)
                .background(Color(0x9912151C)),
            ) {
              Icon(
                imageVector = Icons.Default.ChevronLeft,
                contentDescription = "Previous photo",
                tint = Color.White,
              )
            }
          }

          // Right Chevron for 1-tap next navigation
          if (pagerState.currentPage < displayPages.size - 1) {
            IconButton(
              onClick = {
                coroutineScope.launch {
                  pagerState.animateScrollToPage(pagerState.currentPage + 1)
                }
              },
              modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 6.dp)
                .size(38.dp)
                .clip(CircleShape)
                .background(Color(0x9912151C)),
            ) {
              Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = "Next photo",
                tint = Color.White,
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Horizontal Thumbnail Filmstrip for fast visual scrolling across all photos
        LazyRow(
          state = filmstripState,
          modifier = Modifier
            .fillMaxWidth()
            .height(56.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          itemsIndexed(displayPages) { index, page ->
            val isSelected = index == pagerState.currentPage
            val isItemChecked = page.uri in selectedUris
            val thumbBitmap = rememberThumbnailBitmap(page.uri, maxDimension = 180)

            Box(
              modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(8.dp))
                .border(
                  width = if (isSelectionMode && isItemChecked) 2.dp else if (isSelected) 2.dp else 1.dp,
                  color = if (isSelectionMode && isItemChecked) Color(0xFFFF5252) else if (isSelected) Color(0xFFFFD54F) else Color(0x33FFFFFF),
                  shape = RoundedCornerShape(8.dp),
                )
                .clickable {
                  if (isSelectionMode) {
                    selectedUris = if (isItemChecked) {
                      selectedUris - page.uri
                    } else {
                      selectedUris + page.uri
                    }
                  } else {
                    coroutineScope.launch {
                      pagerState.animateScrollToPage(index)
                    }
                  }
                },
              contentAlignment = Alignment.Center,
            ) {
              if (thumbBitmap != null) {
                Image(
                  bitmap = thumbBitmap,
                  contentDescription = page.displayName,
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.fillMaxSize(),
                )
              } else {
                Box(
                  modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF1E232E)),
                )
              }

              // Mini corner icon indicating Armature vs Clean
              Box(
                modifier = Modifier
                  .align(Alignment.BottomEnd)
                  .padding(2.dp)
                  .size(14.dp)
                  .clip(CircleShape)
                  .background(Color(0xCC000000)),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = if (page.isArmatureOverlay) Icons.Default.GridOn else Icons.Default.Photo,
                  contentDescription = null,
                  tint = if (page.isArmatureOverlay) Color(0xFFFFD54F) else Color.White,
                  modifier = Modifier.size(9.dp),
                )
              }

              // Mini Selection Checkbox Badge when in selection mode
              if (isSelectionMode) {
                Box(
                  modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(2.dp)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(if (isItemChecked) Color(0xFFFFD54F) else Color(0xCC000000)),
                  contentAlignment = Alignment.Center,
                ) {
                  if (isItemChecked) {
                    Icon(
                      Icons.Default.CheckCircle,
                      contentDescription = null,
                      tint = Color.Black,
                      modifier = Modifier.size(14.dp),
                    )
                  } else {
                    Icon(
                      Icons.Outlined.Circle,
                      contentDescription = null,
                      tint = Color.White.copy(alpha = 0.8f),
                      modifier = Modifier.size(12.dp),
                    )
                  }
                }
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // File path label
        Text(
          text = "Pictures/ArmatureOverlay/${currentPage.displayName}",
          style = MaterialTheme.typography.labelSmall,
          color = Color(0xFFA2ACBA),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )

        Spacer(modifier = Modifier.height(8.dp))

        // ACTION BUTTONS ROW: Standard Actions vs Multi-Select Delete Action
        if (!isSelectionMode) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            OutlinedButton(
              onClick = { openInGallery(context, currentPage.uri) },
              modifier = Modifier.weight(1f),
              contentPadding = PaddingValues(horizontal = 2.dp, vertical = 8.dp),
            ) {
              Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
              Spacer(modifier = Modifier.width(3.dp))
              Text("Gallery", style = MaterialTheme.typography.labelSmall)
            }
            OutlinedButton(
              onClick = { openAlbumInGallery(context) },
              modifier = Modifier.weight(1f),
              contentPadding = PaddingValues(horizontal = 2.dp, vertical = 8.dp),
            ) {
              Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(15.dp))
              Spacer(modifier = Modifier.width(3.dp))
              Text("Album", style = MaterialTheme.typography.labelSmall)
            }
            OutlinedButton(
              onClick = { shareBothPhotos(context, currentPage.pair) },
              modifier = Modifier.weight(1f),
              contentPadding = PaddingValues(horizontal = 2.dp, vertical = 8.dp),
            ) {
              Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(15.dp))
              Spacer(modifier = Modifier.width(3.dp))
              Text("Share", style = MaterialTheme.typography.labelSmall)
            }
            OutlinedButton(
              onClick = { showSingleDeleteDialog = true },
              modifier = Modifier.weight(1f),
              colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFF6B6B)),
              border = BorderStroke(1.dp, Color(0x66FF5252)),
              contentPadding = PaddingValues(horizontal = 2.dp, vertical = 8.dp),
            ) {
              Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(15.dp), tint = Color(0xFFFF6B6B))
              Spacer(modifier = Modifier.width(3.dp))
              Text("Delete", style = MaterialTheme.typography.labelSmall, color = Color(0xFFFF6B6B))
            }
          }
        } else {
          // In Multi-Select Mode: Prominent Delete Selected button
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Button(
              onClick = { showBatchDeleteDialog = true },
              enabled = selectedUris.isNotEmpty(),
              modifier = Modifier.fillMaxWidth(),
              colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFD32F2F),
                contentColor = Color.White,
                disabledContainerColor = Color(0xFF3B2428),
                disabledContentColor = Color(0x66FFFFFF),
              ),
            ) {
              Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = if (selectedUris.isEmpty()) {
                  "Select photos to delete"
                } else {
                  "Delete ${selectedUris.size} Selected Photo${if (selectedUris.size > 1) "s" else ""}"
                },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
              )
            }
          }
        }
      }
    }
  }

  // 1. Single Photo Delete Confirmation Dialog
  if (showSingleDeleteDialog) {
    val hasBothCopies = currentPage.pair.overlayUri != currentPage.pair.cleanUri
    AlertDialog(
      onDismissRequest = { showSingleDeleteDialog = false },
      containerColor = Color(0xFF1E232E),
      titleContentColor = Color.White,
      textContentColor = Color(0xFFA2ACBA),
      title = {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(Icons.Default.Delete, contentDescription = null, tint = Color(0xFFFF6B6B))
          Text("Delete Photo", fontWeight = FontWeight.Bold)
        }
      },
      text = {
        Column {
          Text("Are you sure you want to delete this photo from Pictures/ArmatureOverlay?")
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = currentPage.displayName,
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFFFD54F),
          )
        }
      },
      confirmButton = {
        TextButton(
          onClick = {
            showSingleDeleteDialog = false
            executeDelete(listOf(currentPage.uri))
          },
          colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFFF6B6B)),
        ) {
          Text("Delete This Photo", fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        Row {
          if (hasBothCopies) {
            TextButton(
              onClick = {
                showSingleDeleteDialog = false
                executeDelete(listOf(currentPage.pair.overlayUri, currentPage.pair.cleanUri))
              },
              colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFFF6B6B)),
            ) {
              Text("Delete Pair")
            }
          }
          TextButton(
            onClick = { showSingleDeleteDialog = false },
            colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
          ) {
            Text("Cancel")
          }
        }
      },
    )
  }

  // 2. Batch Delete Confirmation Dialog
  if (showBatchDeleteDialog) {
    val count = selectedUris.size
    AlertDialog(
      onDismissRequest = { showBatchDeleteDialog = false },
      containerColor = Color(0xFF1E232E),
      titleContentColor = Color.White,
      textContentColor = Color(0xFFA2ACBA),
      title = {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(Icons.Default.Delete, contentDescription = null, tint = Color(0xFFFF6B6B))
          Text("Delete $count Photo${if (count > 1) "s" else ""}?", fontWeight = FontWeight.Bold)
        }
      },
      text = {
        Text("Permanently delete $count selected photo${if (count > 1) "s" else ""} from Pictures/ArmatureOverlay? This action cannot be undone.")
      },
      confirmButton = {
        TextButton(
          onClick = {
            showBatchDeleteDialog = false
            val urisToDelete = selectedUris.toList()
            selectedUris = emptySet()
            isSelectionMode = false
            executeDelete(urisToDelete)
          },
          colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFFF6B6B)),
        ) {
          Text("Delete All ($count)", fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(
          onClick = { showBatchDeleteDialog = false },
          colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
        ) {
          Text("Cancel")
        }
      },
    )
  }
}

@Composable
private fun ZoomablePhotoView(
  bitmap: ImageBitmap?,
  displayName: String,
  onZoomChanged: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (bitmap == null) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
      Text(
        text = "Loading photo…",
        color = Color(0xFFA2ACBA),
        style = MaterialTheme.typography.bodyMedium,
      )
    }
    return
  }

  var scale by remember { mutableFloatStateOf(1f) }
  var offsetX by remember { mutableFloatStateOf(0f) }
  var offsetY by remember { mutableFloatStateOf(0f) }
  var containerSize by remember { mutableStateOf(IntSize.Zero) }

  val isZoomed = scale > 1.05f
  LaunchedEffect(isZoomed) {
    onZoomChanged(isZoomed)
  }

  Box(
    modifier = modifier
      .clipToBounds()
      .onSizeChanged { containerSize = it }
      .pointerInput(Unit) {
        detectTapGestures(
          onDoubleTap = {
            if (scale > 1.1f) {
              scale = 1f
              offsetX = 0f
              offsetY = 0f
            } else {
              scale = 2.5f
              offsetX = 0f
              offsetY = 0f
            }
          },
        )
      }
      .pointerInput(Unit) {
        detectTransformGestures { _, pan, zoom, _ ->
          val newScale = (scale * zoom).coerceIn(1f, 4f)
          scale = newScale
          if (newScale > 1.05f && containerSize.width > 0 && containerSize.height > 0) {
            val maxOffsetX = ((containerSize.width * (newScale - 1f)) / 2f).coerceAtLeast(0f)
            val maxOffsetY = ((containerSize.height * (newScale - 1f)) / 2f).coerceAtLeast(0f)
            offsetX = (offsetX + pan.x).coerceIn(-maxOffsetX, maxOffsetX)
            offsetY = (offsetY + pan.y).coerceIn(-maxOffsetY, maxOffsetY)
          } else {
            offsetX = 0f
            offsetY = 0f
          }
        }
      },
    contentAlignment = Alignment.Center,
  ) {
    Image(
      bitmap = bitmap,
      contentDescription = displayName,
      contentScale = ContentScale.Fit,
      modifier = Modifier
        .fillMaxSize()
        .graphicsLayer(
          scaleX = scale,
          scaleY = scale,
          translationX = offsetX,
          translationY = offsetY,
        ),
    )

    // Floating pill showing zoom level and double-tap reset hint
    if (isZoomed) {
      Surface(
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .padding(bottom = 10.dp),
        shape = RoundedCornerShape(12.dp),
        color = Color(0xDD000000),
      ) {
        Text(
          text = "${String.format(Locale.US, "%.1f", scale)}× · Double-tap to reset",
          style = MaterialTheme.typography.labelSmall,
          color = Color(0xFFFFD54F),
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
      }
    }
  }
}

/**
 * Opens photo in external Gallery app with camera review intent.
 * Samsung Gallery & Google Photos recognize "com.android.camera.action.REVIEW" as camera roll review,
 * which unlocks horizontal swiping/scrolling through adjacent photos in the album!
 */
private fun openInGallery(context: Context, uri: Uri) {
  val reviewIntent = Intent("com.android.camera.action.REVIEW").apply {
    setDataAndType(uri, "image/*")
    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    putExtra("android.intent.extra.START_PLAYLIST", true)
  }

  val standardView = Intent(Intent.ACTION_VIEW).apply {
    setDataAndType(uri, "image/*")
    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    putExtra("android.intent.extra.START_PLAYLIST", true)
  }

  runCatching {
    context.startActivity(reviewIntent)
  }.recoverCatching {
    context.startActivity(standardView)
  }
}

/**
 * Opens the entire Pictures/ArmatureOverlay album in the device Gallery grid view,
 * allowing full scrolling through all photos in the album.
 */
private fun openAlbumInGallery(context: Context) {
  val albumIntent = Intent(Intent.ACTION_VIEW).apply {
    setDataAndType(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "vnd.android.cursor.dir/image")
    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
  }
  runCatching {
    context.startActivity(albumIntent)
  }
}

private fun shareBothPhotos(context: Context, result: DualCaptureResult) {
  val uris = ArrayList<Uri>().apply {
    add(result.overlayUri)
    add(result.cleanUri)
  }
  val shareIntent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
    type = "image/jpeg"
    putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
  }
  runCatching {
    context.startActivity(Intent.createChooser(shareIntent, "Share Dual Photos"))
  }
}
