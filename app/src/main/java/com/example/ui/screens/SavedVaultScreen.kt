package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.DownloadedMediaEntity
import com.example.model.MediaCategory
import com.example.ui.components.GradientActionButton
import com.example.ui.components.ViewerPayload
import com.example.ui.components.formatFileSize
import com.example.ui.components.shareSavedMedia

private enum class VaultFilter(val label: String) {
  ALL("All"),
  REELS("Reels"),
  POSTS("Posts"),
  STORIES("Stories"),
  PROFILE("Profile HD"),
}

@Composable
fun SavedVaultScreen(
  downloads: List<DownloadedMediaEntity>,
  onDelete: (DownloadedMediaEntity) -> Unit,
  onOpenViewer: (ViewerPayload) -> Unit,
  onGoToSaver: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var activeFilter by remember { mutableStateOf(VaultFilter.ALL) }
  var searchQuery by remember { mutableStateOf("") }

  val filtered = remember(downloads, activeFilter, searchQuery) {
    downloads.filter { item ->
      val matchesFilter = when (activeFilter) {
        VaultFilter.ALL -> true
        VaultFilter.REELS -> item.category == MediaCategory.REEL.name
        VaultFilter.POSTS -> item.category == MediaCategory.POST.name || item.category == MediaCategory.CAROUSEL.name
        VaultFilter.STORIES -> item.category == MediaCategory.STORY.name
        VaultFilter.PROFILE -> item.category == MediaCategory.PROFILE_PHOTO.name
      }
      val matchesSearch = searchQuery.isBlank() ||
        item.username.contains(searchQuery, ignoreCase = true) ||
        item.caption.contains(searchQuery, ignoreCase = true)
      matchesFilter && matchesSearch
    }
  }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 960.dp)
        .padding(horizontal = 16.dp),
    ) {
      Spacer(modifier = Modifier.height(14.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column {
          Text(
            text = "Saved HD Vault",
            style = MaterialTheme.typography.headlineMedium,
          )
          Text(
            text = "${downloads.size} item${if (downloads.size == 1) "" else "s"} stored in Gallery",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      if (downloads.isNotEmpty()) {
        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          placeholder = { Text("Filter by @username or caption…") },
          leadingIcon = {
            Icon(Icons.Rounded.Search, contentDescription = null)
          },
          trailingIcon = {
            if (searchQuery.isNotEmpty()) {
              IconButton(onClick = { searchQuery = "" }) {
                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
              }
            }
          },
          singleLine = true,
          shape = MaterialTheme.shapes.medium,
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
          ),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("vault_search_input"),
        )

        Spacer(modifier = Modifier.height(10.dp))
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        VaultFilter.entries.forEach { filter ->
          FilterChip(
            selected = activeFilter == filter,
            onClick = { activeFilter = filter },
            label = { Text(filter.label) },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
              selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
          )
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      if (filtered.isEmpty()) {
        VaultEmptyState(
          hasAnyDownloads = downloads.isNotEmpty(),
          onGoToSaver = onGoToSaver,
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
        )
      } else {
        LazyVerticalGrid(
          columns = GridCells.Adaptive(minSize = 165.dp),
          contentPadding = PaddingValues(bottom = 24.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier.weight(1f),
        ) {
          items(filtered, key = { it.id }) { entity ->
            SavedMediaCard(
              item = entity,
              onClick = {
                onOpenViewer(
                  ViewerPayload(
                    title = "@${entity.username}",
                    subtitle = formatFileSize(entity.fileSizeBytes),
                    mediaUri = entity.contentUri,
                    isVideo = entity.isVideo,
                    qualityLabel = entity.qualityLabel,
                    caption = entity.caption,
                    isLocalSavedFile = true,
                  )
                )
              },
              onShare = {
                shareSavedMedia(context, entity.contentUri, entity.isVideo, entity.caption)
              },
              onDelete = { onDelete(entity) },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun SavedMediaCard(
  item: DownloadedMediaEntity,
  onClick: () -> Unit,
  onShare: () -> Unit,
  onDelete: () -> Unit,
) {
  Card(
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onClick)
      .testTag("saved_item_card"),
  ) {
    Column {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .aspectRatio(0.95f)
          .background(MaterialTheme.colorScheme.surfaceVariant),
      ) {
        AsyncImage(
          model = item.thumbnailUrl.ifBlank { item.contentUri },
          contentDescription = "@${item.username} saved media",
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )

        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(
              Brush.verticalGradient(
                listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))
              )
            ),
        )

        Surface(
          color = Color.Black.copy(alpha = 0.65f),
          shape = RoundedCornerShape(50),
          modifier = Modifier
            .align(Alignment.TopStart)
            .padding(8.dp),
        ) {
          Text(
            text = formatFileSize(item.fileSizeBytes),
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
          )
        }

        if (item.isVideo) {
          Box(
            modifier = Modifier
              .size(40.dp)
              .align(Alignment.Center)
              .background(Color.Black.copy(alpha = 0.55f), CircleShape),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Rounded.PlayArrow,
              contentDescription = "Play saved video",
              tint = Color.White,
              modifier = Modifier.size(24.dp),
            )
          }
        }

        Text(
          text = "@${item.username}",
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
          color = Color.White,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier
            .align(Alignment.BottomStart)
            .padding(10.dp),
        )
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = item.qualityLabel,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.tertiary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier
            .weight(1f)
            .padding(start = 8.dp),
        )
        IconButton(onClick = onShare) {
          Icon(
            imageVector = Icons.Rounded.Share,
            contentDescription = stringResource(R.string.btn_share),
            modifier = Modifier.size(20.dp),
          )
        }
        IconButton(onClick = onDelete) {
          Icon(
            imageVector = Icons.Rounded.DeleteOutline,
            contentDescription = stringResource(R.string.btn_delete),
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(20.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun VaultEmptyState(
  hasAnyDownloads: Boolean,
  onGoToSaver: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.padding(24.dp),
    verticalArrangement = Arrangement.Center,
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Image(
      painter = painterResource(id = R.drawable.img_empty_vault),
      contentDescription = "Empty vault illustration",
      contentScale = ContentScale.Crop,
      modifier = Modifier
        .fillMaxWidth(0.75f)
        .aspectRatio(4f / 3f)
        .clip(MaterialTheme.shapes.large),
    )
    Spacer(modifier = Modifier.height(18.dp))
    Text(
      text = if (hasAnyDownloads) "No matching items" else stringResource(R.string.empty_vault_title),
      style = MaterialTheme.typography.headlineSmall,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = if (hasAnyDownloads) {
        "Try clearing the search query or selecting another filter."
      } else {
        stringResource(R.string.empty_vault_subtitle)
      },
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
    if (!hasAnyDownloads) {
      Spacer(modifier = Modifier.height(18.dp))
      GradientActionButton(
        text = "Download First Reel or Photo",
        icon = Icons.Rounded.Download,
        onClick = onGoToSaver,
      )
    }
  }
}
