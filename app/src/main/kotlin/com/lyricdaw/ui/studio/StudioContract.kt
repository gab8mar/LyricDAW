package com.lyricdaw.ui.studio

import android.net.Uri
import com.lyricdaw.audio.VocalFxPreset
import com.lyricdaw.core.audio.TrackHandle
import com.lyricdaw.core.audio.sfx.SoundEffectPreset
import com.lyricdaw.core.database.model.LyricBlock
import com.lyricdaw.core.database.model.Project
import com.lyricdaw.core.database.model.Track
import java.io.File

enum class GridSnap(val label: String, val subdivisionPerBeat: Int?) {
    FREE("Libre", null),
    QUARTER("1/4", 1),
    EIGHTH("1/8", 2)
}

data class PendingShare(
    val file: File,
    val mimeType: String,
    val chooserTitle: String
)

data class LoadedTrackUi(
    val track: Track,
    val handle: TrackHandle,
    val waveform: FloatArray,
    val peak: Float = 0f
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is LoadedTrackUi) return false
        return track == other.track &&
            handle == other.handle &&
            waveform.contentEquals(other.waveform) &&
            peak == other.peak
    }

    override fun hashCode(): Int {
        var result = track.hashCode()
        result = 31 * result + handle.hashCode()
        result = 31 * result + waveform.contentHashCode()
        result = 31 * result + peak.hashCode()
        return result
    }
}

data class StudioUiState(
    val project: Project? = null,
    val tracks: List<LoadedTrackUi> = emptyList(),
    val lyrics: List<LyricBlock> = emptyList(),
    val isPlaying: Boolean = false,
    val isRecording: Boolean = false,
    val isBluetoothLiveMode: Boolean = false,
    val isBluetoothConnected: Boolean = false,
    val isAnalyzing: Boolean = false,
    val isExporting: Boolean = false,
    val exportError: String? = null,
    val isListeningSpeech: Boolean = false,
    val playheadMs: Long = 0L,
    val masterPeakL: Float = 0f,
    val masterPeakR: Float = 0f,
    val dpPerSecond: Float = 90f,
    val gridSnap: GridSnap = GridSnap.QUARTER,
    val composerText: String = "",
    val editingBlock: LyricBlock? = null,
    val editingTrackId: String? = null,
    val showBpmKeyDialog: Boolean = false,
    val showShareDialog: Boolean = false,
    val showAddLayerMenu: Boolean = false,
    val showSfxDialog: Boolean = false,
    val showVocalFxDialog: Boolean = false,
    val focusComposerTrigger: Int = 0,
    val pendingShare: PendingShare? = null,
    val message: String? = null
)

sealed interface StudioIntent {
    data object TogglePlayPause : StudioIntent
    data object Stop : StudioIntent
    data class SeekTo(val positionMs: Long) : StudioIntent
    data object ToggleRecord : StudioIntent
    data object ToggleBluetoothLiveMode : StudioIntent

    data class ImportAudioTrack(val uri: Uri) : StudioIntent
    data class AnalyzeTrack(val trackId: String) : StudioIntent
    data object AutoSegmentLyrics : StudioIntent

    data class OpenTrackOptions(val trackId: String) : StudioIntent
    data object DismissTrackOptions : StudioIntent
    data class SetTrackVolume(val trackId: String, val volumeDb: Float) : StudioIntent
    data class SetTrackPan(val trackId: String, val pan: Float) : StudioIntent
    data class SetTrackNoiseReducer(
        val trackId: String,
        val enabled: Boolean,
        val thresholdDb: Float
    ) : StudioIntent
    data class ApplyVocalFxPreset(val trackId: String, val preset: VocalFxPreset) : StudioIntent
    data class CommitTrackOffset(val trackId: String, val newOffsetMs: Long) : StudioIntent
    data class ToggleMute(val trackId: String) : StudioIntent
    data class ToggleSolo(val trackId: String) : StudioIntent
    data class DeleteTrack(val trackId: String) : StudioIntent

    data class UpdateComposerText(val text: String) : StudioIntent
    data object SubmitLyricLine : StudioIntent
    data object StartSpeechDictation : StudioIntent
    data object StopSpeechDictation : StudioIntent

    data class CommitLyricBlockPosition(val blockId: String, val newStartMs: Long) : StudioIntent
    data class CommitLyricBlockDuration(val blockId: String, val newDurationMs: Long) : StudioIntent
    data class OpenEditBlock(val block: LyricBlock) : StudioIntent
    data object DismissEditBlock : StudioIntent
    data class SaveEditedBlock(val block: LyricBlock) : StudioIntent
    data class SplitBlockAtPlayhead(val blockId: String) : StudioIntent
    data class DeleteBlock(val blockId: String) : StudioIntent

    data object OpenBpmKeyDialog : StudioIntent
    data object DismissBpmKeyDialog : StudioIntent
    data class UpdateBpmAndKey(val bpm: Int, val musicalKey: String?) : StudioIntent

    data object OpenShareDialog : StudioIntent
    data object DismissShareDialog : StudioIntent
    data object ShareAudioMix : StudioIntent
    data class SaveAudioMixLocal(val targetUri: Uri) : StudioIntent
    data class ShareMp4Video(val imageUri: Uri?) : StudioIntent
    data class SaveMp4VideoLocal(val imageUri: Uri?, val targetUri: Uri) : StudioIntent
    data object ShareHandled : StudioIntent

    data object OpenAddLayerMenu : StudioIntent
    data object DismissAddLayerMenu : StudioIntent
    data object OpenSfxDialog : StudioIntent
    data object DismissSfxDialog : StudioIntent
    data object OpenVocalFxDialog : StudioIntent
    data object DismissVocalFxDialog : StudioIntent
    data class AddSoundEffect(val preset: SoundEffectPreset) : StudioIntent
    data class AddDictatedLyric(val text: String, val startMs: Long) : StudioIntent
    data object FocusLyricComposer : StudioIntent

    data class SetZoom(val dpPerSecond: Float) : StudioIntent
    data class SetGridSnap(val gridSnap: GridSnap) : StudioIntent
    data object MessageShown : StudioIntent
}
