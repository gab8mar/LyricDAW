package com.lyricdaw.ui.studio

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lyricdaw.audio.VocalFxPreset
import com.lyricdaw.audio.toTrackFxParams
import com.lyricdaw.core.audio.AudioEngine
import com.lyricdaw.core.audio.BluetoothAudioRouter
import com.lyricdaw.core.audio.TrackHandle
import com.lyricdaw.core.audio.export.MixTrackInput
import com.lyricdaw.core.audio.export.Mp4VideoExporter
import com.lyricdaw.core.audio.export.OfflineWavMixer
import com.lyricdaw.core.audio.importer.AudioImporter
import com.lyricdaw.core.audio.sfx.SoundEffectGenerator
import com.lyricdaw.core.audio.sfx.SoundEffectPreset
import com.lyricdaw.core.audio.timing.MusicalTimeConverter
import com.lyricdaw.core.database.model.LyricBlock
import com.lyricdaw.core.database.model.NoiseReducerConfig
import com.lyricdaw.core.database.model.Project
import com.lyricdaw.core.database.model.Track
import com.lyricdaw.core.database.repository.ProjectRepository
import com.lyricdaw.core.database.storage.ProjectFileStorage
import com.lyricdaw.speech.SpeechToTextProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import kotlin.math.ceil
import kotlin.math.roundToLong

