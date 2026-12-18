package com.vplay.player.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.SubcomposeAsyncImage
import com.vplay.player.data.CodecSupportReport
import com.vplay.player.data.CodecSupportRepository
import com.vplay.player.data.PlayerPrefs
import com.vplay.player.data.VideoItem
import com.vplay.player.ui.theme.Amber
import com.vplay.player.ui.theme.Ink
import com.vplay.player.ui.theme.InkCard
import com.vplay.player.ui.theme.InkElevated
import com.vplay.player.ui.theme.InkOutline
import com.vplay.player.ui.theme.Mint
import com.vplay.player.ui.theme.TextMuted
import com.vplay.player.ui.theme.TextPrimary
import com.vplay.player.ui.theme.TextSecondary
import com.vplay.player.util.formatDate
import com.vplay.player.util.formatDuration
import com.vplay.player.util.formatSize
import com.vplay.player.util.resolutionBadge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

enum class SortOrder(val label: String) {
    NEWEST("Newest first"),
    NAME("Name (A–Z)"),
    DURATION("Longest first"),
    SIZE("Largest first"),
}

private data class FolderInfo(val name: String, val count: Int)

@Composable
fun LibraryScreen(
    prefs: PlayerPrefs,
    pendingExternalUri: Uri?,
    onExternalConsumed: () -> Unit,
    onOpen: (VideoItem, List<VideoItem>) -> Unit,
) {
    val context = LocalContext.current
    val viewModel: LibraryViewModel = viewModel()
    val ui by viewModel.state.collectAsStateWithLifecycle()

    val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_VIDEO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var permissionRequested by rememberSaveable { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasPermission = granted
        permissionRequested = true
    }

    // Re-check when returning from system settings.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = ContextCompat.checkSelfPermission(context, permission) ==
                    PackageManager.PERMISSION_GRANTED
                if (granted && !hasPermission) {
                    hasPermission = true
                    viewModel.refresh()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Handle videos opened from other apps (VIEW intents).
    LaunchedEffect(pendingExternalUri) {
        val uri = pendingExternalUri ?: return@LaunchedEffect
        val item = viewModel.resolveExternal(uri)
        onExternalConsumed()
        if (item != null) onOpen(item, listOf(item))
    }

    var searchActive by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf(SortOrder.NEWEST) }
    var gridMode by rememberSaveable { mutableStateOf(true) }
    var selectedFolder by rememberSaveable { mutableStateOf<String?>(null) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showCodecSupport by rememberSaveable { mutableStateOf(false) }
    var codecReport by remember { mutableStateOf<CodecSupportReport?>(null) }
    LaunchedEffect(showCodecSupport) {
        if (showCodecSupport && codecReport == null) {
            codecReport = withContext(Dispatchers.IO) {
                runCatching { CodecSupportRepository.collect() }.getOrNull()
            }
        }
    }

    val folders = remember(ui.videos) {
        ui.videos.groupBy { it.folderName }
            .map { (name, list) -> FolderInfo(name, list.size) }
            .sortedWith(compareByDescending<FolderInfo> { it.count }.thenBy { it.name.lowercase() })
    }
    LaunchedEffect(folders, selectedFolder) {
        if (selectedFolder != null && folders.none { it.name == selectedFolder }) {
            selectedFolder = null
        }
    }

    val filtered = remember(ui.videos, query, selectedFolder, sort) {
        val q = query.trim().lowercase()
        ui.videos.asSequence()
            .filter { video ->
                (selectedFolder == null || video.folderName == selectedFolder) &&
                    (q.isEmpty() || video.title.lowercase().contains(q) ||
                        video.fileName.lowercase().contains(q) ||
                        video.folderName.lowercase().contains(q))
            }
            .let { seq ->
                when (sort) {
                    SortOrder.NEWEST -> seq.sortedByDescending { it.dateAddedSec }
                    SortOrder.NAME -> seq.sortedBy { it.title.lowercase() }
                    SortOrder.DURATION -> seq.sortedByDescending { it.durationMs }
                    SortOrder.SIZE -> seq.sortedByDescending { it.sizeBytes }
                }
            }
            .toList()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            LibraryTopBar(
                videoCount = ui.videos.size,
                totalBytes = ui.videos.sumOf { it.sizeBytes },
                searchActive = searchActive,
                gridMode = gridMode,
                sort = sort,
                onSearchToggle = {
                    searchActive = !searchActive
                    if (!searchActive) query = ""
                },
                onSortChange = { sort = it },
                onViewToggle = { gridMode = !gridMode },
                onSettings = { showSettings = true },
            )

            AnimatedVisibility(visible = searchActive && hasPermission) {
                SearchField(
                    query = query,
                    onQueryChange = { query = it },
                    onClose = {
                        query = ""
                        searchActive = false
                    },
                )
            }

            when {
                !hasPermission -> PermissionContent(
                    canOpenSettings = permissionRequested,
                    onGrant = { permissionLauncher.launch(permission) },
                    onOpenSettings = {
                        val intent = Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null),
                        )
                        context.startActivity(intent)
                    },
                )

                ui.loading && ui.videos.isEmpty() -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = Mint, strokeWidth = 3.dp)
                        Spacer(Modifier.height(14.dp))
                        Text("Scanning your videos…", color = TextSecondary, fontSize = 14.sp)
                    }
                }

                else -> LibraryContent(
                    videos = ui.videos,
                    filtered = filtered,
                    folders = folders,
                    selectedFolder = selectedFolder,
                    query = query,
                    gridMode = gridMode,
                    loading = ui.loading,
                    error = ui.error,
                    prefs = prefs,
                    onSelectFolder = { selectedFolder = it },
                    onOpen = { video -> onOpen(video, filtered.ifEmpty { listOf(video) }) },
                    onRetry = { viewModel.refresh() },
                )
            }
        }
    }

    if (showSettings) {
        LibrarySettingsSheet(
            prefs = prefs,
            onDismiss = { showSettings = false },
            onOpenCodecSupport = {
                showSettings = false
                showCodecSupport = true
            },
        )
    }
    if (showCodecSupport) {
        CodecSupportSheet(
            report = codecReport,
            onDismiss = { showCodecSupport = false },
        )
    }
}

