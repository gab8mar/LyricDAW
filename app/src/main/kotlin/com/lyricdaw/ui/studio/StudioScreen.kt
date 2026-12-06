package com.lyricdaw.ui.studio

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material.icons.filled.BluetoothAudio
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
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
import androidx.compose.material3.Switch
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lyricdaw.audio.VocalFxPreset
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
    Color(0xFF10B981), // Canal 1: Emerald
    Color(0xFF0EA5E9), // Canal 2: Sky Cyan
    Color(0xFFF59E0B), // Canal 3: Amber
    Color(0xFF8B5CF6), // Canal 4: Violet
    Color(0xFFF43F5E), // Canal 5: Rose
    Color(0xFF14B8A6), // Canal 6: Teal
    Color(0xFFF97316), // Canal 7: Orange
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
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.onIntent(StudioIntent.ToggleBluetoothLiveMode)
        } else {
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Permiso Bluetooth requerido para enlazar con el carro")
            }
        }
    }

    fun toggleBluetoothWithPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val hasBt = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasBt) {
                btPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                return
            }
        }
        viewModel.onIntent(StudioIntent.ToggleBluetoothLiveMode)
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
            val res = ShareHelper.shareFile(
                context = context,
                file = share.file,
                mimeType = share.mimeType,
                chooserTitle = share.chooserTitle
            )
            if (res.isFailure) {
                snackbarHostState.showSnackbar(
                    res.exceptionOrNull()?.message ?: "No se pudo abrir el menú de compartir"
                )
            }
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
                            contentDescription = "Añadir pista, SFX, FX vocal, voz o texto"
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
                    onOpenOptions = { viewModel.onIntent(StudioIntent.OpenTrackOptions(it)) },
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
                        onToggleBluetooth = { toggleBluetoothWithPermission() },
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
                    onToggleBluetooth = { toggleBluetoothWithPermission() },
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
            hasTracks = state.tracks.isNotEmpty(),
            onDismiss = { viewModel.onIntent(StudioIntent.DismissAddLayerMenu) },
            onAddAudioTrack = {
                viewModel.onIntent(StudioIntent.DismissAddLayerMenu)
                importAudioLauncher.launch(arrayOf("audio/*"))
            },
            onAddSfx = { viewModel.onIntent(StudioIntent.OpenSfxDialog) },
            onOpenVocalFx = { viewModel.onIntent(StudioIntent.OpenVocalFxDialog) },
            onRecordVoice = {
                viewModel.onIntent(StudioIntent.DismissAddLayerMenu)
                withAudioPermission { viewModel.onIntent(StudioIntent.ToggleRecord) }
            },
            onAddText = { viewModel.onIntent(StudioIntent.FocusLyricComposer) }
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

    if (state.showVocalFxDialog) {
        VocalFxBankDialog(
            tracks = state.tracks,
            onDismiss = { viewModel.onIntent(StudioIntent.DismissVocalFxDialog) },
            onApplyPreset = { trackId, preset ->
                viewModel.onIntent(StudioIntent.ApplyVocalFxPreset(trackId, preset))
            }
        )
    }

    val editingTrackUi = state.tracks.firstOrNull { it.track.id == state.editingTrackId }
    if (editingTrackUi != null) {
        TrackOptionsDialog(
            track = editingTrackUi.track,
            onDismiss = { viewModel.onIntent(StudioIntent.DismissTrackOptions) },
            onVolumeChange = { db ->
                viewModel.onIntent(StudioIntent.SetTrackVolume(editingTrackUi.track.id, db))
            },
            onPanChange = { pan ->
                viewModel.onIntent(StudioIntent.SetTrackPan(editingTrackUi.track.id, pan))
            },
            onToggleMute = { viewModel.onIntent(StudioIntent.ToggleMute(editingTrackUi.track.id)) },
            onToggleSolo = { viewModel.onIntent(StudioIntent.ToggleSolo(editingTrackUi.track.id)) },
            onNoiseReducerChange = { enabled, threshold ->
                viewModel.onIntent(
                    StudioIntent.SetTrackNoiseReducer(editingTrackUi.track.id, enabled, threshold)
                )
            },
            onApplyPreset = { preset ->
                viewModel.onIntent(StudioIntent.ApplyVocalFxPreset(editingTrackUi.track.id, preset))
            },
            onAnalyze = {
                viewModel.onIntent(StudioIntent.DismissTrackOptions)
                viewModel.onIntent(StudioIntent.AnalyzeTrack(editingTrackUi.track.id))
            },
            onDelete = { viewModel.onIntent(StudioIntent.DeleteTrack(editingTrackUi.track.id)) }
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
            errorMessage = state.exportError,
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
    onToggleBluetooth: () -> Unit,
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
                FilterChip(
                    selected = state.isBluetoothLiveMode,
                    onClick = onToggleBluetooth,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.BluetoothAudio,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        Text(
                            text = if (state.isBluetoothLiveMode) "Carro/BT ON" else "Carro/BT",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                )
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
    var viewportWidthPx by remember { mutableIntStateOf(0) }

    val latestPlayheadMs by rememberUpdatedState(state.playheadMs)

    // Keep the phone viewport following the playhead while playing or recording
    LaunchedEffect(state.playheadMs, state.isPlaying, state.isRecording, pxPerSecond, viewportWidthPx) {
        if ((state.isPlaying || state.isRecording) && viewportWidthPx > 0 && horizontalScroll.maxValue > 0) {
            val playheadPx = (state.playheadMs / 1000f) * pxPerSecond
            val desiredScroll = (playheadPx - viewportWidthPx * 0.35f)
                .roundToInt()
                .coerceIn(0, horizontalScroll.maxValue)
            if (kotlin.math.abs(horizontalScroll.value - desiredScroll) > 12) {
                horizontalScroll.scrollTo(desiredScroll)
            }
        }
    }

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
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .onSizeChanged { viewportWidthPx = it.width }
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
                            .height(38.dp)
                    )

                    state.tracks.forEachIndexed { index, loaded ->
                        AudioTrackLane(
                            channelNumber = index + 1,
                            channelColor = channelColorFor(index),
                            loaded = loaded,
                            dpPerSecond = dpPerSecond,
                            pxPerSecond = pxPerSecond,
                            onToggleMute = { onIntent(StudioIntent.ToggleMute(loaded.track.id)) },
                            onToggleSolo = { onIntent(StudioIntent.ToggleSolo(loaded.track.id)) },
                            onLongPress = { onIntent(StudioIntent.OpenTrackOptions(loaded.track.id)) },
                            onCommitOffset = { newOffsetMs ->
                                onIntent(StudioIntent.CommitTrackOffset(loaded.track.id, newOffsetMs))
                            },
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
                        onOpenEdit = { onIntent(StudioIntent.OpenEditBlock(it)) },
                        onCommitBlockPosition = { id, newStartMs ->
                            onIntent(StudioIntent.CommitLyricBlockPosition(id, newStartMs))
                        },
                        onCommitBlockDuration = { id, newDurationMs ->
                            onIntent(StudioIntent.CommitLyricBlockDuration(id, newDurationMs))
                        }
                    )
                }

                // Full-height Playhead overlay with draggable handle on the time ruler
                val playheadPx = ((state.playheadMs / 1000f) * pxPerSecond).roundToInt()
                val handleHalfPx = with(density) { 12.dp.roundToPx() }
                Box(modifier = Modifier.matchParentSize()) {
                    // Vertical glowing emerald line spanning ruler + tracks + lyrics
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(playheadPx, 0) }
                            .width(3.dp)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.primary)
                    )
                    // Draggable scrubber cap at top of ruler
                    var scrubStartMs by remember { mutableLongStateOf(0L) }
                    var scrubDragPx by remember { mutableFloatStateOf(0f) }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .offset { IntOffset((playheadPx - handleHalfPx).coerceAtLeast(0), 2) }
                            .size(24.dp)
                            .pointerInput(pxPerSecond) {
                                detectHorizontalDragGestures(
                                    onDragStart = {
                                        scrubStartMs = latestPlayheadMs
                                        scrubDragPx = 0f
                                    },
                                    onHorizontalDrag = { change, dragAmount ->
                                        change.consume()
                                        scrubDragPx += dragAmount
                                        val deltaMs = ((scrubDragPx / pxPerSecond) * 1000f).roundToLong()
                                        onIntent(StudioIntent.SeekTo((scrubStartMs + deltaMs).coerceAtLeast(0L)))
                                    }
                                )
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.onPrimary)
                            )
                        }
                    }
                }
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
    val bgColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = remember(labelColor) {
        TextStyle(color = labelColor, fontSize = 10.sp, fontWeight = FontWeight.Medium)
    }

    var rulerDragStartX by remember { mutableFloatStateOf(0f) }

    Canvas(
        modifier = modifier
            .background(bgColor)
            .pointerInput(pxPerSecond) {
                detectTapGestures { offset ->
                    val ms = ((offset.x / pxPerSecond) * 1000f).roundToLong().coerceAtLeast(0L)
                    onSeek(ms)
                }
            }
            .pointerInput(pxPerSecond) {
                detectHorizontalDragGestures(
                    onDragStart = { startOffset ->
                        rulerDragStartX = startOffset.x
                        val ms = ((rulerDragStartX / pxPerSecond) * 1000f).roundToLong().coerceAtLeast(0L)
                        onSeek(ms)
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        rulerDragStartX = (rulerDragStartX + dragAmount).coerceAtLeast(0f)
                        val ms = ((rulerDragStartX / pxPerSecond) * 1000f).roundToLong().coerceAtLeast(0L)
                        onSeek(ms)
                    }
                )
            }
    ) {
        // Draw time markers every 2 seconds (guard bounds so drawText never receives negative maxWidth)
        val totalSeconds = (totalDurationMs / 1000L).toInt()
        for (sec in 0..totalSeconds step 2) {
            val x = sec * pxPerSecond
            if (x > size.width) break
            val m = sec / 60
            val s = sec % 60
            val timeStr = "%d:%02d".format(m, s)
            drawLine(
                color = lineColor,
                start = Offset(x, size.height * 0.65f),
                end = Offset(x, size.height),
                strokeWidth = 1.5f
            )
            val measured = textMeasurer.measure(timeStr, style = labelStyle)
            val textX = x + 4f
            if (textX + measured.size.width <= size.width && 4f + measured.size.height <= size.height) {
                drawText(
                    textLayoutResult = measured,
                    topLeft = Offset(textX, 4f)
                )
            }
        }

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
                    color = if (isBar) barColor.copy(alpha = 0.7f) else lineColor.copy(alpha = 0.5f),
                    start = Offset(x, if (isBar) size.height * 0.45f else size.height * 0.75f),
                    end = Offset(x, size.height),
                    strokeWidth = if (isBar) 2f else 1f
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AudioTrackLane(
    channelNumber: Int,
    channelColor: Color,
    loaded: LoadedTrackUi,
    dpPerSecond: Float,
    pxPerSecond: Float,
    onToggleMute: () -> Unit,
    onToggleSolo: () -> Unit,
    onLongPress: () -> Unit,
    onCommitOffset: (Long) -> Unit,
    onDelete: () -> Unit
) {
    val trackBg = channelColor.copy(alpha = 0.08f)
    val startOffsetDp = ((loaded.track.startOffsetMs / 1000f) * dpPerSecond).dp
    var dragOffsetPx by remember(loaded.track.id, loaded.track.startOffsetMs) {
        mutableFloatStateOf(0f)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(trackBg)
            .combinedClickable(
                onClick = {},
                onLongClick = onLongPress
            )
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
                if (loaded.track.fx.noiseReducer.enabled) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "NR",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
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
                IconButton(onClick = onLongPress, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = "Opciones, ruido y efectos",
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
                    .pointerInput(loaded.track.id, loaded.track.startOffsetMs, pxPerSecond) {
                        detectHorizontalDragGestures(
                            onDragStart = { dragOffsetPx = 0f },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                dragOffsetPx += dragAmount
                            },
                            onDragEnd = {
                                val deltaMs = ((dragOffsetPx / pxPerSecond) * 1000f).roundToLong()
                                val newOffset = (loaded.track.startOffsetMs + deltaMs).coerceAtLeast(0L)
                                dragOffsetPx = 0f
                                onCommitOffset(newOffset)
                            },
                            onDragCancel = { dragOffsetPx = 0f }
                        )
                    }
            ) {
                Canvas(
                    modifier = Modifier
                        .padding(start = startOffsetDp)
                        .graphicsLayer { translationX = dragOffsetPx }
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LyricTimelineLane(
    lyrics: List<LyricBlock>,
    playheadMs: Long,
    dpPerSecond: Float,
    pxPerSecond: Float,
    onOpenEdit: (LyricBlock) -> Unit,
    onCommitBlockPosition: (blockId: String, newStartMs: Long) -> Unit,
    onCommitBlockDuration: (blockId: String, newDurationMs: Long) -> Unit
) {
    val density = LocalDensity.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Text(
            text = "Letras (arrastra para mover · borde derecho para estirar · mantén presionado para editar)",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(96.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f))
        ) {
            lyrics.forEach { block ->
                val isActive = playheadMs in block.startMs until block.endMs
                val xDp = ((block.startMs / 1000f) * dpPerSecond).dp
                var dragOffsetPx by remember(block.id, block.startMs) { mutableFloatStateOf(0f) }
                var resizeDeltaPx by remember(block.id, block.durationMs) { mutableFloatStateOf(0f) }

                val baseWidthPx = with(density) {
                    ((block.durationMs / 1000f) * dpPerSecond).dp.toPx()
                }
                val minWidthPx = with(density) { 80.dp.toPx() }
                val liveWidthDp = with(density) {
                    max(minWidthPx, baseWidthPx + resizeDeltaPx).toDp()
                }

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
                        .width(liveWidthDp)
                        .height(78.dp)
                ) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        // Main draggable + tappable + long-pressable block body
                        Column(
                            verticalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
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
                                .combinedClickable(
                                    onClick = { onOpenEdit(block) },
                                    onLongClick = { onOpenEdit(block) }
                                )
                                .padding(start = 8.dp, top = 8.dp, bottom = 8.dp, end = 4.dp)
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

                        // FL Studio-style right-edge resize handle
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .width(18.dp)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                                .pointerInput(block.id, block.durationMs, pxPerSecond) {
                                    detectHorizontalDragGestures(
                                        onDragStart = { resizeDeltaPx = 0f },
                                        onHorizontalDrag = { change, dragAmount ->
                                            change.consume()
                                            resizeDeltaPx += dragAmount
                                        },
                                        onDragEnd = {
                                            val deltaMs = ((resizeDeltaPx / pxPerSecond) * 1000f).roundToLong()
                                            val newDur = (block.durationMs + deltaMs).coerceAtLeast(500L)
                                            resizeDeltaPx = 0f
                                            onCommitBlockDuration(block.id, newDur)
                                        },
                                        onDragCancel = { resizeDeltaPx = 0f }
                                    )
                                }
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(26.dp)
                                    .background(
                                        MaterialTheme.colorScheme.primary,
                                        RoundedCornerShape(2.dp)
                                    )
                            )
                        }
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
    onOpenOptions: (String) -> Unit,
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
                            IconButton(onClick = { onOpenOptions(item.track.id) }) {
                                Icon(Icons.Default.Tune, contentDescription = "Opciones y FX")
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
    hasTracks: Boolean,
    onDismiss: () -> Unit,
    onAddAudioTrack: () -> Unit,
    onAddSfx: () -> Unit,
    onOpenVocalFx: () -> Unit,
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
                if (hasTracks) {
                    AddChoiceRow(
                        icon = Icons.Default.GraphicEq,
                        title = "Efectos para modificar voz (Nube Vocal)",
                        subtitle = "Voz limpia, carro anti-ruido, pop, arena, radio...",
                        onClick = onOpenVocalFx
                    )
                }
                AddChoiceRow(
                    icon = Icons.Default.Mic,
                    title = "Grabación de voz",
                    subtitle = "Graba en vivo con eliminador de ruido activo",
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VocalFxBankDialog(
    tracks: List<LoadedTrackUi>,
    onDismiss: () -> Unit,
    onApplyPreset: (trackId: String, preset: VocalFxPreset) -> Unit
) {
    var selectedTrackId by remember(tracks) {
        mutableStateOf(tracks.lastOrNull()?.track?.id.orEmpty())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Nube de Efectos de Voz")
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                if (tracks.isEmpty()) {
                    Text("Agrega o graba una pista primero para aplicar efectos vocales.")
                } else {
                    Text("Aplicar al canal:", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        tracks.forEachIndexed { idx, loaded ->
                            FilterChip(
                                selected = selectedTrackId == loaded.track.id,
                                onClick = { selectedTrackId = loaded.track.id },
                                label = { Text("#${idx + 1} ${loaded.track.name}") }
                            )
                        }
                    }
                    HorizontalDivider()
                    VocalFxPreset.entries.forEach { preset ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            tonalElevation = 2.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (selectedTrackId.isNotEmpty()) {
                                        onApplyPreset(selectedTrackId, preset)
                                    }
                                }
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = preset.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = preset.description,
                                    style = MaterialTheme.typography.bodySmall,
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
                Text("Cerrar")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TrackOptionsDialog(
    track: Track,
    onDismiss: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onPanChange: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onToggleSolo: () -> Unit,
    onNoiseReducerChange: (enabled: Boolean, thresholdDb: Float) -> Unit,
    onApplyPreset: (VocalFxPreset) -> Unit,
    onAnalyze: () -> Unit,
    onDelete: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Canal: ${track.name}") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text("Volumen: ${track.volumeDb.roundToInt()} dB", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = track.volumeDb,
                    onValueChange = onVolumeChange,
                    valueRange = Track.VOLUME_DB_RANGE
                )

                Text(
                    text = "Paneo: ${when {
                        track.pan < -0.1f -> "Izq ${(-track.pan * 100).roundToInt()}%"
                        track.pan > 0.1f -> "Der ${(track.pan * 100).roundToInt()}%"
                        else -> "Centro"
                    }}",
                    style = MaterialTheme.typography.labelLarge
                )
                Slider(
                    value = track.pan,
                    onValueChange = onPanChange,
                    valueRange = Track.PAN_RANGE
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = track.isMuted,
                        onClick = onToggleMute,
                        label = { Text("Silenciar (M)") }
                    )
                    FilterChip(
                        selected = track.isSolo,
                        onClick = onToggleSolo,
                        label = { Text("Solo (S)") }
                    )
                }

                HorizontalDivider()

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Eliminador de Ruido", style = MaterialTheme.typography.labelLarge)
                        Text(
                            text = "Filtro 85 Hz + puerta vocal limpia",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = track.fx.noiseReducer.enabled,
                        onCheckedChange = { enabled ->
                            onNoiseReducerChange(enabled, track.fx.noiseReducer.thresholdDb)
                        }
                    )
                }
                if (track.fx.noiseReducer.enabled) {
                    Text(
                        text = "Sensibilidad puerta: ${track.fx.noiseReducer.thresholdDb.roundToInt()} dB",
                        style = MaterialTheme.typography.labelSmall
                    )
                    Slider(
                        value = track.fx.noiseReducer.thresholdDb,
                        onValueChange = { th -> onNoiseReducerChange(true, th) },
                        valueRange = -60f..-15f
                    )
                }

                HorizontalDivider()

                Text("Efectos rápidos de voz", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    VocalFxPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = track.fx == preset.fxConfig,
                            onClick = { onApplyPreset(preset) },
                            label = { Text(preset.displayName, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                HorizontalDivider()

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onAnalyze) {
                        Text("Detectar BPM/Tono")
                    }
                    TextButton(onClick = onDelete) {
                        Text("Eliminar", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Listo")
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
    errorMessage: String?,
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
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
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

                if (!errorMessage.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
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
                                text = selectedImageName ?: "Portada automática (o elige imagen)",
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
