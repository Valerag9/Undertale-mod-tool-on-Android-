package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.InspectorTarget
import com.example.ui.UnderModUiState
import com.example.ui.UnderModViewModel
import com.example.ui.WorkbenchTab
import com.example.ui.screens.AssetsExplorerScreen
import com.example.ui.screens.BackgroundInspectorScreen
import com.example.ui.screens.ChunkHexInspectorScreen
import com.example.ui.screens.CodeExplorerScreen
import com.example.ui.screens.CodeInspectorScreen
import com.example.ui.screens.FontInspectorScreen
import com.example.ui.screens.ObjectInspectorScreen
import com.example.ui.screens.OverviewChunksScreen
import com.example.ui.screens.RoomInspectorScreen
import com.example.ui.screens.ScriptsConsoleScreen
import com.example.ui.screens.SoundInspectorScreen
import com.example.ui.screens.SpriteInspectorScreen
import com.example.ui.screens.StringInspectorScreen
import com.example.ui.screens.TextureInspectorScreen
import com.example.ui.screens.WelcomeScreen
import com.example.ui.theme.BytecodeCyan
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.SaveGold
import com.example.ui.theme.SoulCrimson
import com.example.ui.theme.UnderModTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            UnderModTheme {
                UnderModAppRoot()
            }
        }
    }
}