@Composable
private fun LibraryTopBar(
    videoCount: Int,
    totalBytes: Long,
    searchActive: Boolean,
    gridMode: Boolean,
    sort: SortOrder,
    onSearchToggle: () -> Unit,
    onSortChange: (SortOrder) -> Unit,
    onViewToggle: () -> Unit,
    onSettings: () -> Unit,
) {
    var sortMenuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Mint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = Mint,
                modifier = Modifier.size(26.dp),
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "VPlay",
                color = TextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.2.sp,
            )
            val subtitle = if (videoCount > 0) {
                "$videoCount videos · ${formatSize(totalBytes)}"
            } else {
                "Your videos, your player"
            }
            Text(
                text = subtitle,
                color = TextSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onSearchToggle) {
            Icon(
                imageVector = if (searchActive) Icons.Rounded.Close else Icons.Rounded.Search,
                contentDescription = if (searchActive) "Close search" else "Search videos",
                tint = TextPrimary,
            )
        }
        Box {
            IconButton(onClick = { sortMenuOpen = true }) {
                Icon(Icons.Rounded.Sort, contentDescription = "Sort", tint = TextPrimary)
            }
            DropdownMenu(
                expanded = sortMenuOpen,
                onDismissRequest = { sortMenuOpen = false },
                containerColor = InkElevated,
            ) {
                SortOrder.entries.forEach { order ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                order.label,
                                color = if (order == sort) Mint else TextPrimary,
                            )
                        },
                        leadingIcon = {
                            if (order == sort) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = Mint)
                            }
                        },
                        onClick = {
                            onSortChange(order)
                            sortMenuOpen = false
                        },
                    )
                }
            }
        }
        IconButton(onClick = onViewToggle) {
            Icon(
                imageVector = if (gridMode) Icons.Rounded.ViewList else Icons.Rounded.GridView,
                contentDescription = if (gridMode) "Switch to list view" else "Switch to grid view",
                tint = TextPrimary,
            )
        }
        IconButton(onClick = onSettings) {
            Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = TextPrimary)
        }
    }
}

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .focusRequester(focusRequester),
        placeholder = { Text("Search title, file or folder", color = TextMuted) },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = TextSecondary) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = TextSecondary)
                }
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onClose() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
            focusedBorderColor = Mint,
            unfocusedBorderColor = InkOutline,
            cursorColor = Mint,
            focusedContainerColor = InkCard,
            unfocusedContainerColor = InkCard,
        ),
    )
}

