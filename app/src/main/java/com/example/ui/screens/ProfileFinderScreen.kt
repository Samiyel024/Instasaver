package com.example.ui.screens

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AppPreferences
import com.example.model.ExtractedMediaBundle
import com.example.model.MediaCategory
import com.example.model.MediaItem
import com.example.model.ProfileLookupResult
import com.example.ui.components.GradientActionButton
import com.example.ui.components.ViewerPayload
import com.example.ui.components.formatCompactNumber
import com.example.viewmodel.ProfileUiState

@Composable
fun ProfileFinderScreen(
  query: String,
  profileState: ProfileUiState,
  preferences: AppPreferences,
  onQueryChange: (String) -> Unit,
  onLookupClick: () -> Unit,
  onDownloadItem: (ExtractedMediaBundle, MediaItem) -> Unit,
  onOpenViewer: (ViewerPayload) -> Unit,
  onToggleClipboard: (Boolean) -> Unit,
  onToggleOriginalHd: (Boolean) -> Unit,
  onClearHistory: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val keyboard = LocalSoftwareKeyboardController.current
  var showClearConfirm by remember { mutableStateOf(false) }

  if (showClearConfirm) {
    AlertDialog(
      onDismissRequest = { showClearConfirm = false },
      title = { Text("Clear Vault History?") },
      text = {
        Text("This clears the in-app download history list. Files already saved to your Gallery remain untouched.")
      },
      confirmButton = {
        TextButton(
          onClick = {
            showClearConfirm = false
            onClearHistory()
          }
        ) {
          Text("Clear", color = MaterialTheme.colorScheme.error)
        }
      },
      dismissButton = {
        TextButton(onClick = { showClearConfirm = false }) {
          Text("Cancel")
        }
      },
    )
  }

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
      item {
        Column {
          Text(
            text = stringResource(R.string.profile_finder_title),
            style = MaterialTheme.typography.headlineMedium,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = stringResource(R.string.profile_finder_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      // Username Search Card
      item {
        Card(
          shape = MaterialTheme.shapes.large,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            OutlinedTextField(
              value = query,
              onValueChange = onQueryChange,
              placeholder = { Text("Enter @username (e.g. natgeo)") },
              leadingIcon = {
                Icon(
                  imageVector = Icons.Rounded.AlternateEmail,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
              },
              trailingIcon = {
                if (query.isNotEmpty()) {
                  IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Clear username")
                  }
                }
              },
              singleLine = true,
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
              keyboardActions = KeyboardActions(
                onSearch = {
                  keyboard?.hide()
                  onLookupClick()
                }
              ),
              shape = MaterialTheme.shapes.medium,
              colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
              ),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_search_input"),
            )

            Spacer(modifier = Modifier.height(12.dp))

            GradientActionButton(
              text = "Fetch HD Profile Photo",
              icon = Icons.Rounded.Search,
              enabled = profileState !is ProfileUiState.Loading,
              onClick = {
                keyboard?.hide()
                onLookupClick()
              },
              modifier = Modifier
                .fillMaxWidth()
                .testTag("find_profile_button"),
            )
          }
        }
      }

      // Profile Result
      when (profileState) {
        is ProfileUiState.Idle -> Unit
        is ProfileUiState.Loading -> {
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
                CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 3.dp)
                Spacer(modifier = Modifier.width(14.dp))
                Text("Fetching HD profile photo & public grid…", style = MaterialTheme.typography.bodyMedium)
              }
            }
          }
        }

        is ProfileUiState.Error -> {
          item {
            Card(
              shape = MaterialTheme.shapes.large,
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.12f)),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Spacer(modifier = Modifier.width(12.dp))
                Text(profileState.message, style = MaterialTheme.typography.bodyMedium)
              }
            }
          }
        }

        is ProfileUiState.Success -> {
          item {
            ProfileResultCard(
              profile = profileState.profile,
              onSaveHdAvatar = {
                val dpBundle = ExtractedMediaBundle(
                  sourceUrl = "https://www.instagram.com/${profileState.profile.username}/",
                  identifier = profileState.profile.username,
                  category = MediaCategory.PROFILE_PHOTO,
                  username = profileState.profile.username,
                  fullName = profileState.profile.fullName,
                  avatarUrl = profileState.profile.hdAvatarUrl,
                  caption = profileState.profile.biography,
                  items = listOf(
                    MediaItem(
                      id = "dp_${profileState.profile.username}",
                      mediaUrl = profileState.profile.hdAvatarUrl,
                      thumbnailUrl = profileState.profile.hdAvatarUrl,
                      isVideo = false,
                      qualityLabel = "HD Profile Photo",
                    )
                  ),
                )
                onDownloadItem(dpBundle, dpBundle.items.first())
              },
              onDownloadPost = { bundle ->
                bundle.items.firstOrNull()?.let { onDownloadItem(bundle, it) }
              },
              onOpenViewer = onOpenViewer,
            )
          }
        }
      }

      // Settings & Universal Storage Info Card
      item {
        Card(
          shape = MaterialTheme.shapes.large,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Text(
              text = "Downloader Settings",
              style = MaterialTheme.typography.titleLarge,
            )
            Spacer(modifier = Modifier.height(12.dp))

            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("Smart Clipboard Detect", style = MaterialTheme.typography.titleMedium)
                Text(
                  "Show quick-fetch banner when an Instagram link is copied",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Spacer(modifier = Modifier.width(12.dp))
              Switch(
                checked = preferences.autoDetectClipboard,
                onCheckedChange = onToggleClipboard,
              )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outline)

            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("Always Original HD Quality", style = MaterialTheme.typography.titleMedium)
                Text(
                  "Prioritize highest bitrate MP4 & full-resolution JPEG",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Spacer(modifier = Modifier.width(12.dp))
              Switch(
                checked = preferences.preferOriginalHd,
                onCheckedChange = onToggleOriginalHd,
              )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outline)

            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Rounded.FolderOpen,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
              )
              Spacer(modifier = Modifier.width(10.dp))
              Column {
                Text("Gallery Save Folder", style = MaterialTheme.typography.titleMedium)
                Text(
                  text = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    "Pictures/InstaSaveHD & Movies/InstaSaveHD (Scoped MediaStore)"
                  } else {
                    "Pictures/InstaSaveHD & Movies/InstaSaveHD (Gallery Sync)"
                  },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedButton(
              onClick = { showClearConfirm = true },
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            ) {
              Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text("Clear In-App Download History")
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ProfileResultCard(
  profile: ProfileLookupResult,
  onSaveHdAvatar: () -> Unit,
  onDownloadPost: (ExtractedMediaBundle) -> Unit,
  onOpenViewer: (ViewerPayload) -> Unit,
) {
  Card(
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        AsyncImage(
          model = profile.hdAvatarUrl,
          contentDescription = "HD profile photo for @${profile.username}",
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .size(76.dp)
            .clip(CircleShape)
            .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
            .clickable {
              onOpenViewer(
                ViewerPayload(
                  title = "@${profile.username}",
                  subtitle = "HD Profile Photo",
                  mediaUri = profile.hdAvatarUrl,
                  isVideo = false,
                  qualityLabel = "Full-Res HD",
                  caption = profile.biography,
                  isLocalSavedFile = false,
                )
              )
            },
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
              text = "@${profile.username}",
              style = MaterialTheme.typography.titleLarge,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            if (profile.isVerified) {
              Spacer(modifier = Modifier.width(6.dp))
              Icon(
                imageVector = Icons.Rounded.Verified,
                contentDescription = "Verified account",
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(18.dp),
              )
            }
            if (profile.isPrivate) {
              Spacer(modifier = Modifier.width(6.dp))
              Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = "Private account",
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(16.dp),
              )
            }
          }
          if (profile.fullName.isNotBlank()) {
            Text(
              text = profile.fullName,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          if (profile.followersCount > 0 || profile.postsCount > 0) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = "${formatCompactNumber(profile.postsCount)} posts • ${formatCompactNumber(profile.followersCount)} followers",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.tertiary,
            )
          }
        }
      }

      if (profile.biography.isNotBlank()) {
        Spacer(modifier = Modifier.height(10.dp))
        Text(
          text = profile.biography,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 4,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Spacer(modifier = Modifier.height(14.dp))

      GradientActionButton(
        text = "Save HD Profile Photo",
        icon = Icons.Rounded.Download,
        onClick = onSaveHdAvatar,
        modifier = Modifier.fillMaxWidth(),
      )

      if (profile.recentMedia.isNotEmpty()) {
        Spacer(modifier = Modifier.height(16.dp))
        Text(
          text = "Recent Public Posts & Reels",
          style = MaterialTheme.typography.titleMedium,
        )
        Spacer(modifier = Modifier.height(10.dp))

        val rows = profile.recentMedia.chunked(3)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          rows.forEach { rowItems ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              rowItems.forEach { bundle ->
                val item = bundle.items.firstOrNull()
                if (item != null) {
                  Box(
                    modifier = Modifier
                      .weight(1f)
                      .aspectRatio(1f)
                      .clip(RoundedCornerShape(12.dp))
                      .background(MaterialTheme.colorScheme.surfaceVariant)
                      .clickable { onDownloadPost(bundle) },
                  ) {
                    AsyncImage(
                      model = item.thumbnailUrl,
                      contentDescription = "Post ${bundle.identifier}",
                      contentScale = ContentScale.Crop,
                      modifier = Modifier.fillMaxSize(),
                    )
                    if (item.isVideo) {
                      Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Video",
                        tint = Color.White,
                        modifier = Modifier
                          .size(22.dp)
                          .align(Alignment.TopEnd)
                          .padding(4.dp)
                          .background(Color.Black.copy(alpha = 0.55f), CircleShape),
                      )
                    }
                    Surface(
                      color = Color.Black.copy(alpha = 0.65f),
                      shape = CircleShape,
                      modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp),
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = "Download post",
                        tint = Color.White,
                        modifier = Modifier
                          .padding(5.dp)
                          .size(16.dp),
                      )
                    }
                  }
                }
              }
              repeat(3 - rowItems.size) {
                Spacer(modifier = Modifier.weight(1f))
              }
            }
          }
        }
      }
    }
  }
}