@Composable
private fun UnderModAppRoot(vm: UnderModViewModel = viewModel()) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val playingAudioId by vm.audioPlayer.playingAudioId.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    // Zero-permission SAF launchers & Android Photo Picker
    val openDataWinLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) vm.loadFromUri(context, uri)
    }

    val saveDataWinLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) vm.saveDataWinToUri(context, uri)
    }

    val exportPngLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        if (uri != null) vm.completePngExport(context, uri)
    }

    val exportAudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/*")
    ) { uri ->
        if (uri != null) vm.completeAudioExport(context, uri)
    }

    val replaceTexturePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) vm.replaceTextureFromUri(context, uri)
    }

    LaunchedEffect(state.statusBanner, state.errorMessage) {
        val msg = state.errorMessage ?: state.statusBanner
        if (msg != null && state.data != null) {
            snackbarHostState.showSnackbar(msg)
            vm.dismissBanner()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(ObsidianBg)) {
        val loaded = state.data
        if (loaded == null) {
            WelcomeScreen(
                onOpenFile = { openDataWinLauncher.launch(arrayOf("*/*")) },
                onOpenDemo = { vm.loadDemoSandbox() },
                errorMessage = state.errorMessage,
                onDismissError = { vm.dismissBanner() }
            )
        } else {
            val target = state.inspectorTarget
            if (target != null) {
                RenderInspector(
                    target = target,
                    state = state,
                    playingAudioId = playingAudioId,
                    vm = vm,
                    onLaunchPngExport = { suggested, bytes ->
                        vm.stagePngExport(suggested, bytes)
                        exportPngLauncher.launch(suggested)
                    },
                    onLaunchAudioExport = { suggested, bytes ->
                        vm.stageAudioExport(suggested, bytes)
                        exportAudioLauncher.launch(suggested)
                    },
                    onLaunchReplaceTexture = { texIdx ->
                        vm.prepareTextureReplacement(texIdx)
                        replaceTexturePicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                )
            } else {
                WorkbenchShell(
                    state = state,
                    snackbarHostState = snackbarHostState,
                    onSelectTab = vm::selectTab,
                    onOpenOther = { openDataWinLauncher.launch(arrayOf("*/*")) },
                    onSaveDataWin = {
                        val suggested = if (loaded.sourceFileName.endsWith(".win") ||
                            loaded.sourceFileName.endsWith(".droid") ||
                            loaded.sourceFileName.endsWith(".unx") ||
                            loaded.sourceFileName.endsWith(".ios")
                        ) {
                            "mod_${loaded.sourceFileName}"
                        } else {
                            "data_mod.win"
                        }
                        saveDataWinLauncher.launch(suggested)
                    },
                    onCloseProject = vm::closeProject,
                    vm = vm
                )
            }
        }

        // Loading Overlay
        AnimatedVisibility(visible = state.isLoading, modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xCC0B0C10)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ObsidianSurfaceElevated,
                    border = BorderStroke(1.dp, ObsidianOutline)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 28.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = SoulCrimson)
                        Text(
                            text = state.loadingMessage.ifBlank { "Обработка…" },
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WorkbenchShell(
    state: UnderModUiState,
    snackbarHostState: SnackbarHostState,
    onSelectTab: (WorkbenchTab) -> Unit,
    onOpenOther: () -> Unit,
    onSaveDataWin: () -> Unit,
    onCloseProject: () -> Unit,
    vm: UnderModViewModel
) {
    val data = state.data ?: return
    val navItems = listOf(
        Triple(WorkbenchTab.OVERVIEW, stringResource(R.string.nav_overview), Icons.Filled.Memory),
        Triple(WorkbenchTab.ASSETS, stringResource(R.string.nav_assets), Icons.Filled.Layers),
        Triple(WorkbenchTab.CODE, stringResource(R.string.nav_code), Icons.Filled.Code),
        Triple(WorkbenchTab.SCRIPTS, stringResource(R.string.nav_scripts), Icons.Filled.Terminal)
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = ObsidianBg,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = ObsidianSurface),
                    title = {
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = data.generalInfo?.displayName?.ifBlank { data.sourceFileName } ?: data.sourceFileName,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (data.hasUnsavedChanges) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(SoulCrimson)
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = data.sourceFileName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                                if (data.isDemoSandbox) {
                                    Surface(
                                        color = BytecodeCyan.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(4.dp)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.badge_demo),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = BytecodeCyan,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                if (data.hasUnsavedChanges) {
                                    Surface(
                                        color = SaveGold.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(4.dp)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.badge_modified),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SaveGold,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = onSaveDataWin,
                            modifier = Modifier.testTag("save_data_win_button")
                        ) {
                            Icon(
                                Icons.Filled.Save,
                                contentDescription = stringResource(R.string.action_save_export),
                                tint = if (data.hasUnsavedChanges) SoulCrimson else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(
                            onClick = onOpenOther,
                            modifier = Modifier.testTag("open_other_button")
                        ) {
                            Icon(Icons.Filled.FolderOpen, contentDescription = stringResource(R.string.action_open_other))
                        }
                        IconButton(
                            onClick = onCloseProject,
                            modifier = Modifier.testTag("close_project_button")
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_close_project))
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = ObsidianSurface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        navItems.forEach { (tab, label, icon) ->
                            val selected = state.selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { onSelectTab(tab) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = SoulCrimson,
                                    selectedTextColor = SoulCrimson,
                                    indicatorColor = SoulCrimson.copy(alpha = 0.16f)
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = ObsidianSurface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(Modifier.height(8.dp))
                        navItems.forEach { (tab, label, icon) ->
                            val selected = state.selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { onSelectTab(tab) },
                                modifier = Modifier.testTag("rail_${tab.name.lowercase()}"),
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = SoulCrimson,
                                    selectedTextColor = SoulCrimson,
                                    indicatorColor = SoulCrimson.copy(alpha = 0.16f)
                                )
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (state.selectedTab) {
                        WorkbenchTab.OVERVIEW -> OverviewChunksScreen(
                            data = data,
                            onApplyGen8 = vm::updateGeneralInfo,
                            onInspectChunkHex = { idx -> vm.openInspector(InspectorTarget.ChunkHex(idx)) }
                        )
                        WorkbenchTab.ASSETS -> AssetsExplorerScreen(
                            data = data,
                            selectedCategory = state.selectedAssetCategory,
                            searchQuery = state.assetSearchQuery,
                            onSelectCategory = vm::selectAssetCategory,
                            onSearchChange = vm::updateAssetSearch,
                            onOpenInspector = vm::openInspector
                        )
                        WorkbenchTab.CODE -> CodeExplorerScreen(
                            data = data,
                            selectedSubTab = state.selectedCodeSubTab,
                            searchQuery = state.codeSearchQuery,
                            onSelectSubTab = vm::selectCodeSubTab,
                            onSearchChange = vm::updateCodeSearch,
                            onOpenCode = { codeIdx -> vm.openInspector(InspectorTarget.CodeBlock(codeIdx)) }
                        )
                        WorkbenchTab.SCRIPTS -> ScriptsConsoleScreen(
                            consoleLogs = state.consoleLogs,
                            onRunScript = vm::runBuiltinScript,
                            onClearConsole = vm::clearConsole
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RenderInspector(
    target: InspectorTarget,
    state: UnderModUiState,
    playingAudioId: Int?,
    vm: UnderModViewModel,
    onLaunchPngExport: (String, ByteArray) -> Unit,
    onLaunchAudioExport: (String, ByteArray) -> Unit,
    onLaunchReplaceTexture: (Int) -> Unit
) {
    val data = state.data ?: return
    val context = LocalContext.current

    when (target) {
        is InspectorTarget.ChunkHex -> {
            val chunk = data.chunks.getOrNull(target.chunkIndex)
            if (chunk != null) ChunkHexInspectorScreen(chunk, onBack = vm::closeInspector)
            else vm.closeInspector()
        }
        is InspectorTarget.CodeBlock -> {
            val code = data.codeEntries.getOrNull(target.codeIndex)
            if (code != null) CodeInspectorScreen(code, data, onBack = vm::closeInspector)
            else vm.closeInspector()
        }
        is InspectorTarget.Sprite -> {
            val spr = data.sprites.getOrNull(target.spriteIndex)
            if (spr != null) {
                SpriteInspectorScreen(
                    sprite = spr,
                    data = data,
                    onBack = vm::closeInspector,
                    onSaveSprite = { ox, oy, l, r, t, b ->
                        vm.updateSprite(spr.index, ox, oy, l, r, t, b)
                    },
                    onExportFramePng = onLaunchPngExport
                )
            } else vm.closeInspector()
        }
        is InspectorTarget.Texture -> {
            val tex = data.textures.getOrNull(target.textureIndex)
            if (tex != null) {
                TextureInspectorScreen(
                    texture = tex,
                    data = data,
                    onBack = vm::closeInspector,
                    onExportPng = onLaunchPngExport,
                    onReplacePng = { onLaunchReplaceTexture(tex.index) }
                )
            } else vm.closeInspector()
        }
        is InspectorTarget.StringItem -> {
            val s = data.strings.getOrNull(target.stringIndex)
            if (s != null) {
                StringInspectorScreen(
                    str = s,
                    onBack = vm::closeInspector,
                    onSaveString = { newVal -> vm.updateString(s.index, newVal) }
                )
            } else vm.closeInspector()
        }
        is InspectorTarget.Sound -> {
            val snd = data.sounds.getOrNull(target.soundIndex)
            if (snd != null) {
                SoundInspectorScreen(
                    sound = snd,
                    data = data,
                    isPlayingThis = playingAudioId == snd.audioId,
                    onBack = vm::closeInspector,
                    onTogglePlay = { vm.toggleAudioPlayback(context, snd.audioId) },
                    onSaveSound = { vol, pitch -> vm.updateSound(snd.index, vol, pitch) },
                    onExportAudio = onLaunchAudioExport
                )
            } else vm.closeInspector()
        }
        is InspectorTarget.ObjectItem -> {
            val obj = data.objects.getOrNull(target.objectIndex)
            if (obj != null) {
                ObjectInspectorScreen(
                    obj = obj,
                    data = data,
                    onBack = vm::closeInspector,
                    onSaveObject = { vis, sol, per, depth ->
                        vm.updateObject(obj.index, vis, sol, per, depth)
                    }
                )
            } else vm.closeInspector()
        }
        is InspectorTarget.Room -> {
            val room = data.rooms.getOrNull(target.roomIndex)
            if (room != null) {
                RoomInspectorScreen(
                    room = room,
                    data = data,
                    onBack = vm::closeInspector,
                    onSaveRoom = { w, h, spd, per, bg ->
                        vm.updateRoom(room.index, w, h, spd, per, bg)
                    }
                )
            } else vm.closeInspector()
        }
        is InspectorTarget.Font -> {
            val font = data.fonts.getOrNull(target.fontIndex)
            if (font != null) FontInspectorScreen(font, onBack = vm::closeInspector)
            else vm.closeInspector()
        }
        is InspectorTarget.Background -> {
            val bg = data.backgrounds.getOrNull(target.bgIndex)
            if (bg != null) BackgroundInspectorScreen(bg, data, onBack = vm::closeInspector)
            else vm.closeInspector()
        }
    }
}