@Composable
private fun PermissionContent(
    canOpenSettings: Boolean,
    onGrant: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(CircleShape)
                .background(Mint.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.VideoLibrary,
                contentDescription = null,
                tint = Mint,
                modifier = Modifier.size(46.dp),
            )
        }
        Spacer(Modifier.height(24.dp))
        Text(
            text = "Your videos, on your device",
            color = TextPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "VPlay needs access to the videos stored on this device so it can show them in your library. Nothing is uploaded anywhere.",
            color = TextSecondary,
            fontSize = 14.sp,
            lineHeight = 20.sp,
        )
        Spacer(Modifier.height(26.dp))
        Button(
            onClick = onGrant,
            colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Color(0xFF042F2E)),
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(horizontal = 28.dp, vertical = 14.dp),
        ) {
            Text("Allow video access", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        }
        if (canOpenSettings) {
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = onOpenSettings) {
                Text("Didn't get a prompt? Open app settings", color = Mint, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun LibraryContent(
    videos: List<VideoItem>,
    filtered: List<VideoItem>,
    folders: List<FolderInfo>,
    selectedFolder: String?,
    query: String,
    gridMode: Boolean,
    loading: Boolean,
    error: String?,
    prefs: PlayerPrefs,
    onSelectFolder: (String?) -> Unit,
    onOpen: (VideoItem) -> Unit,
    onRetry: () -> Unit,
) {
    if (videos.isEmpty() && !loading) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Movie,
                contentDescription = null,
                tint = TextMuted,
                modifier = Modifier.size(56.dp),
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = if (error != null) "Couldn't read your videos" else "No videos yet",
                color = TextPrimary,
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = error ?: "Copy or download a video onto this device, then pull down to refresh.",
                color = TextSecondary,
                fontSize = 14.sp,
                lineHeight = 20.sp,
            )
            Spacer(Modifier.height(20.dp))
            TextButton(onClick = onRetry) {
                Text("Scan again", color = Mint, fontWeight = FontWeight.SemiBold)
            }
        }
        return
    }

    LazyVerticalGrid(
        columns = if (gridMode) GridCells.Adaptive(minSize = 168.dp) else GridCells.Fixed(1),
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .imePadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (folders.size > 1) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    item {
                        FolderPill(
                            label = "All",
                            count = videos.size,
                            selected = selectedFolder == null,
                            onClick = { onSelectFolder(null) },
                        )
                    }
                    items(folders, key = { it.name }) { folder ->
                        FolderPill(
                            label = folder.name,
                            count = folder.count,
                            selected = selectedFolder == folder.name,
                            onClick = { onSelectFolder(folder.name) },
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 64.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SearchOff,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.size(44.dp),
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = if (query.isNotBlank()) "No videos match \"$query\"" else "Nothing in this folder",
                        color = TextSecondary,
                        fontSize = 14.sp,
                    )
                }
            }
        } else {
            items(filtered, key = { it.key }) { video ->
                if (gridMode) {
                    VideoGridCard(video = video, prefs = prefs, onClick = { onOpen(video) })
                } else {
                    VideoListCard(video = video, prefs = prefs, onClick = { onOpen(video) })
                }
            }
        }

        if (loading) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Mint, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                }
            }
        }
    }
}

