package com.example.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.PersonSearch
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.model.ExtractedMediaBundle
import com.example.model.MediaItem
import com.example.ui.components.MediaViewerDialog
import com.example.ui.components.ViewerPayload
import com.example.ui.components.readClipboardText
import com.example.ui.screens.ProfileFinderScreen
import com.example.ui.screens.SaverScreen
import com.example.ui.screens.SavedVaultScreen
import com.example.viewmodel.InstaSaveViewModel

enum class AppDestination(
  val route: String,
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
) {
  SAVER(
    route = "saver",
    labelRes = R.string.nav_downloader,
    selectedIcon = Icons.Rounded.DownloadForOffline,
    unselectedIcon = Icons.Outlined.DownloadForOffline,
  ),
  VAULT(
    route = "vault",
    labelRes = R.string.nav_gallery,
    selectedIcon = Icons.Rounded.CollectionsBookmark,
    unselectedIcon = Icons.Outlined.CollectionsBookmark,
  ),
  PROFILE(
    route = "profile",
    labelRes = R.string.nav_profile_finder,
    selectedIcon = Icons.Rounded.PersonSearch,
    unselectedIcon = Icons.Outlined.PersonSearch,
  ),
}

@Composable
fun InstaSaveApp(
  viewModel: InstaSaveViewModel,
) {
  val context = LocalContext.current
  val windowInfo = LocalWindowInfo.current
  val navController = rememberNavController()
  val snackbarHostState = remember { SnackbarHostState() }

  val inputUrl by viewModel.inputUrl.collectAsStateWithLifecycle()
  val fetchState by viewModel.fetchState.collectAsStateWithLifecycle()
  val clipboardUrl by viewModel.clipboardUrl.collectAsStateWithLifecycle()
  val activeDownloads by viewModel.activeDownloads.collectAsStateWithLifecycle()
  val savedDownloads by viewModel.savedDownloads.collectAsStateWithLifecycle()
  val profileQuery by viewModel.profileQuery.collectAsStateWithLifecycle()
  val profileState by viewModel.profileState.collectAsStateWithLifecycle()
  val preferences by viewModel.preferences.collectAsStateWithLifecycle()

  var activeViewer by remember { mutableStateOf<ViewerPayload?>(null) }
  var pendingDownload by remember { mutableStateOf<Pair<ExtractedMediaBundle, MediaItem>?>(null) }
  var pendingDownloadAll by remember { mutableStateOf<ExtractedMediaBundle?>(null) }

  // Legacy Android 7-9 (API 24-28) write permission launcher (unused on Android 10+)
  val legacyStorageLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { _ ->
    // Even if denied, MediaDownloadManager safely falls back to app-scoped storage
    pendingDownload?.let { (bundle, item) ->
      viewModel.downloadItem(bundle, item)
      pendingDownload = null
    }
    pendingDownloadAll?.let { bundle ->
      viewModel.downloadAll(bundle)
      pendingDownloadAll = null
    }
  }

  val startDownloadWithCompatCheck: (ExtractedMediaBundle, MediaItem) -> Unit = { bundle, item ->
    if (viewModel.needsLegacyWritePermission()) {
      pendingDownload = bundle to item
      legacyStorageLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
    } else {
      viewModel.downloadItem(bundle, item)
    }
  }

  val startDownloadAllWithCompatCheck: (ExtractedMediaBundle) -> Unit = { bundle ->
    if (viewModel.needsLegacyWritePermission()) {
      pendingDownloadAll = bundle
      legacyStorageLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
    } else {
      viewModel.downloadAll(bundle)
    }
  }

  LaunchedEffect(windowInfo.isWindowFocused) {
    if (windowInfo.isWindowFocused) {
      viewModel.checkClipboardText(readClipboardText(context))
    }
  }

  LaunchedEffect(Unit) {
    viewModel.events.collect { msg ->
      snackbarHostState.showSnackbar(msg)
    }
  }

  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = navBackStackEntry?.destination?.route ?: AppDestination.SAVER.route

  val navigateTo: (AppDestination) -> Unit = { dest ->
    navController.navigate(dest.route) {
      popUpTo(navController.graph.findStartDestination().id) {
        saveState = true
      }
      launchSingleTop = true
      restoreState = true
    }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val isExpanded = maxWidth >= 840.dp

    Scaffold(
      containerColor = MaterialTheme.colorScheme.background,
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      bottomBar = {
        if (!isExpanded) {
          NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            windowInsets = WindowInsets.navigationBars,
          ) {
            AppDestination.entries.forEach { dest ->
              val selected = currentRoute == dest.route
              NavigationBarItem(
                selected = selected,
                onClick = { navigateTo(dest) },
                icon = {
                  val iconContent: @Composable () -> Unit = {
                    Icon(
                      imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                      contentDescription = stringResource(dest.labelRes),
                    )
                  }
                  if (dest == AppDestination.VAULT && savedDownloads.isNotEmpty()) {
                    BadgedBox(
                      badge = {
                        Badge { Text(savedDownloads.size.toString()) }
                      }
                    ) { iconContent() }
                  } else {
                    iconContent()
                  }
                },
                label = { Text(stringResource(dest.labelRes)) },
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding),
      ) {
        if (isExpanded) {
          NavigationRail(
            containerColor = MaterialTheme.colorScheme.surface,
          ) {
            AppDestination.entries.forEach { dest ->
              val selected = currentRoute == dest.route
              NavigationRailItem(
                selected = selected,
                onClick = { navigateTo(dest) },
                icon = {
                  Icon(
                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                    contentDescription = stringResource(dest.labelRes),
                  )
                },
                label = { Text(stringResource(dest.labelRes)) },
              )
            }
          }
        }

        NavHost(
          navController = navController,
          startDestination = AppDestination.SAVER.route,
          modifier = Modifier.weight(1f),
        ) {
          composable(AppDestination.SAVER.route) {
            SaverScreen(
              inputUrl = inputUrl,
              fetchState = fetchState,
              clipboardUrl = clipboardUrl,
              activeDownloads = activeDownloads,
              onInputChange = viewModel::updateInputUrl,
              onFetchClick = { viewModel.fetchMedia() },
              onAcceptClipboard = viewModel::acceptClipboardSuggestion,
              onDismissClipboard = viewModel::dismissClipboardSuggestion,
              onDownloadItem = startDownloadWithCompatCheck,
              onDownloadAll = startDownloadAllWithCompatCheck,
              onDismissDownloadTask = viewModel::dismissActiveTask,
              onOpenViewer = { activeViewer = it },
              onMessage = viewModel::notifyMessage,
            )
          }

          composable(AppDestination.VAULT.route) {
            SavedVaultScreen(
              downloads = savedDownloads,
              onDelete = viewModel::deleteSavedItem,
              onOpenViewer = { activeViewer = it },
              onGoToSaver = { navigateTo(AppDestination.SAVER) },
            )
          }

          composable(AppDestination.PROFILE.route) {
            ProfileFinderScreen(
              query = profileQuery,
              profileState = profileState,
              preferences = preferences,
              onQueryChange = viewModel::updateProfileQuery,
              onLookupClick = { viewModel.lookupProfile() },
              onDownloadItem = startDownloadWithCompatCheck,
              onOpenViewer = { activeViewer = it },
              onToggleClipboard = viewModel::setAutoDetectClipboard,
              onToggleOriginalHd = viewModel::setPreferOriginalHd,
              onClearHistory = viewModel::clearHistory,
            )
          }
        }
      }
    }
  }

  activeViewer?.let { payload ->
    MediaViewerDialog(
      payload = payload,
      onDismiss = { activeViewer = null },
      onMessage = viewModel::notifyMessage,
    )
  }
}
