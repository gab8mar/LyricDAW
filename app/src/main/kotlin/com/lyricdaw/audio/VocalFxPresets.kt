package com.lyricdaw.audio

import com.lyricdaw.core.database.model.CompressorConfig
import com.lyricdaw.core.database.model.EqConfig
import com.lyricdaw.core.database.model.FxConfig
import com.lyricdaw.core.database.model.NoiseReducerConfig
import com.lyricdaw.core.database.model.ReverbConfig

enum class VocalFxPreset(
    val displayName: String,
    val description: String,
    val fxConfig: FxConfig
) {
    CLEAN_STUDIO(
        displayName = "Voz Limpia Estudio",
        description = "Elimina ruido, compresión vocal suave y brillo",
        fxConfig = FxConfig(
            noiseReducer = NoiseReducerConfig(enabled = true, thresholdDb = -38f),
            eq = EqConfig(lowGainDb = -3f, midGainDb = 1.5f, highGainDb = 2.5f),
            compressor = CompressorConfig(enabled = true, thresholdDb = -18f, ratio = 3.5f, makeupDb = 2.5f),
            reverb = ReverbConfig(enabled = true, roomSize = 0.35f, damping = 0.6f, wet = 0.14f)
        )
    ),
    LIVE_CAR_CLEAN(
        displayName = "Grabación Limpia (Carro / Calle)",
        description = "Supresor fuerte de ruido + filtro grave anti-vibración",
        fxConfig = FxConfig(
            noiseReducer = NoiseReducerConfig(enabled = true, thresholdDb = -30f),
            eq = EqConfig(lowGainDb = -6f, midGainDb = 2.5f, highGainDb = 1.5f),
            compressor = CompressorConfig(enabled = true, thresholdDb = -20f, ratio = 4f, makeupDb = 3f),
            reverb = ReverbConfig(enabled = false)
        )
    ),
    WARM_VOCAL(
        displayName = "Voz Cálida / R&B",
        description = "Graves suaves y reverb íntima",
        fxConfig = FxConfig(
            noiseReducer = NoiseReducerConfig(enabled = true, thresholdDb = -40f),
            eq = EqConfig(lowGainDb = 2.5f, midGainDb = -1f, highGainDb = 1f),
            compressor = CompressorConfig(enabled = true, thresholdDb = -16f, ratio = 3f, makeupDb = 2f),
            reverb = ReverbConfig(enabled = true, roomSize = 0.45f, damping = 0.7f, wet = 0.22f)
        )
    ),
    BRIGHT_POP(
        displayName = "Pop / Trap Brillante",
        description = "Presencia aguda y compresión enérgica",
        fxConfig = FxConfig(
            noiseReducer = NoiseReducerConfig(enabled = true, thresholdDb = -38f),
            eq = EqConfig(lowGainDb = -4f, midGainDb = 2f, highGainDb = 4.5f),
            compressor = CompressorConfig(enabled = true, thresholdDb = -15f, ratio = 4.5f, makeupDb = 3.5f),
            reverb = ReverbConfig(enabled = true, roomSize = 0.55f, damping = 0.45f, wet = 0.20f)
        )
    ),
    ARENA_REVERB(
        displayName = "Reverb Ambiental / Estadio",
        description = "Cola larga espacial para coros y ad-libs",
        fxConfig = FxConfig(
            noiseReducer = NoiseReducerConfig(enabled = true, thresholdDb = -40f),
            eq = EqConfig(lowGainDb = -2f, midGainDb = 0f, highGainDb = 2f),
            compressor = CompressorConfig(enabled = true, thresholdDb = -18f, ratio = 3f, makeupDb = 2f),
            reverb = ReverbConfig(enabled = true, roomSize = 0.88f, damping = 0.35f, wet = 0.45f)
        )
    ),
    RADIO_TELEPHONE(
        displayName = "Efecto Radio / Lo-Fi",
        description = "Voz enfocada en medios estilo megáfono o intro",
        fxConfig = FxConfig(
            noiseReducer = NoiseReducerConfig(enabled = true, thresholdDb = -36f),
            eq = EqConfig(lowGainDb = -14f, midGainDb = 7f, highGainDb = -10f),
            compressor = CompressorConfig(enabled = true, thresholdDb = -22f, ratio = 6f, makeupDb = 4f),
            reverb = ReverbConfig(enabled = true, roomSize = 0.25f, damping = 0.8f, wet = 0.10f)
        )
    ),
    DEEP_BASS(
        displayName = "Voz Profunda / Narrador",
        description = "Refuerzo en frecuencias graves y cuerpo",
        fxConfig = FxConfig(
            noiseReducer = NoiseReducerConfig(enabled = true, thresholdDb = -40f),
            eq = EqConfig(lowGainDb = 5f, midGainDb = 0.5f, highGainDb = -1f),
            compressor = CompressorConfig(enabled = true, thresholdDb = -18f, ratio = 3.5f, makeupDb = 2.5f),
            reverb = ReverbConfig(enabled = false)
        )
    ),
    RAW_DRY(
        displayName = "Natural (Sin efectos)",
        description = "Solo limpieza suave sin ecualización ni reverb",
        fxConfig = FxConfig(
            noiseReducer = NoiseReducerConfig(enabled = false, thresholdDb = -42f),
            eq = EqConfig(0f, 0f, 0f),
            compressor = CompressorConfig(enabled = false),
            reverb = ReverbConfig(enabled = false)
        )
    )
}
