package com.lyricdaw.ui.studio

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lyricdaw.core.audio.sfx.SoundEffectPreset
import com.lyricdaw.core.audio.timing.MusicalTimeConverter
import com.lyricdaw.core.database.model.LyricBlock
import com.lyricdaw.core.database.model.LyricTag
import com.lyricdaw.core.database.model.Project
import com.lyricdaw.core.database.model.Track
import com.lyricdaw.util.ShareHelper
import com.lyricdaw.util.hasRecordAudioPermission
import com.lyricdaw.util.rememberRecordAudioPermissionRequester
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private val CHANNEL_PALETTE = listOf(
    Color(0xFF0EA5E9), // Canal 1: Sky Cyan
    Color(0xFFF59E0B), // Canal 2: Amber
    Color(0xFF10B981), // Canal 3: Emerald
    Color(0xFF8B5CF6), // Canal 4: Violet
    Color(0xFFF43F5E), // Canal 5: Rose
    Color(0xFFF97316), // Canal 6: Orange
    Color(0xFF14B8A6), // Canal 7: Teal
    Color(0xFF84CC16)  // Canal 8: Lime
)

private fun channelColorFor(index: Int): Color =
    CHANNEL_PALETTE[index % CHANNEL_PALETTE.size]

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioScreen(
    windowSizeClass: WindowSizeClass,
    onNavigateBack: () -> Unit,
    viewModel: StudioViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val composerFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    var pendingPermissionAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val permissionLauncher = rememberRecordAudioPermissionRequester { granted ->
        if (granted) {
            pendingPermissionAction?.invoke()
        }
        pendingPermissionAction = null
    }

    fun withAudioPermission(action: () -> Unit) {
        if (hasRecordAudioPermission(context)) {
            action()
        } else {
            pendingPermissionAction = action
            permissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
        }
    }

    val importAudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.onIntent(StudioIntent.ImportAudioTrack(uri))
        }
    }

    var speechFallbackStartMs by remember { mutableLongStateOf(0L) }
    val speechFallbackLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val recognized = matches?.firstOrNull()?.trim().orEmpty()
            if (recognized.isNotEmpty()) {
                viewModel.onIntent(StudioIntent.AddDictatedLyric(recognized, speechFallbackStartMs))
            }
        }
    }

    fun launchSpeechDictation() {
        withAudioPermission {
            if (viewModel.isDirectSpeechAvailable()) {
                viewModel.onIntent(StudioIntent.StartSpeechDictation)
            } else {
                speechFallbackStartMs = viewModel.currentPlayheadMs()
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                    )
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-ES")
                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Canta o dicta tu verso...")
                }
                val launched = runCatching {
                    speechFallbackLauncher.launch(intent)
                }.isSuccess
                if (!launched) {
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar(
                            "Instala o habilita la app de Google / Reconocimiento de voz para usar el dictado"
                        )
                    }
                }
            }
        }
    }

    var pendingMp4ImageUri by remember { mutableStateOf<Uri?>(null) }
    val saveAudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/wav")
    ) { uri ->
        if (uri != null) {
            viewModel.onIntent(StudioIntent.SaveAudioMixLocal(uri))
        }
    }
    val saveMp4Launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("video/mp4")
    ) { uri ->
        if (uri != null) {
            viewModel.onIntent(StudioIntent.SaveMp4VideoLocal(pendingMp4ImageUri, uri))
        }
    }

    LaunchedEffect(state.focusComposerTrigger) {
        if (state.focusComposerTrigger > 0) {
            composerFocusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    LaunchedEffect(state.pendingShare) {
        val share = state.pendingShare
        if (share != null) {
            ShareHelper.shareFile(
                context = context,
                file = share.file,
                mimeType = share.mimeType,
                chooserTitle = share.chooserTitle
            )
            viewModel.onIntent(StudioIntent.ShareHandled)
        }
    }

    LaunchedEffect(state.isPlaying, state.isRecording) {
        if (state.isPlaying || state.isRecording) {
            while (isActive) {
                withFrameNanos {
                    viewModel.pollRealtime()
                }
            }
        }
    }

    LaunchedEffect(state.message) {
        val msg = state.message
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.onIntent(StudioIntent.MessageShown)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver"
                        )
                    }
                },
                title = {
                    Text(
                        text = state.project?.title ?: "Estudio",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                actions = {
                    if (state.isAnalyzing) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .size(20.dp),
                            strokeWidth = 2.dp
                        )
                    }
                    IconButton(
                        onClick = { viewModel.onIntent(StudioIntent.OpenAddLayerMenu) }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Añadir pista, SFX, voz o texto"
                        )
                    }
                    IconButton(
                        onClick = { viewModel.onIntent(StudioIntent.OpenShareDialog) }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Compartir o exportar"
                        )
                    }
                    // Top-right compact editable BPM & Key pill
                    state.project?.let { proj ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .clickable { viewModel.onIntent(StudioIntent.OpenBpmKeyDialog) }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "${proj.bpm} BPM",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = proj.musicalKey ?: "Sin tono",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Editar BPM y tono",
                                    modifier = Modifier.size(14.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            BottomLyricComposerBar(
                text = state.composerText,
                isListeningSpeech = state.isListeningSpeech,
                focusRequester = composerFocusRequester,
                onTextChange = { viewModel.onIntent(StudioIntent.UpdateComposerText(it)) },
                onSubmit = { viewModel.onIntent(StudioIntent.SubmitLyricLine) },
                onToggleSpeech = {
                    if (state.isListeningSpeech) {
                        viewModel.onIntent(StudioIntent.StopSpeechDictation)
                    } else {
                        launchSpeechDictation()
                    }
                }
            )
        }
    ) { innerPadding ->
        val isSplitPane = windowSizeClass.widthSizeClass != WindowWidthSizeClass.Compact
        if (isSplitPane) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                TrackMixerSidebar(
                    tracks = state.tracks,
                    onToggleMute = { viewModel.onIntent(StudioIntent.ToggleMute(it)) },
                    onToggleSolo = { viewModel.onIntent(StudioIntent.ToggleSolo(it)) },
                    onVolumeChange = { id, db -> viewModel.onIntent(StudioIntent.SetTrackVolume(id, db)) },
                    onAnalyze = { viewModel.onIntent(StudioIntent.AnalyzeTrack(it)) },
                    onDelete = { viewModel.onIntent(StudioIntent.DeleteTrack(it)) },
                    onOpenAddMenu = { viewModel.onIntent(StudioIntent.OpenAddLayerMenu) },
                    modifier = Modifier
                        .width(260.dp)
                        .fillMaxHeight()
                )
                VerticalDivider()
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    TransportBar(
                        state = state,
                        onTogglePlayPause = { viewModel.onIntent(StudioIntent.TogglePlayPause) },
                        onStop = { viewModel.onIntent(StudioIntent.Stop) },
                        onToggleRecord = {
                            withAudioPermission { viewModel.onIntent(StudioIntent.ToggleRecord) }
                        },
                        onZoomChange = { viewModel.onIntent(StudioIntent.SetZoom(it)) },
                        onGridSnapChange = { viewModel.onIntent(StudioIntent.SetGridSnap(it)) },
                        onResegmentLyrics = { viewModel.onIntent(StudioIntent.AutoSegmentLyrics) },
                        onOpenAddMenu = { viewModel.onIntent(StudioIntent.OpenAddLayerMenu) }
                    )
                    StudioTimelineSection(
                        state = state,
                        onIntent = viewModel::onIntent,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                TransportBar(
                    state = state,
                    onTogglePlayPause = { viewModel.onIntent(StudioIntent.TogglePlayPause) },
                    onStop = { viewModel.onIntent(StudioIntent.Stop) },
                    onToggleRecord = {
                        withAudioPermission { viewModel.onIntent(StudioIntent.ToggleRecord) }
                    },
                    onZoomChange = { viewModel.onIntent(StudioIntent.SetZoom(it)) },
                    onGridSnapChange = { viewModel.onIntent(StudioIntent.SetGridSnap(it)) },
                    onResegmentLyrics = { viewModel.onIntent(StudioIntent.AutoSegmentLyrics) },
                    onOpenAddMenu = { viewModel.onIntent(StudioIntent.OpenAddLayerMenu) }
                )
                StudioTimelineSection(
                    state = state,
                    onIntent = viewModel::onIntent,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    if (state.showAddLayerMenu) {
        AddToTimelineDialog(
            onDismiss = { viewModel.onIntent(StudioIntent.DismissAddLayerMenu) },
            onAddAudioTrack = {
                viewModel.onIntent(StudioIntent.DismissAddLayerMenu)
                importAudioLauncher.launch(arrayOf("audio/*"))
            },
            onAddSfx = {
                viewModel.onIntent(StudioIntent.OpenSfxDialog)
            },
            onRecordVoice = {
                viewModel.onIntent(StudioIntent.DismissAddLayerMenu)
                withAudioPermission { viewModel.onIntent(StudioIntent.ToggleRecord) }
            },
            onAddText = {
                viewModel.onIntent(StudioIntent.FocusLyricComposer)
            }
        )
    }

    if (state.showSfxDialog) {
        SoundEffectsBankDialog(
            onDismiss = { viewModel.onIntent(StudioIntent.DismissSfxDialog) },
            onSelectPreset = { preset ->
                viewModel.onIntent(StudioIntent.AddSoundEffect(preset))
            }
        )
    }

    val editing = state.editingBlock
    if (editing != null) {
        EditLyricBlockDialog(
            block = editing,
            canSplitAtPlayhead = state.playheadMs > editing.startMs && state.playheadMs < editing.endMs,
            onDismiss = { viewModel.onIntent(StudioIntent.DismissEditBlock) },
            onSave = { updated -> viewModel.onIntent(StudioIntent.SaveEditedBlock(updated)) },
            onSplit = { viewModel.onIntent(StudioIntent.SplitBlockAtPlayhead(editing.id)) },
            onDelete = { viewModel.onIntent(StudioIntent.DeleteBlock(editing.id)) }
        )
    }

    val project = state.project
    if (state.showBpmKeyDialog && project != null) {
        EditBpmKeyDialog(
            initialBpm = project.bpm,
            initialKey = project.musicalKey,
            onDismiss = { viewModel.onIntent(StudioIntent.DismissBpmKeyDialog) },
            onConfirm = { bpm, key ->
                viewModel.onIntent(StudioIntent.UpdateBpmAndKey(bpm, key))
            }
        )
    }

    if (state.showShareDialog) {
        val safeTitle = (state.project?.title ?: "LyricDAW")
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .ifBlank { "LyricDAW" }
        ShareExportDialog(
            isExporting = state.isExporting,
            hasTracks = state.tracks.isNotEmpty(),
            onDismiss = { viewModel.onIntent(StudioIntent.DismissShareDialog) },
            onShareAudio = { viewModel.onIntent(StudioIntent.ShareAudioMix) },
            onSaveAudioLocal = { saveAudioLauncher.launch("$safeTitle.wav") },
            onShareMp4 = { imgUri -> viewModel.onIntent(StudioIntent.ShareMp4Video(imgUri)) },
            onSaveMp4Local = { imgUri ->
                pendingMp4ImageUri = imgUri
                saveMp4Launcher.launch("$safeTitle.mp4")
            }
        )
    }
}

@Composable
private fun TransportBar(
    state: StudioUiState,
    onTogglePlayPause: () -> Unit,
    onStop: () -> Unit,
    onToggleRecord: () -> Unit,
    onZoomChange: (Float) -> Unit,
    onGridSnapChange: (GridSnap) -> Unit,
    onResegmentLyrics: () -> Unit,
    onOpenAddMenu: () -> Unit
) {
    val project = state.project
    val barBeatText = remember(state.playheadMs, project?.bpm, project?.timeSignature) {
        if (project == null) {
            "1.1"
        } else {
            val bb = MusicalTimeConverter.barBeatAt(
                ms = state.playheadMs.coerceAtLeast(0L),
                bpm = project.bpm,
                numerator = project.timeSignature.numerator
            )
            "${bb.bar}.${bb.beat}"
        }
    }

    Surface(
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                FilledTonalIconButton(onClick = onTogglePlayPause) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (state.isPlaying) "Pausar" else "Reproducir"
                    )
                }
                IconButton(onClick = onStop) {
                    Icon(imageVector = Icons.Default.Stop, contentDescription = "Detener")
                }
                FilledTonalIconButton(
                    onClick = onToggleRecord,
                    colors = if (state.isRecording) {
                        IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    } else {
                        IconButtonDefaults.filledTonalIconButtonColors()
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.FiberManualRecord,
                        contentDescription = if (state.isRecording) "Detener grabación" else "Grabar voz"
                    )
                }

                Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                    Text(
                        text = formatMs(state.playheadMs),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Compás $barBeatText",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                MasterVuMeter(
                    left = state.masterPeakL,
                    right = state.masterPeakR,
                    modifier = Modifier.width(56.dp).height(16.dp)
                )

                IconButton(onClick = { onZoomChange(state.dpPerSecond - 20f) }) {
                    Icon(imageVector = Icons.Default.ZoomOut, contentDescription = "Alejar")
                }
                IconButton(onClick = { onZoomChange(state.dpPerSecond + 20f) }) {
                    Icon(imageVector = Icons.Default.ZoomIn, contentDescription = "Acercar")
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                FilledTonalButton(
                    onClick = onOpenAddMenu,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.height(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Añadir", style = MaterialTheme.typography.labelSmall)
                }
                Text(
                    text = "Rejilla:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                GridSnap.entries.forEach { snap ->
                    FilterChip(
                        selected = state.gridSnap == snap,
                        onClick = { onGridSnapChange(snap) },
                        label = { Text(snap.label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
                if (state.lyrics.isNotEmpty()) {
                    TextButton(
                        onClick = onResegmentLyrics,
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Text("Alinear estrofas", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun MasterVuMeter(
    left: Float,
    right: Float,
    modifier: Modifier = Modifier
) {
    val bgColor = MaterialTheme.colorScheme.surfaceVariant
    val okColor = MaterialTheme.colorScheme.primary
    val hotColor = MaterialTheme.colorScheme.error

    Canvas(modifier = modifier) {
        val halfH = (size.height - 2.dp.toPx()) / 2f
        val lFrac = left.coerceIn(0f, 1f)
        val rFrac = right.coerceIn(0f, 1f)

        drawRect(bgColor, Offset.Zero, androidx.compose.ui.geometry.Size(size.width, halfH))
        drawRect(
            color = if (lFrac > 0.9f) hotColor else okColor,
            topLeft = Offset.Zero,
            size = androidx.compose.ui.geometry.Size(size.width * lFrac, halfH)
        )

        val y2 = halfH + 2.dp.toPx()
        drawRect(bgColor, Offset(0f, y2), androidx.compose.ui.geometry.Size(size.width, halfH))
        drawRect(
            color = if (rFrac > 0.9f) hotColor else okColor,
            topLeft = Offset(0f, y2),
            size = androidx.compose.ui.geometry.Size(size.width * rFrac, halfH)
        )
    }
}

@Composable
private fun StudioTimelineSection(
    state: StudioUiState,
    onIntent: (StudioIntent) -> Unit,
    modifier: Modifier = Modifier
) {
    val project = state.project
    val activeLyric = remember(state.lyrics, state.playheadMs) {
        state.lyrics.firstOrNull { state.playheadMs in it.startMs until it.endMs }
    }

    val maxLyricEndMs = state.lyrics.maxOfOrNull { it.endMs } ?: 0L
    val totalDurationMs = max(60_000L, max(maxLyricEndMs + 15_000L, state.playheadMs + 15_000L))
    val dpPerSecond = state.dpPerSecond
    val totalWidthDp = ((totalDurationMs / 1000f) * dpPerSecond).dp

    val horizontalScroll = rememberScrollState()
    val verticalScroll = rememberScrollState()
    val density = LocalDensity.current
    val pxPerSecond = with(density) { dpPerSecond.dp.toPx() }

    Column(modifier = modifier.fillMaxWidth()) {
        if (activeLyric != null) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = activeLyric.text,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }

        if (state.tracks.isEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(12.dp)
                ) {
                    Text(
                        text = "Usa + Añadir para sumar pistas, efectos de sonido, grabación de voz o texto.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    FilledTonalButton(onClick = { onIntent(StudioIntent.OpenAddLayerMenu) }) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Añadir")
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(verticalScroll)
                .horizontalScroll(horizontalScroll)
        ) {
            Box(modifier = Modifier.width(totalWidthDp)) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    TimelineRuler(
                        project = project,
                        totalDurationMs = totalDurationMs,
                        pxPerSecond = pxPerSecond,
                        onSeek = { ms -> onIntent(StudioIntent.SeekTo(ms)) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(32.dp)
                    )

                    state.tracks.forEachIndexed { index, loaded ->
                        AudioTrackLane(
                            channelNumber = index + 1,
                            channelColor = channelColorFor(index),
                            loaded = loaded,
                            dpPerSecond = dpPerSecond,
                            onToggleMute = { onIntent(StudioIntent.ToggleMute(loaded.track.id)) },
                            onToggleSolo = { onIntent(StudioIntent.ToggleSolo(loaded.track.id)) },
                            onAnalyze = { onIntent(StudioIntent.AnalyzeTrack(loaded.track.id)) },
                            onDelete = { onIntent(StudioIntent.DeleteTrack(loaded.track.id)) }
                        )
                        HorizontalDivider()
                    }

                    // Dedicated Lyric Lane directly below the tracks
                    LyricTimelineLane(
                        lyrics = state.lyrics,
                        playheadMs = state.playheadMs,
                        dpPerSecond = dpPerSecond,
                        pxPerSecond = pxPerSecond,
                        onTapBlock = { onIntent(StudioIntent.OpenEditBlock(it)) },
                        onCommitBlockPosition = { id, newStartMs ->
                            onIntent(StudioIntent.CommitLyricBlockPosition(id, newStartMs))
                        }
                    )
                }

                // Vertical 60fps Playhead overlay
                val playheadX = ((state.playheadMs / 1000f) * dpPerSecond).dp
                Box(
                    modifier = Modifier
                        .offset(x = playheadX)
                        .width(2.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.secondary)
                )
            }
        }
    }
}

@Composable
private fun TimelineRuler(
    project: Project?,
    totalDurationMs: Long,
    pxPerSecond: Float,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val lineColor = MaterialTheme.colorScheme.outlineVariant
    val barColor = MaterialTheme.colorScheme.primary
    val bgColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)

    Canvas(
        modifier = modifier
            .background(bgColor)
            .pointerInput(pxPerSecond) {
                detectTapGestures { offset ->
                    val ms = ((offset.x / pxPerSecond) * 1000f).roundToLong().coerceAtLeast(0L)
                    onSeek(ms)
                }
            }
    ) {
        if (project != null) {
            val beats = MusicalTimeConverter.gridLinesMs(
                rangeStartMs = 0L,
                rangeEndMs = totalDurationMs,
                bpm = project.bpm,
                numerator = project.timeSignature.numerator,
                subdivisionPerBeat = 1
            )
            beats.forEachIndexed { index, ms ->
                val x = (ms / 1000f) * pxPerSecond
                val isBar = (index % project.timeSignature.numerator) == 0
                drawLine(
                    color = if (isBar) barColor else lineColor,
                    start = Offset(x, if (isBar) 0f else size.height * 0.45f),
                    end = Offset(x, size.height),
                    strokeWidth = if (isBar) 2.5f else 1f
                )
            }
        }
    }
}

@Composable
private fun AudioTrackLane(
    channelNumber: Int,
    channelColor: Color,
    loaded: LoadedTrackUi,
    dpPerSecond: Float,
    onToggleMute: () -> Unit,
    onToggleSolo: () -> Unit,
    onAnalyze: () -> Unit,
    onDelete: () -> Unit
) {
    val trackBg = channelColor.copy(alpha = 0.08f)
    val startOffsetDp = ((loaded.track.startOffsetMs / 1000f) * dpPerSecond).dp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(trackBg)
    ) {
        // Left vertical channel color bar
        Box(
            modifier = Modifier
                .width(5.dp)
                .height(106.dp)
                .background(channelColor)
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(horizontal = 8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = channelColor
                ) {
                    Text(
                        text = "#$channelNumber",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Text(
                    text = loaded.track.name,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                TextButton(onClick = onToggleMute, contentPadding = PaddingValues(horizontal = 6.dp)) {
                    Text(
                        text = "M",
                        color = if (loaded.track.isMuted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = onToggleSolo, contentPadding = PaddingValues(horizontal = 6.dp)) {
                    Text(
                        text = "S",
                        color = if (loaded.track.isSolo) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onAnalyze, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Default.AutoFixHigh,
                        contentDescription = "Analizar BPM y tono",
                        modifier = Modifier.size(16.dp)
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Eliminar pista",
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(62.dp)
            ) {
                Canvas(
                    modifier = Modifier
                        .padding(start = startOffsetDp)
                        .fillMaxSize()
                ) {
                    val peaks = loaded.waveform
                    if (peaks.isNotEmpty()) {
                        val midY = size.height / 2f
                        val stepX = size.width / peaks.size.toFloat()
                        peaks.forEachIndexed { idx, amp ->
                            val barH = (amp.coerceIn(0f, 1f) * midY * 0.9f).coerceAtLeast(2f)
                            val x = idx * stepX
                            drawLine(
                                color = channelColor,
                                start = Offset(x, midY - barH),
                                end = Offset(x, midY + barH),
                                strokeWidth = max(1.5f, stepX * 0.65f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LyricTimelineLane(
    lyrics: List<LyricBlock>,
    playheadMs: Long,
    dpPerSecond: Float,
    pxPerSecond: Float,
    onTapBlock: (LyricBlock) -> Unit,
    onCommitBlockPosition: (blockId: String, newStartMs: Long) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Text(
            text = "Letras (arrastra con el dedo para mover · toca para editar)",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f))
        ) {
            lyrics.forEach { block ->
                val isActive = playheadMs in block.startMs until block.endMs
                val xDp = ((block.startMs / 1000f) * dpPerSecond).dp
                val widthDp = ((block.durationMs / 1000f) * dpPerSecond).dp.coerceAtLeast(108.dp)
                var dragOffsetPx by remember(block.id, block.startMs) { mutableFloatStateOf(0f) }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isActive) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    border = BorderStroke(
                        width = if (isActive) 2.dp else 1.dp,
                        color = if (isActive) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        }
                    ),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .offset(x = xDp, y = 8.dp)
                        .graphicsLayer { translationX = dragOffsetPx }
                        .width(widthDp)
                        .height(74.dp)
                        .pointerInput(block.id, block.startMs, pxPerSecond) {
                            detectHorizontalDragGestures(
                                onDragStart = { dragOffsetPx = 0f },
                                onHorizontalDrag = { change, dragAmount ->
                                    change.consume()
                                    dragOffsetPx += dragAmount
                                },
                                onDragEnd = {
                                    val deltaMs = ((dragOffsetPx / pxPerSecond) * 1000f).roundToLong()
                                    val newStart = (block.startMs + deltaMs).coerceAtLeast(0L)
                                    dragOffsetPx = 0f
                                    onCommitBlockPosition(block.id, newStart)
                                },
                                onDragCancel = { dragOffsetPx = 0f }
                            )
                        }
                        .clickable { onTapBlock(block) }
                ) {
                    Column(
                        verticalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(8.dp)
                    ) {
                        Text(
                            text = block.sectionTag?.displayName ?: formatMs(block.startMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1
                        )
                        Text(
                            text = block.text,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomLyricComposerBar(
    text: String,
    isListeningSpeech: Boolean,
    focusRequester: FocusRequester,
    onTextChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onToggleSpeech: () -> Unit
) {
    Surface(
        tonalElevation = 4.dp,
        shadowElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            OutlinedTextField(
                value = text,
                onValueChange = onTextChange,
                placeholder = { Text("Toca para escribir (Enter = nueva estrofa)...") },
                maxLines = 3,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { onSubmit() }),
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester)
            )
            FilledTonalIconButton(
                onClick = onToggleSpeech,
                colors = if (isListeningSpeech) {
                    IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.error
                    )
                } else {
                    IconButtonDefaults.filledTonalIconButtonColors()
                }
            ) {
                Icon(
                    imageVector = Icons.Default.Mic,
                    contentDescription = if (isListeningSpeech) "Detener dictado" else "Dictar letra"
                )
            }
            FilledTonalIconButton(
                onClick = onSubmit,
                enabled = text.isNotBlank()
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Agregar estrofa al timeline"
                )
            }
        }
    }
}

@Composable
private fun TrackMixerSidebar(
    tracks: List<LoadedTrackUi>,
    onToggleMute: (String) -> Unit,
    onToggleSolo: (String) -> Unit,
    onVolumeChange: (String, Float) -> Unit,
    onAnalyze: (String) -> Unit,
    onDelete: (String) -> Unit,
    onOpenAddMenu: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(tonalElevation = 1.dp, modifier = modifier) {
        LazyColumn(
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Canales (${tracks.size})",
                        style = MaterialTheme.typography.titleSmall
                    )
                    IconButton(onClick = onOpenAddMenu) {
                        Icon(Icons.Default.Add, contentDescription = "Añadir")
                    }
                }
            }
            itemsIndexed(tracks, key = { _, item -> item.track.id }) { index, item ->
                val color = channelColorFor(index)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, color.copy(alpha = 0.5f)),
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(shape = RoundedCornerShape(4.dp), color = color) {
                                Text(
                                    text = "#${index + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                            Text(
                                text = item.track.name,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "Volumen: ${item.track.volumeDb.roundToInt()} dB",
                            style = MaterialTheme.typography.labelSmall
                        )
                        Slider(
                            value = item.track.volumeDb,
                            onValueChange = { onVolumeChange(item.track.id, it) },
                            valueRange = Track.VOLUME_DB_RANGE
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            FilterChip(
                                selected = item.track.isMuted,
                                onClick = { onToggleMute(item.track.id) },
                                label = { Text("M") }
                            )
                            FilterChip(
                                selected = item.track.isSolo,
                                onClick = { onToggleSolo(item.track.id) },
                                label = { Text("S") }
                            )
                            IconButton(onClick = { onAnalyze(item.track.id) }) {
                                Icon(Icons.Default.AutoFixHigh, contentDescription = "Detectar BPM/Tono")
                            }
                            IconButton(onClick = { onDelete(item.track.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Eliminar")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddToTimelineDialog(
    onDismiss: () -> Unit,
    onAddAudioTrack: () -> Unit,
    onAddSfx: () -> Unit,
    onRecordVoice: () -> Unit,
    onAddText: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("¿Qué deseas añadir?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AddChoiceRow(
                    icon = Icons.Default.AudioFile,
                    title = "Pista de audio",
                    subtitle = "Importa .mp3, .wav, .m4a y detecta BPM/tono",
                    onClick = onAddAudioTrack
                )
                AddChoiceRow(
                    icon = Icons.Default.Cloud,
                    title = "Efecto de sonido (Nube SFX)",
                    subtitle = "Claps, 808, risers, lluvia, vinilo y más",
                    onClick = onAddSfx
                )
                AddChoiceRow(
                    icon = Icons.Default.Mic,
                    title = "Grabación de voz",
                    subtitle = "Graba en tiempo real sobre las pistas",
                    onClick = onRecordVoice
                )
                AddChoiceRow(
                    icon = Icons.Default.EditNote,
                    title = "Texto / Estrofa",
                    subtitle = "Abre el teclado y escribe directo al timeline",
                    onClick = onAddText
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cerrar")
            }
        }
    )
}

@Composable
private fun AddChoiceRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SoundEffectsBankDialog(
    onDismiss: () -> Unit,
    onSelectPreset: (SoundEffectPreset) -> Unit
) {
    val grouped = remember { SoundEffectPreset.entries.groupBy { it.category } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Cloud, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Nube de Efectos SFX")
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                grouped.forEach { (category, presets) ->
                    Text(
                        text = category,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    presets.forEach { preset ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            tonalElevation = 2.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectPreset(preset) }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = preset.displayName,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = "${preset.durationMs} ms",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun EditBpmKeyDialog(
    initialBpm: Int,
    initialKey: String?,
    onDismiss: () -> Unit,
    onConfirm: (bpm: Int, musicalKey: String?) -> Unit
) {
    val notes = listOf("C", "C#", "D", "Eb", "E", "F", "F#", "G", "Ab", "A", "Bb", "B")
    val initialNote = initialKey?.substringBefore(' ')?.takeIf { it in notes } ?: "C"
    val initialMinor = initialKey?.endsWith("Minor", ignoreCase = true) == true

    var bpmValue by remember { mutableIntStateOf(initialBpm.coerceIn(Project.BPM_RANGE)) }
    var selectedNote by remember { mutableStateOf(initialNote) }
    var isMinor by remember { mutableStateOf(initialMinor) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("BPM y Tono del proyecto") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "$bpmValue BPM",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row {
                        TextButton(onClick = { bpmValue = (bpmValue - 1).coerceIn(Project.BPM_RANGE) }) {
                            Text("-1")
                        }
                        TextButton(onClick = { bpmValue = (bpmValue + 1).coerceIn(Project.BPM_RANGE) }) {
                            Text("+1")
                        }
                    }
                }
                Slider(
                    value = bpmValue.toFloat(),
                    onValueChange = { bpmValue = it.roundToInt().coerceIn(Project.BPM_RANGE) },
                    valueRange = Project.BPM_RANGE.first.toFloat()..Project.BPM_RANGE.last.toFloat()
                )

                Text("Nota tónica", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    notes.forEach { note ->
                        FilterChip(
                            selected = selectedNote == note,
                            onClick = { selectedNote = note },
                            label = { Text(note) }
                        )
                    }
                }

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        selected = !isMinor,
                        onClick = { isMinor = false }
                    ) {
                        Text("Mayor (Major)")
                    }
                    SegmentedButton(
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        selected = isMinor,
                        onClick = { isMinor = true }
                    ) {
                        Text("Menor (Minor)")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val mode = if (isMinor) "Minor" else "Major"
                    onConfirm(bpmValue, "$selectedNote $mode")
                }
            ) {
                Text("Aplicar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
private fun ShareExportDialog(
    isExporting: Boolean,
    hasTracks: Boolean,
    onDismiss: () -> Unit,
    onShareAudio: () -> Unit,
    onSaveAudioLocal: () -> Unit,
    onShareMp4: (Uri?) -> Unit,
    onSaveMp4Local: (Uri?) -> Unit
) {
    val context = LocalContext.current
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var selectedImageName by remember { mutableStateOf<String?>(null) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            selectedImageUri = uri
            selectedImageName = runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (idx >= 0) cursor.getString(idx) else null
                        } else null
                    }
            }.getOrNull() ?: "Imagen seleccionada"
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isExporting) onDismiss() },
        title = { Text("Compartir o guardar mezcla") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!hasTracks) {
                    Text(
                        text = "Agrega o graba al menos una pista para exportar el audio o video.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                if (isExporting) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(
                        text = "Renderizando mezcla...",
                        style = MaterialTheme.typography.labelSmall
                    )
                }

                Text("Solo Audio (.wav)", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        enabled = hasTracks && !isExporting,
                        onClick = onShareAudio,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("WhatsApp / Apps")
                    }
                    OutlinedButton(
                        enabled = hasTracks && !isExporting,
                        onClick = onSaveAudioLocal,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Guardar local")
                    }
                }

                HorizontalDivider()

                Text("Video (.mp4) con Imagen", style = MaterialTheme.typography.titleSmall)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Image, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = selectedImageName ?: "Portada automática (opcional elegir imagen)",
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (selectedImageUri != null) {
                            IconButton(onClick = {
                                selectedImageUri = null
                                selectedImageName = null
                            }) {
                                Icon(Icons.Default.Clear, contentDescription = "Quitar imagen")
                            }
                        } else {
                            TextButton(
                                enabled = !isExporting,
                                onClick = { imagePicker.launch(arrayOf("image/*")) }
                            ) {
                                Text("Imagen")
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        enabled = hasTracks && !isExporting,
                        onClick = { onShareMp4(selectedImageUri) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Compartir MP4")
                    }
                    OutlinedButton(
                        enabled = hasTracks && !isExporting,
                        onClick = { onSaveMp4Local(selectedImageUri) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Guardar MP4")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !isExporting, onClick = onDismiss) {
                Text("Cerrar")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditLyricBlockDialog(
    block: LyricBlock,
    canSplitAtPlayhead: Boolean,
    onDismiss: () -> Unit,
    onSave: (LyricBlock) -> Unit,
    onSplit: () -> Unit,
    onDelete: () -> Unit
) {
    var text by remember(block.id) { mutableStateOf(block.text) }
    var tag by remember(block.id) { mutableStateOf(block.sectionTag) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editar bloque de letra") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Letra") },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Sección", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LyricTag.entries.forEach { option ->
                        FilterChip(
                            selected = tag == option,
                            onClick = { tag = if (tag == option) null else option },
                            label = { Text(option.displayName) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (canSplitAtPlayhead) {
                        OutlinedButton(onClick = onSplit) {
                            Text("Dividir en cabezal")
                        }
                    }
                    TextButton(onClick = onDelete) {
                        Text("Eliminar", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(block.copy(text = text.trim(), sectionTag = tag))
                }
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

private fun formatMs(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val totalSeconds = safe / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    val tenths = (safe % 1000L) / 100L
    return "%02d:%02d.%d".format(minutes, seconds, tenths)
}
