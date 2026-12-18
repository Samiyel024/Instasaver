package com.example.ui.screens

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.HistoryEdu
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.ActiveDownloadTask
import com.example.model.DownloadStatus
import com.example.model.ExtractedMediaBundle
import com.example.model.MediaItem
import com.example.ui.components.GradientActionButton
import com.example.ui.components.ViewerPayload
import com.example.ui.components.copyTextToClipboard
import com.example.ui.components.formatFileSize
import com.example.ui.components.readClipboardText
import com.example.viewmodel.FetchUiState

private enum class SaverQuickMode(
  val title: String,
  val icon: ImageVector,
  val hint: String,
) {
  REELS("Reels", Icons.Rounded.Movie, "Paste any instagram.com/reel/... link"),
  POSTS("Posts", Icons.Rounded.PhotoLibrary, "Paste any instagram.com/p/... photo or carousel link"),
  STORIES("Stories", Icons.Rounded.HistoryEdu, "Paste instagram.com/stories/username/... link"),
  PROFILE("Profile DP", Icons.Rounded.PersonSearch, "Paste profile URL or type @username"),
}

@Composable
fun SaverScreen(
  inputUrl: String,
  fetchState: FetchUiState,
  clipboardUrl: String?,
  activeDownloads: List<ActiveDownloadTask>,
  onInputChange: (String) -> Unit,
  onFetchClick: () -> Unit,
  onAcceptClipboard: () -> Unit,
  onDismissClipboard: () -> Unit,
  onDownloadItem: (ExtractedMediaBundle, MediaItem) -> Unit,
  onDownloadAll: (ExtractedMediaBundle) -> Unit,
  onDismissDownloadTask: (String) -> Unit,
  onOpenViewer: (ViewerPayload) -> Unit,
  onMessage: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val keyboard = LocalSoftwareKeyboardController.current
  var selectedMode by remember { mutableIntStateOf(0) }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 680.dp),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // Hero Studio Header Card
      item {
        HeroStudioCard()
      }

      // Smart Clipboard Banner
      item {
        AnimatedVisibility(
          visible = clipboardUrl != null,
          enter = fadeIn() + expandVertically(),
          exit = fadeOut() + shrinkVertically(),
        ) {
          clipboardUrl?.let { url ->
            ClipboardDetectBanner(
              detectedUrl = url,
              onAccept = onAcceptClipboard,
              onDismiss = onDismissClipboard,
            )
          }
        }
      }

      // Link Input & Quick Format Selector
      item {
        Card(
          shape = MaterialTheme.shapes.large,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              SaverQuickMode.entries.forEachIndexed { index, mode ->
                val selected = selectedMode == index
                FilterChip(
                  selected = selected,
                  onClick = { selectedMode = index },
                  label = { Text(mode.title) },
                  leadingIcon = {
                    Icon(
                      imageVector = mode.icon,
                      contentDescription = null,
                      modifier = Modifier.size(16.dp),
                    )
                  },
                  colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedLeadingIconColor = MaterialTheme.colorScheme.primary,
                  ),
                )
              }
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
              value = inputUrl,
              onValueChange = onInputChange,
              placeholder = {
                Text(
                  text = SaverQuickMode.entries[selectedMode].hint,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              },
              leadingIcon = {
                Icon(
                  imageVector = Icons.Rounded.Link,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
              },
              trailingIcon = {
                if (inputUrl.isNotEmpty()) {
                  IconButton(onClick = { onInputChange("") }) {
                    Icon(
                      imageVector = Icons.Rounded.Close,
                      contentDescription = stringResource(R.string.btn_clear),
                    )
                  }
                }
              },
              singleLine = true,
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
              keyboardActions = KeyboardActions(
                onSearch = {
                  keyboard?.hide()
                  onFetchClick()
                }
              ),
              shape = MaterialTheme.shapes.medium,
              colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
              ),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("url_input_field"),
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              OutlinedButton(
                onClick = {
                  val clip = readClipboardText(context)
                  if (!clip.isNullOrBlank()) {
                    onInputChange(clip)
                    onMessage("Link pasted")
                  } else {
                    onMessage("Clipboard is empty")
                  }
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                  .height(48.dp)
                  .testTag("paste_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.ContentPaste,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.btn_paste))
              }

              GradientActionButton(
                text = stringResource(R.string.btn_fetch),
                icon = Icons.Rounded.Search,
                enabled = fetchState !is FetchUiState.Loading,
                onClick = {
                  keyboard?.hide()
                  onFetchClick()
                },
                modifier = Modifier
                  .weight(1f)
                  .testTag("fetch_hd_button"),
              )
            }
          }
        }
      }

      // Fetch Result State (Loading / Error / Preview)
      when (fetchState) {
        is FetchUiState.Idle -> Unit
        is FetchUiState.Loading -> {
          item {
            Card(
              shape = MaterialTheme.shapes.large,
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                CircularProgressIndicator(
                  modifier = Modifier.size(28.dp),
                  strokeWidth = 3.dp,
                  color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                  Text(
                    text = fetchState.label,
                    style = MaterialTheme.typography.titleMedium,
                  )
                  Text(
                    text = "Finding highest resolution stream…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }

        is FetchUiState.Error -> {
          item {
            Card(
              shape = MaterialTheme.shapes.large,
              colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
              ),
              border = androidx.compose.foundation.BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.error.copy(alpha = 0.45f),
              ),
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(16.dp),
                verticalAlignment = Alignment.Top,
              ) {
                Icon(
                  imageVector = Icons.Rounded.ErrorOutline,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.error,
                  modifier = Modifier.size(24.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                  text = fetchState.message,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }
        }

        is FetchUiState.Success -> {
          item {
            ExtractedPreviewCard(
              bundle = fetchState.bundle,
              onDownloadItem = { item -> onDownloadItem(fetchState.bundle, item) },
              onDownloadAll = { onDownloadAll(fetchState.bundle) },
              onOpenViewer = onOpenViewer,
              onCopyCaption = { caption ->
                copyTextToClipboard(context, "Caption", caption)
                onMessage("Caption copied")
              },
            )
          }
        }
      }

      // Active Downloads Queue
      if (activeDownloads.isNotEmpty()) {
        item {
          Text(
            text = "Fast Download Queue",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(top = 4.dp),
          )
        }
        items(activeDownloads, key = { it.id }) { task ->
          ActiveDownloadCard(
            task = task,
            onDismiss = { onDismissDownloadTask(task.id) },
          )
        }
      }

      // 2-Tap Guide & Compatibility Info Card
      item {
        QuickGuideCard()
      }
    }
  }
}

@Composable
private fun HeroStudioCard() {
  Box(
    modifier = Modifier
      .fillMaxWidth()
      .clip(MaterialTheme.shapes.large)
      .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.large),
  ) {
    Image(
      painter = painterResource(id = R.drawable.img_hero_studio),
      contentDescription = null,
      contentScale = ContentScale.Crop,
      modifier = Modifier
        .matchParentSize(),
    )
    Box(
      modifier = Modifier
        .matchParentSize()
        .background(
          Brush.verticalGradient(
            listOf(
              Color(0xBB0B0C10),
              Color(0xE80B0C10),
            )
          )
        ),
    )

    Column(
      modifier = Modifier.padding(18.dp),
    ) {
      Surface(
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
        shape = RoundedCornerShape(50),
        border = androidx.compose.foundation.BorderStroke(
          1.dp,
          MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
        ),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(14.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = stringResource(R.string.hero_badge),
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
          )
        }
      }

      Spacer(modifier = Modifier.height(10.dp))
      Text(
        text = stringResource(R.string.hero_title),
        style = MaterialTheme.typography.headlineMedium,
        color = Color.White,
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = stringResource(R.string.hero_subtitle),
        style = MaterialTheme.typography.bodyMedium,
        color = Color.White.copy(alpha = 0.82f),
      )
    }
  }
}

@Composable
private fun ClipboardDetectBanner(
  detectedUrl: String,
  onAccept: () -> Unit,
  onDismiss: () -> Unit,
) {
  Card(
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(
      containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
    ),
    border = androidx.compose.foundation.BorderStroke(
      1.dp,
      MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f),
    ),
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onAccept),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = Icons.Rounded.ContentPaste,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.tertiary,
      )
      Spacer(modifier = Modifier.width(10.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = stringResource(R.string.clipboard_detected),
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = detectedUrl,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      IconButton(onClick = onDismiss) {
        Icon(
          imageVector = Icons.Rounded.Close,
          contentDescription = "Dismiss clipboard suggestion",
        )
      }
    }
  }
}

