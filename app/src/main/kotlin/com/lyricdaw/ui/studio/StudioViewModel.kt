package com.lyricdaw.ui.studio

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lyricdaw.audio.toTrackFxParams
import com.lyricdaw.core.audio.AudioEngine
import com.lyricdaw.core.audio.TrackHandle
import com.lyricdaw.core.audio.importer.AudioImporter
import com.lyricdaw.core.audio.timing.MusicalTimeConverter
import com.lyricdaw.core.database.model.LyricBlock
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
import kotlin.math.roundToLong

@HiltViewModel
class StudioViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    @ApplicationContext private val context: Context,
    private val projectRepository: ProjectRepository,
    private val fileStorage: ProjectFileStorage,
    private val audioEngine: AudioEngine,
    private val audioImporter: AudioImporter,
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
                        lyrics = content.lyrics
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

            is StudioIntent.ImportAudioTrack -> importAudioTrack(intent.uri)
            is StudioIntent.AnalyzeTrack -> analyzeExistingTrack(intent.trackId)

            is StudioIntent.SetTrackVolume -> updateTrack(intent.trackId) {
                it.copy(volumeDb = intent.volumeDb.coerceIn(Track.VOLUME_DB_RANGE))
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
                    _uiState.update { it.copy(message = "Pista eliminada") }
                }
            }

            is StudioIntent.UpdateComposerText -> {
                _uiState.update { it.copy(composerText = intent.text) }
            }

            StudioIntent.SubmitLyricLine -> submitComposerLine()
            StudioIntent.StartSpeechDictation -> startSpeechDictation()
            StudioIntent.StopSpeechDictation -> speechToTextProvider.stopListening()

            is StudioIntent.CommitLyricBlockPosition -> commitLyricPosition(
                intent.blockId,
                intent.newStartMs
            )

            is StudioIntent.OpenEditBlock -> {
                _uiState.update { it.copy(editingBlock = intent.block) }
            }

            StudioIntent.DismissEditBlock -> {
                _uiState.update { it.copy(editingBlock = null) }
            }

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
                                "Coloca el cabezal dentro del bloque para dividirlo"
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

            is StudioIntent.SetZoom -> {
                _uiState.update { it.copy(dpPerSecond = intent.dpPerSecond.coerceIn(40f, 240f)) }
            }

            is StudioIntent.SetGridSnap -> {
                _uiState.update { it.copy(gridSnap = intent.gridSnap) }
            }

            StudioIntent.MessageShown -> {
                _uiState.update { it.copy(message = null) }
            }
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
                _uiState.update {
                    it.copy(
                        isAnalyzing = false,
                        message = "Pista lista · Detectado: ${analysis.bpm} BPM · ${analysis.musicalKey}"
                    )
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
        val track = Track(
            id = UUID.randomUUID().toString(),
            projectId = projectId,
            name = "Voz ${existingCount + 1}",
            filePath = relPath,
            startOffsetMs = startMs,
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
                    it.copy(message = "Toma guardada · ${analysis.bpm} BPM · ${analysis.musicalKey}")
                }
                return
            }
        }
        _uiState.update { it.copy(message = "Toma grabada") }
    }

    private fun updateTrack(trackId: String, transform: (Track) -> Track) {
        val current = _uiState.value.tracks.firstOrNull { it.track.id == trackId }?.track ?: return
        viewModelScope.launch {
            projectRepository.upsertTrack(transform(current))
        }
    }

    private fun submitComposerLine() {
        val state = _uiState.value
        val text = state.composerText.trim()
        val project = state.project ?: return
        if (text.isEmpty()) return

        val rawStartMs = if (state.isPlaying) {
            state.playheadMs
        } else {
            val endOfLastBlock = state.lyrics.maxOfOrNull { it.endMs } ?: 0L
            maxOf(endOfLastBlock, state.playheadMs)
        }

        val snappedStart = snapIfEnabled(rawStartMs, project, state.gridSnap)
        val defaultDuration = MusicalTimeConverter
            .msPerBar(project.bpm, project.timeSignature.numerator)
            .roundToLong()
            .coerceAtLeast(1500L)

        val newBlock = LyricBlock(
            id = UUID.randomUUID().toString(),
            projectId = project.id,
            trackId = state.tracks.firstOrNull()?.track?.id,
            text = text,
            startMs = snappedStart,
            durationMs = defaultDuration
        )

        _uiState.update { it.copy(composerText = "") }
        viewModelScope.launch {
            projectRepository.upsertLyricBlock(newBlock)
        }
    }

    private fun startSpeechDictation() {
        val state = _uiState.value
        val project = state.project ?: return
        val captureStartMs = audioEngine.currentPositionMs()

        speechToTextProvider.startListening(
            languageTag = "es-ES",
            onResult = { recognized ->
                val snappedStart = snapIfEnabled(captureStartMs, project, _uiState.value.gridSnap)
                val duration = MusicalTimeConverter
                    .msPerBar(project.bpm, project.timeSignature.numerator)
                    .roundToLong()
                    .coerceAtLeast(1500L)

                val block = LyricBlock(
                    id = UUID.randomUUID().toString(),
                    projectId = project.id,
                    trackId = _uiState.value.tracks.firstOrNull()?.track?.id,
                    text = recognized,
                    startMs = snappedStart,
                    durationMs = duration
                )
                viewModelScope.launch {
                    projectRepository.upsertLyricBlock(block)
                }
            },
            onError = { err ->
                _uiState.update { it.copy(message = err) }
            }
        )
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
        audioEngine.pause()
        audioEngine.clearTracks()
        speechToTextProvider.release()
    }

    companion object {
        private const val WAVEFORM_BUCKETS = 240
    }
}