@HiltViewModel
class StudioViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    @ApplicationContext private val context: Context,
    private val projectRepository: ProjectRepository,
    private val fileStorage: ProjectFileStorage,
    private val audioEngine: AudioEngine,
    private val bluetoothAudioRouter: BluetoothAudioRouter,
    private val audioImporter: AudioImporter,
    private val mp4VideoExporter: Mp4VideoExporter,
    private val speechToTextProvider: SpeechToTextProvider
) : ViewModel() {

    private val projectId: String = checkNotNull(savedStateHandle["projectId"]) {
        "projectId route argument is required"
    }

    private data class EngineTrackEntry(
        val filePath: String,
        val handle: TrackHandle,
        val waveform: FloatArray
    )

    private val loadedEntries = mutableMapOf<String, EngineTrackEntry>()

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    init {
        audioEngine.openStreams()
        observeProjectContent()
        observeTransport()
        observeBluetooth()
        observeSpeechState()
        observeForcedRecordings()
    }

    private fun observeProjectContent() {
        viewModelScope.launch {
            projectRepository.observeProject(projectId).collectLatest { content ->
                if (content == null) return@collectLatest
                syncTracksWithEngine(content.tracks)
                _uiState.update { state ->
                    val mergedTracks = content.tracks.map { trk ->
                        val entry = loadedEntries[trk.id]
                        LoadedTrackUi(
                            track = trk,
                            handle = entry?.handle ?: TrackHandle.INVALID,
                            waveform = entry?.waveform ?: FloatArray(0),
                            peak = state.tracks.firstOrNull { it.track.id == trk.id }?.peak ?: 0f
                        )
                    }
                    state.copy(
                        project = content.project,
                        tracks = mergedTracks,
                        lyrics = content.lyrics,
                        isBluetoothConnected = bluetoothAudioRouter.isBluetoothAudioConnected()
                    )
                }
            }
        }
    }

    private fun observeTransport() {
        viewModelScope.launch {
            audioEngine.transportState.collectLatest { transport ->
                _uiState.update {
                    it.copy(
                        isPlaying = transport.isPlaying,
                        isRecording = transport.isRecording
                    )
                }
            }
        }
    }

    private fun observeBluetooth() {
        viewModelScope.launch {
            bluetoothAudioRouter.isBluetoothLiveMode.collectLatest { active ->
                _uiState.update {
                    it.copy(
                        isBluetoothLiveMode = active,
                        isBluetoothConnected = bluetoothAudioRouter.isBluetoothAudioConnected()
                    )
                }
            }
        }
    }

    private fun observeSpeechState() {
        viewModelScope.launch {
            speechToTextProvider.isListening.collectLatest { listening ->
                _uiState.update { it.copy(isListeningSpeech = listening) }
            }
        }
    }

    private fun observeForcedRecordings() {
        viewModelScope.launch {
            audioEngine.lastForcedRecording.collectLatest { forced ->
                if (forced != null) {
                    audioEngine.clearForcedRecording()
                    persistRecordedTrack(forced.file, forced.startMs)
                }
            }
        }
    }

    private suspend fun syncTracksWithEngine(tracks: List<Track>) = withContext(Dispatchers.IO) {
        val currentIds = tracks.map { it.id }.toSet()
        val removedIds = loadedEntries.keys.filter { it !in currentIds }
        for (id in removedIds) {
            loadedEntries.remove(id)?.let { entry ->
                audioEngine.unloadTrack(entry.handle)
            }
        }

        for (track in tracks) {
            val existing = loadedEntries[track.id]
            val entry = if (existing != null && existing.filePath == track.filePath && existing.handle.isValid) {
                existing
            } else {
                existing?.let { audioEngine.unloadTrack(it.handle) }
                val file = runCatching {
                    fileStorage.resolveRelative(projectId, track.filePath)
                }.getOrNull()
                if (file != null && file.exists()) {
                    val handle = audioEngine.loadTrack(file, track.startOffsetMs)
                    val waveform = if (handle.isValid) {
                        audioEngine.computeWaveform(handle, WAVEFORM_BUCKETS)
                    } else {
                        FloatArray(0)
                    }
                    EngineTrackEntry(track.filePath, handle, waveform).also {
                        loadedEntries[track.id] = it
                    }
                } else {
                    EngineTrackEntry(track.filePath, TrackHandle.INVALID, FloatArray(0)).also {
                        loadedEntries[track.id] = it
                    }
                }
            }

            if (entry.handle.isValid) {
                audioEngine.setTrackVolumeDb(entry.handle, track.volumeDb)
                audioEngine.setTrackPan(entry.handle, track.pan)
                audioEngine.setTrackMute(entry.handle, track.isMuted)
                audioEngine.setTrackSolo(entry.handle, track.isSolo)
                audioEngine.setTrackOffsetMs(entry.handle, track.startOffsetMs)
                audioEngine.applyFx(entry.handle, track.fx.toTrackFxParams())
            }
        }
    }

    fun isDirectSpeechAvailable(): Boolean = speechToTextProvider.isDirectRecognizerAvailable()

    fun currentPlayheadMs(): Long = audioEngine.currentPositionMs()

    fun pollRealtime() {
        val posMs = audioEngine.currentPositionMs()
        val peaks = audioEngine.readPeakLevels()
        _uiState.update { state ->
            val updatedTracks = state.tracks.map { item ->
                val idx = item.handle.value
                val trackPeak = if (idx in peaks.trackPeaks.indices) peaks.trackPeaks[idx] else 0f
                if (trackPeak == item.peak) item else item.copy(peak = trackPeak)
            }
            state.copy(
                playheadMs = posMs,
                masterPeakL = peaks.masterLeft,
                masterPeakR = peaks.masterRight,
                tracks = updatedTracks
            )
        }
    }

    fun onIntent(intent: StudioIntent) {
        when (intent) {
            StudioIntent.TogglePlayPause -> {
                if (_uiState.value.isPlaying) {
                    audioEngine.pause()
                } else {
                    audioEngine.play()
                }
            }

            StudioIntent.Stop -> {
                audioEngine.stop()
                _uiState.update { it.copy(playheadMs = 0L, masterPeakL = 0f, masterPeakR = 0f) }
            }

            is StudioIntent.SeekTo -> {
                val target = intent.positionMs.coerceAtLeast(0L)
                audioEngine.seekToMs(target)
                _uiState.update { it.copy(playheadMs = target) }
            }

            StudioIntent.ToggleRecord -> {
                if (_uiState.value.isRecording) {
                    val result = audioEngine.stopRecording()
                    if (result != null) {
                        viewModelScope.launch {
                            persistRecordedTrack(result.file, result.startMs)
                        }
                    }
                } else {
                    val (_, file) = fileStorage.newRecordingFile(projectId)
                    val started = audioEngine.startRecording(file)
                    if (!started) {
                        file.delete()
                        _uiState.update {
                            it.copy(message = "No se pudo iniciar la grabación (verifica permiso de micrófono)")
                        }
                    }
                }
            }

            StudioIntent.ToggleBluetoothLiveMode -> {
                val next = !_uiState.value.isBluetoothLiveMode
                val ok = bluetoothAudioRouter.setBluetoothLiveMode(next)
                _uiState.update {
                    it.copy(
                        isBluetoothLiveMode = next && ok,
                        isBluetoothConnected = bluetoothAudioRouter.isBluetoothAudioConnected(),
                        message = when {
                            !ok -> "No se pudo activar el audio Bluetooth"
                            next -> "Modo Bluetooth / Carro activado: escucha la pista y graba tu voz encima"
                            else -> "Modo Bluetooth desactivado"
                        }
                    )
                }
            }

            is StudioIntent.ImportAudioTrack -> importAudioTrack(intent.uri)
            is StudioIntent.AnalyzeTrack -> analyzeExistingTrack(intent.trackId)
            StudioIntent.AutoSegmentLyrics -> resegmentLyricsFromState()

            is StudioIntent.OpenTrackOptions -> {
                _uiState.update { it.copy(editingTrackId = intent.trackId) }
            }

            StudioIntent.DismissTrackOptions -> {
                _uiState.update { it.copy(editingTrackId = null) }
            }

            is StudioIntent.SetTrackVolume -> updateTrack(intent.trackId) {
                it.copy(volumeDb = intent.volumeDb.coerceIn(Track.VOLUME_DB_RANGE))
            }

            is StudioIntent.SetTrackPan -> updateTrack(intent.trackId) {
                it.copy(pan = intent.pan.coerceIn(Track.PAN_RANGE))
            }

            is StudioIntent.SetTrackNoiseReducer -> updateTrack(intent.trackId) {
                it.copy(
                    fx = it.fx.copy(
                        noiseReducer = NoiseReducerConfig(
                            enabled = intent.enabled,
                            thresholdDb = intent.thresholdDb.coerceIn(-60f, -15f)
                        )
                    )
                )
            }

            is StudioIntent.ApplyVocalFxPreset -> {
                updateTrack(intent.trackId) {
                    it.copy(fx = intent.preset.fxConfig)
                }
                _uiState.update {
                    it.copy(
                        showVocalFxDialog = false,
                        message = "Efecto aplicado: ${intent.preset.displayName}"
                    )
                }
            }

            is StudioIntent.CommitTrackOffset -> {
                val project = _uiState.value.project ?: return
                val snapped = snapIfEnabled(intent.newOffsetMs.coerceAtLeast(0L), project, _uiState.value.gridSnap)
                updateTrack(intent.trackId) { it.copy(startOffsetMs = snapped) }
            }

            is StudioIntent.ToggleMute -> updateTrack(intent.trackId) {
                it.copy(isMuted = !it.isMuted)
            }

            is StudioIntent.ToggleSolo -> updateTrack(intent.trackId) {
                it.copy(isSolo = !it.isSolo)
            }

            is StudioIntent.DeleteTrack -> {
                viewModelScope.launch {
                    projectRepository.deleteTrack(intent.trackId)
                    _uiState.update { it.copy(editingTrackId = null, message = "Pista eliminada") }
                }
            }

            is StudioIntent.UpdateComposerText -> {
                if (intent.text.endsWith("\n") && intent.text.isNotBlank()) {
                    _uiState.update { it.copy(composerText = intent.text.dropLast(1)) }
                    submitComposerLines()
                } else {
                    _uiState.update { it.copy(composerText = intent.text) }
                }
            }

            StudioIntent.SubmitLyricLine -> submitComposerLines()
            StudioIntent.StartSpeechDictation -> startSpeechDictation()
            StudioIntent.StopSpeechDictation -> speechToTextProvider.stopListening()

            is StudioIntent.CommitLyricBlockPosition -> commitLyricPosition(
                intent.blockId,
                intent.newStartMs
            )

            is StudioIntent.CommitLyricBlockDuration -> commitLyricDuration(
                intent.blockId,
                intent.newDurationMs
            )

            is StudioIntent.OpenEditBlock -> _uiState.update { it.copy(editingBlock = intent.block) }
            StudioIntent.DismissEditBlock -> _uiState.update { it.copy(editingBlock = null) }

            is StudioIntent.SaveEditedBlock -> {
                viewModelScope.launch {
                    projectRepository.upsertLyricBlock(intent.block)
                    _uiState.update { it.copy(editingBlock = null) }
                }
            }

            is StudioIntent.SplitBlockAtPlayhead -> {
                val playhead = _uiState.value.playheadMs
                viewModelScope.launch {
                    val split = projectRepository.splitLyricBlock(intent.blockId, playhead)
                    _uiState.update {
                        it.copy(
                            editingBlock = null,
                            message = if (split != null) {
                                "Bloque dividido"
                            } else {
                                "Coloca la línea vertical dentro del bloque para dividirlo"
                            }
                        )
                    }
                }
            }

            is StudioIntent.DeleteBlock -> {
                viewModelScope.launch {
                    projectRepository.deleteLyricBlocks(listOf(intent.blockId))
                    _uiState.update { it.copy(editingBlock = null) }
                }
            }

            StudioIntent.OpenBpmKeyDialog -> _uiState.update { it.copy(showBpmKeyDialog = true) }
            StudioIntent.DismissBpmKeyDialog -> _uiState.update { it.copy(showBpmKeyDialog = false) }

            is StudioIntent.UpdateBpmAndKey -> {
                viewModelScope.launch {
                    projectRepository.updateMusicalMetadata(
                        projectId = projectId,
                        bpm = intent.bpm,
                        musicalKey = intent.musicalKey
                    )
                    _uiState.update {
                        it.copy(
                            showBpmKeyDialog = false,
                            message = "Actualizado: ${intent.bpm} BPM${intent.musicalKey?.let { k -> " · $k" } ?: ""}"
                        )
                    }
                }
            }

            StudioIntent.OpenShareDialog -> {
                _uiState.update { it.copy(showShareDialog = true, exportError = null) }
            }

            StudioIntent.DismissShareDialog -> {
                _uiState.update { it.copy(showShareDialog = false, exportError = null) }
            }

            StudioIntent.ShareAudioMix -> exportAndShareAudio()
            is StudioIntent.SaveAudioMixLocal -> exportAndSaveAudioLocal(intent.targetUri)
            is StudioIntent.ShareMp4Video -> exportAndShareMp4(intent.imageUri)
            is StudioIntent.SaveMp4VideoLocal -> exportAndSaveMp4Local(intent.imageUri, intent.targetUri)
            StudioIntent.ShareHandled -> _uiState.update { it.copy(pendingShare = null) }

            StudioIntent.OpenAddLayerMenu -> _uiState.update { it.copy(showAddLayerMenu = true) }
            StudioIntent.DismissAddLayerMenu -> _uiState.update { it.copy(showAddLayerMenu = false) }
            StudioIntent.OpenSfxDialog -> _uiState.update { it.copy(showAddLayerMenu = false, showSfxDialog = true) }
            StudioIntent.DismissSfxDialog -> _uiState.update { it.copy(showSfxDialog = false) }
            StudioIntent.OpenVocalFxDialog -> _uiState.update { it.copy(showAddLayerMenu = false, showVocalFxDialog = true) }
            StudioIntent.DismissVocalFxDialog -> _uiState.update { it.copy(showVocalFxDialog = false) }

            is StudioIntent.AddSoundEffect -> addSoundEffectTrack(intent.preset)
            is StudioIntent.AddDictatedLyric -> insertDictatedBlock(intent.text, intent.startMs)

            StudioIntent.FocusLyricComposer -> {
                _uiState.update {
                    it.copy(
                        showAddLayerMenu = false,
                        focusComposerTrigger = it.focusComposerTrigger + 1
                    )
                }
            }

            is StudioIntent.SetZoom -> {
                _uiState.update { it.copy(dpPerSecond = intent.dpPerSecond.coerceIn(40f, 240f)) }
            }

            is StudioIntent.SetGridSnap -> _uiState.update { it.copy(gridSnap = intent.gridSnap) }
            StudioIntent.MessageShown -> _uiState.update { it.copy(message = null) }
        }
    }

    private fun importAudioTrack(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAnalyzing = true) }
            val displayName = resolveDisplayName(uri)
            val (relPath, destFile) = withContext(Dispatchers.IO) {
                fileStorage.newRecordingFile(projectId)
            }

            val importResult = audioImporter.importToWav(uri, destFile)
            if (importResult.isFailure) {
                _uiState.update {
                    it.copy(
                        isAnalyzing = false,
                        message = importResult.exceptionOrNull()?.message
                            ?: "No se pudo importar el audio"
                    )
                }
                return@launch
            }

            val nextIndex = (_uiState.value.tracks.maxOfOrNull { it.track.orderIndex } ?: -1) + 1
            val newTrack = Track(
                id = UUID.randomUUID().toString(),
                projectId = projectId,
                name = displayName,
                filePath = relPath,
                orderIndex = nextIndex
            )
            projectRepository.upsertTrack(newTrack)

            val analysis = withContext(Dispatchers.Default) {
                audioEngine.analyzeWavFile(destFile)
            }
            if (analysis != null) {
                projectRepository.updateMusicalMetadata(
                    projectId = projectId,
                    bpm = analysis.bpm,
                    musicalKey = analysis.musicalKey
                )
                val existingLyrics = _uiState.value.lyrics
                val project = _uiState.value.project
                if (existingLyrics.isNotEmpty() && project != null) {
                    val segmented = autoSegmentLyrics(
                        lyrics = existingLyrics,
                        bpm = analysis.bpm,
                        numerator = project.timeSignature.numerator,
                        trackDurationMs = analysis.durationMs,
                        primaryTrackId = newTrack.id
                    )
                    projectRepository.replaceLyrics(projectId, segmented)
                    _uiState.update {
                        it.copy(
                            isAnalyzing = false,
                            message = "Pista lista · ${analysis.bpm} BPM · ${analysis.musicalKey} · ${segmented.size} estrofas segmentadas"
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            isAnalyzing = false,
                            message = "Pista lista · Detectado: ${analysis.bpm} BPM · ${analysis.musicalKey}"
                        )
                    }
                }
            } else {
                _uiState.update {
                    it.copy(isAnalyzing = false, message = "Pista importada")
                }
            }
        }
    }

    private fun analyzeExistingTrack(trackId: String) {
        val loaded = _uiState.value.tracks.firstOrNull { it.track.id == trackId } ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isAnalyzing = true) }
            val file = withContext(Dispatchers.IO) {
                fileStorage.resolveRelative(projectId, loaded.track.filePath)
            }
            val analysis = withContext(Dispatchers.Default) {
                audioEngine.analyzeWavFile(file)
            }
            if (analysis != null) {
                projectRepository.updateMusicalMetadata(
                    projectId = projectId,
                    bpm = analysis.bpm,
                    musicalKey = analysis.musicalKey
                )
                _uiState.update {
                    it.copy(
                        isAnalyzing = false,
                        message = "Detectado: ${analysis.bpm} BPM · ${analysis.musicalKey}"
                    )
                }
            } else {
                _uiState.update {
                    it.copy(isAnalyzing = false, message = "No se pudo analizar la pista")
                }
            }
        }
    }

    private fun resegmentLyricsFromState() {
        val state = _uiState.value
        val project = state.project ?: return
        if (state.lyrics.isEmpty()) return

        viewModelScope.launch {
            val firstTrackFile = state.tracks.firstOrNull()?.let {
                withContext(Dispatchers.IO) { fileStorage.resolveRelative(projectId, it.track.filePath) }
            }
            val trackDurationMs = if (firstTrackFile != null && firstTrackFile.exists()) {
                withContext(Dispatchers.Default) {
                    audioEngine.analyzeWavFile(firstTrackFile)?.durationMs ?: 0L
                }
            } else {
                0L
            }

            val segmented = autoSegmentLyrics(
                lyrics = state.lyrics,
                bpm = project.bpm,
                numerator = project.timeSignature.numerator,
                trackDurationMs = trackDurationMs,
                primaryTrackId = state.tracks.firstOrNull()?.track?.id
            )
            projectRepository.replaceLyrics(projectId, segmented)
            _uiState.update {
                it.copy(message = "${segmented.size} estrofas alineadas por compás (${project.bpm} BPM)")
            }
        }
    }

    private fun autoSegmentLyrics(
        lyrics: List<LyricBlock>,
        bpm: Int,
        numerator: Int,
        trackDurationMs: Long,
        primaryTrackId: String?
    ): List<LyricBlock> {
        val barMs = MusicalTimeConverter.msPerBar(bpm, numerator).roundToLong().coerceAtLeast(500L)
        val sorted = lyrics.sortedBy { it.startMs }
        val count = sorted.size
        val totalBars = if (trackDurationMs > 0L) (trackDurationMs / barMs).toInt() else count * 2
        val startBar = if (totalBars >= count + 2) 1 else 0
        val barsPerBlock = if (count > 0) {
            ((totalBars - startBar) / count).coerceIn(1, 4)
        } else {
            1
        }
        val blockDurationMs = (barsPerBlock * barMs).coerceAtLeast(1000L)

        return sorted.mapIndexed { idx, block ->
            block.copy(
                trackId = block.trackId ?: primaryTrackId,
                startMs = (startBar + idx * barsPerBlock) * barMs,
                durationMs = blockDurationMs
            )
        }
    }

    private suspend fun persistRecordedTrack(file: File, startMs: Long) {
        if (!file.exists() || file.length() <= 44L) {
            file.delete()
            return
        }
        val projectDir = fileStorage.projectDir(projectId).canonicalPath
        val filePathCanonical = file.canonicalPath
        val relPath = filePathCanonical
            .removePrefix(projectDir)
            .trimStart(File.separatorChar, '/')
            .replace('\\', '/')

        val existingCount = _uiState.value.tracks.size
        val defaultFx = if (_uiState.value.isBluetoothLiveMode) {
            VocalFxPreset.LIVE_CAR_CLEAN.fxConfig
        } else {
            VocalFxPreset.CLEAN_STUDIO.fxConfig
        }
        val track = Track(
            id = UUID.randomUUID().toString(),
            projectId = projectId,
            name = "Voz ${existingCount + 1}",
            filePath = relPath,
            startOffsetMs = startMs,
            fx = defaultFx,
            orderIndex = existingCount
        )
        projectRepository.upsertTrack(track)

        val currentProject = _uiState.value.project
        if (existingCount == 0 && currentProject?.musicalKey == null) {
            val analysis = withContext(Dispatchers.Default) {
                audioEngine.analyzeWavFile(file)
            }
            if (analysis != null) {
                projectRepository.updateMusicalMetadata(projectId, analysis.bpm, analysis.musicalKey)
                _uiState.update {
                    it.copy(message = "Toma guardada limpia · ${analysis.bpm} BPM · ${analysis.musicalKey}")
                }
                return
            }
        }
        _uiState.update { it.copy(message = "Toma grabada con reductor de ruido activo") }
    }

    private fun updateTrack(trackId: String, transform: (Track) -> Track) {
        val current = _uiState.value.tracks.firstOrNull { it.track.id == trackId }?.track ?: return
        viewModelScope.launch {
            projectRepository.upsertTrack(transform(current))
        }
    }

    private fun submitComposerLines() {
        val state = _uiState.value
        val rawText = state.composerText
        val project = state.project ?: return
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return

        val barMs = MusicalTimeConverter
            .msPerBar(project.bpm, project.timeSignature.numerator)
            .roundToLong()
            .coerceAtLeast(500L)

        var nextCycleStartMs = if (state.isPlaying) {
            snapIfEnabled(state.playheadMs, project, state.gridSnap)
        } else {
            val endOfLastBlock = state.lyrics.maxOfOrNull { it.endMs } ?: 0L
            val anchor = maxOf(endOfLastBlock, state.playheadMs)
            if (anchor == 0L) {
                0L
            } else {
                ceil(anchor.toDouble() / barMs.toDouble()).toLong() * barMs
            }
        }

        val newBlocks = lines.map { lineText ->
            val block = LyricBlock(
                id = UUID.randomUUID().toString(),
                projectId = project.id,
                trackId = state.tracks.firstOrNull()?.track?.id,
                text = lineText,
                startMs = nextCycleStartMs,
                durationMs = barMs
            )
            nextCycleStartMs += barMs
            block
        }

        _uiState.update { it.copy(composerText = "") }
        viewModelScope.launch {
            newBlocks.forEach { block ->
                projectRepository.upsertLyricBlock(block)
            }
        }
    }

    private fun startSpeechDictation() {
        val captureStartMs = audioEngine.currentPositionMs()
        speechToTextProvider.startListening(
            languageTag = "es-ES",
            onResult = { recognized ->
                insertDictatedBlock(recognized, captureStartMs)
            },
            onError = { err ->
                _uiState.update { it.copy(message = err) }
            }
        )
    }

    private fun insertDictatedBlock(recognized: String, captureStartMs: Long) {
        val project = _uiState.value.project ?: return
        val clean = recognized.trim()
        if (clean.isEmpty()) return
        val snappedStart = snapIfEnabled(captureStartMs, project, _uiState.value.gridSnap)
        val duration = MusicalTimeConverter
            .msPerBar(project.bpm, project.timeSignature.numerator)
            .roundToLong()
            .coerceAtLeast(1500L)

        val block = LyricBlock(
            id = UUID.randomUUID().toString(),
            projectId = project.id,
            trackId = _uiState.value.tracks.firstOrNull()?.track?.id,
            text = clean,
            startMs = snappedStart,
            durationMs = duration
        )
        viewModelScope.launch {
            projectRepository.upsertLyricBlock(block)
        }
    }

    private fun addSoundEffectTrack(preset: SoundEffectPreset) {
        val project = _uiState.value.project ?: return
        val insertOffsetMs = audioEngine.currentPositionMs()
        viewModelScope.launch {
            _uiState.update { it.copy(showSfxDialog = false, isAnalyzing = true) }
            val (relPath, destFile) = withContext(Dispatchers.IO) {
                fileStorage.newRecordingFile(projectId)
            }
            val genResult = SoundEffectGenerator.generateWav(
                preset = preset,
                outputFile = destFile,
                sampleRate = project.sampleRate
            )
            if (genResult.isFailure) {
                _uiState.update {
                    it.copy(
                        isAnalyzing = false,
                        message = "No se pudo generar el efecto de sonido"
                    )
                }
                return@launch
            }

            val nextIndex = (_uiState.value.tracks.maxOfOrNull { it.track.orderIndex } ?: -1) + 1
            val sfxTrack = Track(
                id = UUID.randomUUID().toString(),
                projectId = projectId,
                name = "SFX · ${preset.displayName}",
                filePath = relPath,
                startOffsetMs = insertOffsetMs,
                orderIndex = nextIndex
            )
            projectRepository.upsertTrack(sfxTrack)
            _uiState.update {
                it.copy(
                    isAnalyzing = false,
                    message = "Efecto agregado: ${preset.displayName}"
                )
            }
        }
    }

    private fun commitLyricPosition(blockId: String, newStartMs: Long) {
        val state = _uiState.value
        val project = state.project ?: return
        val existing = state.lyrics.firstOrNull { it.id == blockId } ?: return
        val snapped = snapIfEnabled(newStartMs.coerceAtLeast(0L), project, state.gridSnap)
        viewModelScope.launch {
            projectRepository.upsertLyricBlock(existing.copy(startMs = snapped))
        }
    }

    private fun commitLyricDuration(blockId: String, newDurationMs: Long) {
        val state = _uiState.value
        val project = state.project ?: return
        val existing = state.lyrics.firstOrNull { it.id == blockId } ?: return
        val sub = state.gridSnap.subdivisionPerBeat
        val snappedDuration = if (sub != null) {
            val endSnapped = MusicalTimeConverter.snapToGrid(
                ms = existing.startMs + newDurationMs.coerceAtLeast(500L),
                bpm = project.bpm,
                subdivisionPerBeat = sub
            )
            (endSnapped - existing.startMs).coerceAtLeast(500L)
        } else {
            newDurationMs.coerceAtLeast(500L)
        }
        viewModelScope.launch {
            projectRepository.upsertLyricBlock(existing.copy(durationMs = snappedDuration))
        }
    }

    private fun exportAndShareAudio() {
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true, exportError = null) }
            val safeName = safeProjectFileName()
            val outFile = File(exportCacheDir(), "$safeName.wav")
            val result = bounceProjectMix(outFile)
            result.onSuccess {
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        showShareDialog = false,
                        pendingShare = PendingShare(
                            file = outFile,
                            mimeType = "audio/wav",
                            chooserTitle = "Compartir audio de ${it.project?.title ?: "LyricDAW"}"
                        )
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        exportError = err.message ?: "No se pudo exportar el audio"
                    )
                }
            }
        }
    }

    private fun exportAndSaveAudioLocal(targetUri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true, exportError = null) }
            val tempFile = File(exportCacheDir(), "temp_mix_${System.currentTimeMillis()}.wav")
            val bounceResult = bounceProjectMix(tempFile)
            val saveResult = bounceResult.mapCatching {
                withContext(Dispatchers.IO) {
                    val outStream = context.contentResolver.openOutputStream(targetUri)
                        ?: throw IllegalStateException("No se pudo abrir el archivo de destino")
                    outStream.use { out ->
                        tempFile.inputStream().use { input -> input.copyTo(out) }
                    }
                }
            }
            tempFile.delete()
            saveResult.onSuccess {
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        showShareDialog = false,
                        message = "Audio guardado en dispositivo"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        exportError = err.message ?: "No se pudo guardar el audio"
                    )
                }
            }
        }
    }

    private fun exportAndShareMp4(imageUri: Uri?) {
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true, exportError = null) }
            val safeName = safeProjectFileName()
            val tempWav = File(exportCacheDir(), "temp_mp4_${System.currentTimeMillis()}.wav")
            val outMp4 = File(exportCacheDir(), "$safeName.mp4")

            val result = bounceProjectMix(tempWav).mapCatching {
                val title = _uiState.value.project?.title ?: "LyricDAW"
                mp4VideoExporter.exportAudioWithImageToMp4(
                    wavFile = tempWav,
                    imageUri = imageUri,
                    titleOverlay = title,
                    outputMp4File = outMp4
                ).getOrThrow()
            }
            tempWav.delete()

            result.onSuccess {
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        showShareDialog = false,
                        pendingShare = PendingShare(
                            file = outMp4,
                            mimeType = "video/mp4",
                            chooserTitle = "Compartir video de ${it.project?.title ?: "LyricDAW"}"
                        )
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        exportError = err.message ?: "No se pudo crear el video MP4"
                    )
                }
            }
        }
    }

    private fun exportAndSaveMp4Local(imageUri: Uri?, targetUri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true, exportError = null) }
            val tempWav = File(exportCacheDir(), "temp_mp4_wav_${System.currentTimeMillis()}.wav")
            val tempMp4 = File(exportCacheDir(), "temp_mp4_out_${System.currentTimeMillis()}.mp4")

            val result = bounceProjectMix(tempWav).mapCatching {
                val title = _uiState.value.project?.title ?: "LyricDAW"
                mp4VideoExporter.exportAudioWithImageToMp4(
                    wavFile = tempWav,
                    imageUri = imageUri,
                    titleOverlay = title,
                    outputMp4File = tempMp4
                ).getOrThrow()
                withContext(Dispatchers.IO) {
                    val outStream = context.contentResolver.openOutputStream(targetUri)
                        ?: throw IllegalStateException("No se pudo abrir el destino MP4")
                    outStream.use { out ->
                        tempMp4.inputStream().use { input -> input.copyTo(out) }
                    }
                }
            }
            tempWav.delete()
            tempMp4.delete()

            result.onSuccess {
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        showShareDialog = false,
                        message = "Video MP4 guardado en dispositivo"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        exportError = err.message ?: "No se pudo guardar el video MP4"
                    )
                }
            }
        }
    }

    private suspend fun bounceProjectMix(outWavFile: File): Result<Long> {
        val state = _uiState.value
        val sampleRate = state.project?.sampleRate ?: Project.DEFAULT_SAMPLE_RATE
        val mixInputs = withContext(Dispatchers.IO) {
            state.tracks.mapNotNull { loaded ->
                val wav = runCatching {
                    fileStorage.resolveRelative(projectId, loaded.track.filePath)
                }.getOrNull() ?: return@mapNotNull null
                MixTrackInput(
                    wavFile = wav,
                    startOffsetMs = loaded.track.startOffsetMs,
                    volumeDb = loaded.track.volumeDb,
                    pan = loaded.track.pan,
                    isMuted = loaded.track.isMuted,
                    isSolo = loaded.track.isSolo,
                    noiseReducerEnabled = loaded.track.fx.noiseReducer.enabled,
                    noiseReducerThresholdDb = loaded.track.fx.noiseReducer.thresholdDb
                )
            }
        }
        return OfflineWavMixer.bounceToWav(
            tracks = mixInputs,
            outputWavFile = outWavFile,
            targetSampleRate = sampleRate
        )
    }

    private fun exportCacheDir(): File = File(context.cacheDir, "exports").apply {
        if (!exists()) mkdirs()
    }

    private fun safeProjectFileName(): String {
        val raw = _uiState.value.project?.title ?: "LyricDAW"
        return raw.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "LyricDAW" }
    }

    private fun snapIfEnabled(ms: Long, project: Project, gridSnap: GridSnap): Long {
        val sub = gridSnap.subdivisionPerBeat ?: return ms.coerceAtLeast(0L)
        return MusicalTimeConverter.snapToGrid(ms.coerceAtLeast(0L), project.bpm, sub)
    }

    private fun resolveDisplayName(uri: Uri): String {
        val name = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        }.getOrNull()
        return name?.substringBeforeLast('.')?.takeIf { it.isNotBlank() } ?: "Pista"
    }

    override fun onCleared() {
        super.onCleared()
        bluetoothAudioRouter.setBluetoothLiveMode(false)
        audioEngine.pause()
        audioEngine.clearTracks()
        speechToTextProvider.release()
    }

    companion object {
        private const val WAVEFORM_BUCKETS = 240
    }
}