@Composable
private fun FolderPill(label: String, count: Int, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) Mint else InkCard,
        contentColor = if (selected) Color(0xFF042F2E) else TextSecondary,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (label == "All") {
                Icon(Icons.Rounded.GridView, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
            } else {
                Icon(Icons.Rounded.Folder, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = "$label  ·  $count",
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun VideoGridCard(video: VideoItem, prefs: PlayerPrefs, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(bottom = 2.dp),
    ) {
        VideoThumbnail(
            video = video,
            prefs = prefs,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f),
            badge = resolutionBadge(video.width, video.height),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = video.title,
            color = TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 18.sp,
        )
        Spacer(Modifier.height(3.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = formatSize(video.sizeBytes),
                color = TextSecondary,
                fontSize = 12.sp,
            )
            Text("  ·  ", color = TextMuted, fontSize = 12.sp)
            Text(
                text = video.folderName,
                color = TextSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun VideoListCard(video: VideoItem, prefs: PlayerPrefs, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(InkElevated)
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VideoThumbnail(
            video = video,
            prefs = prefs,
            modifier = Modifier
                .width(150.dp)
                .aspectRatio(16f / 9f),
            badge = resolutionBadge(video.width, video.height),
            compact = true,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = video.title,
                color = TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 20.sp,
            )
            Spacer(Modifier.height(5.dp))
            val meta = buildList {
                if (video.durationMs > 0) add(formatDuration(video.durationMs))
                if (video.width > 0) add("${video.width}×${video.height}")
                add(formatSize(video.sizeBytes))
            }.joinToString("  ·  ")
            Text(
                text = meta,
                color = TextSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            val sub = listOfNotNull(
                video.folderName.takeIf { it.isNotBlank() },
                formatDate(video.dateAddedSec).takeIf { it.isNotBlank() },
            ).joinToString("  ·  ")
            Text(
                text = sub,
                color = TextMuted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun VideoThumbnail(
    video: VideoItem,
    prefs: PlayerPrefs,
    modifier: Modifier = Modifier,
    badge: String = "",
    compact: Boolean = false,
) {
    val fraction = prefs.resumeFraction(video.key, video.durationMs)
    val durationBadge = if (video.durationMs > 0) formatDuration(video.durationMs) else ""
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(if (compact) 11.dp else 14.dp))
            .background(InkCard),
    ) {
        SubcomposeAsyncImage(
            model = video.uri,
            contentDescription = video.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
            loading = {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(InkCard),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Movie,
                        contentDescription = null,
                        tint = TextMuted.copy(alpha = 0.55f),
                        modifier = Modifier.size(if (compact) 26.dp else 34.dp),
                    )
                }
            },
            error = {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(InkCard),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Movie,
                        contentDescription = null,
                        tint = TextMuted.copy(alpha = 0.55f),
                        modifier = Modifier.size(if (compact) 26.dp else 34.dp),
                    )
                }
            },
        )

        // Soft bottom scrim keeps the duration legible over bright frames.
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(if (compact) 26.dp else 34.dp)
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)),
                    ),
                ),
        )

        if (badge.isNotBlank() && !compact) {
            Surface(
                color = Color.Black.copy(alpha = 0.62f),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(7.dp),
            ) {
                Text(
                    text = badge,
                    color = TextPrimary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }

        if (durationBadge.isNotBlank()) {
            Surface(
                color = Color.Black.copy(alpha = 0.72f),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp),
            ) {
                Text(
                    text = durationBadge,
                    color = TextPrimary,
                    fontSize = if (compact) 10.sp else 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }

        if (fraction > 0f) {
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(3.dp),
                color = Mint,
                trackColor = Color.White.copy(alpha = 0.16f),
                gapSize = 0.dp,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LibrarySettingsSheet(
    prefs: PlayerPrefs,
    onDismiss: () -> Unit,
    onOpenCodecSupport: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = InkElevated,
        contentColor = TextPrimary,
        dragHandle = { androidx.compose.material3.BottomSheetDefaults.DragHandle(color = InkOutline) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
        ) {
            Text(
                text = "Playback settings",
                color = TextPrimary,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(14.dp))

            SettingSwitchRow(
                title = "Resume where you left off",
                subtitle = "Pick up each video from your last position",
                checked = prefs.autoResume,
                onChange = { prefs.updateAutoResume(it) },
            )
            SettingSwitchRow(
                title = "Show resume notice",
                subtitle = "Briefly show the restored position when a video opens",
                checked = prefs.resumeNotice,
                enabled = prefs.autoResume,
                onChange = { prefs.updateResumeNotice(it) },
            )
            SettingSwitchRow(
                title = "Software decoder",
                subtitle = "Prefer CPU video and FFmpeg audio decoding. E-AC-3, AC-3, DTS and TrueHD use FFmpeg automatically when no hardware decoder exists",
                checked = prefs.softwareDecoder,
                onChange = { prefs.updateSoftwareDecoder(it) },
            )

            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = InkOutline)
            Spacer(Modifier.height(16.dp))

            Text("Default playback speed", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(
                "Applied when a video starts. You can still change it while watching.",
                color = TextSecondary,
                fontSize = 12.sp,
                lineHeight = 17.sp,
            )
            Spacer(Modifier.height(10.dp))
            val speeds = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                speeds.forEach { speed ->
                    val selected = kotlin.math.abs(prefs.defaultSpeed - speed) < 0.001f
                    Surface(
                        onClick = { prefs.updateDefaultSpeed(speed) },
                        shape = RoundedCornerShape(50),
                        color = if (selected) Mint else InkCard,
                        contentColor = if (selected) Color(0xFF042F2E) else TextPrimary,
                    ) {
                        Text(
                            text = com.vplay.player.util.formatSpeed(speed),
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            HorizontalDivider(color = InkOutline)
            Spacer(Modifier.height(14.dp))

            Text("Device", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Surface(
                onClick = onOpenCodecSupport,
                shape = RoundedCornerShape(12.dp),
                color = InkCard,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Memory,
                        contentDescription = null,
                        tint = Mint,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Codec support",
                            color = TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "See which video and audio codecs this phone can decode",
                            color = TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = TextMuted,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = InkOutline)
            Spacer(Modifier.height(10.dp))

            TextButton(
                onClick = { prefs.clearAllProgress() },
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
            ) {
                Text("Clear all watch progress", color = Amber, fontWeight = FontWeight.SemiBold)
            }

            Spacer(Modifier.height(4.dp))
            Text(
                text = "VPlay 1.0  ·  Media3 ExoPlayer + FFmpeg",
                color = TextMuted,
                fontSize = 11.sp,
            )
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                color = if (enabled) TextPrimary else TextMuted,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = if (enabled) TextSecondary else TextMuted.copy(alpha = 0.7f),
                fontSize = 12.sp,
                lineHeight = 17.sp,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF042F2E),
                checkedTrackColor = Mint,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = InkCard,
                uncheckedBorderColor = InkOutline,
            ),
        )
    }
}