@Composable
private fun ExtractedPreviewCard(
  bundle: ExtractedMediaBundle,
  onDownloadItem: (MediaItem) -> Unit,
  onDownloadAll: () -> Unit,
  onOpenViewer: (ViewerPayload) -> Unit,
  onCopyCaption: (String) -> Unit,
) {
  var selectedIndex by remember(bundle.identifier) { mutableIntStateOf(0) }
  val activeItem = bundle.items.getOrElse(selectedIndex) { bundle.items.first() }

  Card(
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      // Author + Category + HD Badge Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (bundle.avatarUrl.isNotBlank()) {
          AsyncImage(
            model = bundle.avatarUrl,
            contentDescription = bundle.username,
            contentScale = ContentScale.Crop,
            modifier = Modifier
              .size(40.dp)
              .clip(CircleShape)
              .background(MaterialTheme.colorScheme.surfaceVariant),
          )
          Spacer(modifier = Modifier.width(10.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "@${bundle.username}",
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          if (bundle.fullName.isNotBlank()) {
            Text(
              text = bundle.fullName,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
        Surface(
          color = MaterialTheme.colorScheme.tertiaryContainer,
          shape = RoundedCornerShape(50),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Rounded.HighQuality,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.tertiary,
              modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = activeItem.qualityLabel,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
          }
        }
      }

      if (!bundle.note.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(10.dp))
        Surface(
          color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
          shape = MaterialTheme.shapes.small,
        ) {
          Text(
            text = bundle.note,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(10.dp),
          )
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      // Preview Thumbnail (tap to inspect full-screen!)
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .aspectRatio(if (activeItem.isVideo) 16f / 10f else 4f / 3f)
          .clip(MaterialTheme.shapes.medium)
          .background(MaterialTheme.colorScheme.surfaceVariant)
          .clickable {
            onOpenViewer(
              ViewerPayload(
                title = "@${bundle.username}",
                subtitle = bundle.category.label,
                mediaUri = activeItem.mediaUrl,
                isVideo = activeItem.isVideo,
                qualityLabel = activeItem.qualityLabel,
                caption = bundle.caption,
                isLocalSavedFile = false,
              )
            )
          },
      ) {
        AsyncImage(
          model = activeItem.thumbnailUrl,
          contentDescription = "Preview for @${bundle.username}",
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )

        // Category pill top-left
        Surface(
          color = Color.Black.copy(alpha = 0.65f),
          shape = RoundedCornerShape(50),
          modifier = Modifier
            .align(Alignment.TopStart)
            .padding(10.dp),
        ) {
          Text(
            text = if (bundle.items.size > 1) "${bundle.category.label} ${selectedIndex + 1}/${bundle.items.size}" else bundle.category.label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }

        if (activeItem.isVideo) {
          Box(
            modifier = Modifier
              .size(56.dp)
              .align(Alignment.Center)
              .background(Color.Black.copy(alpha = 0.6f), CircleShape)
              .border(1.5.dp, Color.White.copy(alpha = 0.8f), CircleShape),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Rounded.PlayArrow,
              contentDescription = "Play video preview",
              tint = Color.White,
              modifier = Modifier.size(32.dp),
            )
          }
        }
      }

      // Carousel Slide Strip
      if (bundle.items.size > 1) {
        Spacer(modifier = Modifier.height(10.dp))
        LazyRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          itemsIndexed(bundle.items) { index, item ->
            val isSelected = index == selectedIndex
            Box(
              modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(12.dp))
                .border(
                  width = if (isSelected) 2.5.dp else 1.dp,
                  color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                  shape = RoundedCornerShape(12.dp),
                )
                .clickable { selectedIndex = index },
            ) {
              AsyncImage(
                model = item.thumbnailUrl,
                contentDescription = "Slide ${index + 1}",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
              )
              if (item.isVideo) {
                Icon(
                  imageVector = Icons.Rounded.PlayArrow,
                  contentDescription = null,
                  tint = Color.White,
                  modifier = Modifier
                    .size(20.dp)
                    .align(Alignment.Center)
                    .background(Color.Black.copy(alpha = 0.5f), CircleShape),
                )
              }
            }
          }
        }
      }

      if (bundle.caption.isNotBlank()) {
        Spacer(modifier = Modifier.height(10.dp))
        Text(
          text = bundle.caption,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 3,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Spacer(modifier = Modifier.height(14.dp))

      // Primary Download Buttons
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        GradientActionButton(
          text = stringResource(R.string.btn_download_hd),
          icon = Icons.Rounded.Download,
          onClick = { onDownloadItem(activeItem) },
          modifier = Modifier
            .weight(1f)
            .testTag("download_hd_button"),
        )

        if (bundle.caption.isNotBlank()) {
          FilledTonalButton(
            onClick = { onCopyCaption(bundle.caption) },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.height(48.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.ContentCopy,
              contentDescription = stringResource(R.string.btn_copy_caption),
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Copy")
          }
        }
      }

      if (bundle.items.size > 1) {
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
          onClick = onDownloadAll,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        ) {
          Icon(Icons.Rounded.Collections, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text(stringResource(R.string.btn_download_all, bundle.items.size))
        }
      }
    }
  }
}

@Composable
private fun ActiveDownloadCard(
  task: ActiveDownloadTask,
  onDismiss: () -> Unit,
) {
  Card(
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      AsyncImage(
        model = task.thumbnailUrl,
        contentDescription = task.title,
        contentScale = ContentScale.Crop,
        modifier = Modifier
          .size(52.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(MaterialTheme.colorScheme.surfaceVariant),
      )
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = task.title,
          style = MaterialTheme.typography.titleMedium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(4.dp))
        when (task.status) {
          DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING -> {
            LinearProgressIndicator(
              progress = { task.progress },
              modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50)),
              color = MaterialTheme.colorScheme.primary,
              trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )
            Spacer(modifier = Modifier.height(4.dp))
            val pct = (task.progress * 100).toInt()
            val sizeText = if (task.totalBytes > 0) {
              "${formatFileSize(task.bytesDownloaded)} / ${formatFileSize(task.totalBytes)}"
            } else {
              formatFileSize(task.bytesDownloaded)
            }
            Text(
              text = "$pct% • $sizeText",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          DownloadStatus.COMPLETED -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "Saved in HD to Gallery",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.tertiary,
                fontWeight = FontWeight.SemiBold,
              )
            }
          }

          DownloadStatus.FAILED -> {
            Text(
              text = task.errorMessage ?: "Download failed",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.error,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }

      if (task.status == DownloadStatus.COMPLETED || task.status == DownloadStatus.FAILED) {
        IconButton(onClick = onDismiss) {
          Icon(Icons.Rounded.Close, contentDescription = "Dismiss task")
        }
      }
    }
  }
}

@Composable
private fun QuickGuideCard() {
  Card(
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(
      containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
    ),
    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = stringResource(R.string.how_to_title),
          style = MaterialTheme.typography.titleMedium,
        )
        AssistChip(
          onClick = {},
          label = {
            Text(
              text = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                "Android ${Build.VERSION.RELEASE} Ready"
              } else {
                "Universal Android"
              },
              style = MaterialTheme.typography.labelSmall,
            )
          },
          leadingIcon = {
            Icon(
              imageVector = Icons.Rounded.VerifiedUser,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
              tint = MaterialTheme.colorScheme.tertiary,
            )
          },
          colors = AssistChipDefaults.assistChipColors(
            containerColor = MaterialTheme.colorScheme.surface,
          ),
        )
      }
      Spacer(modifier = Modifier.height(8.dp))
      Text(
        text = stringResource(R.string.how_to_step1),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = stringResource(R.string.how_to_step2),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}
