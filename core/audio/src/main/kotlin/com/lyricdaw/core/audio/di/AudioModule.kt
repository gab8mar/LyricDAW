package com.lyricdaw.core.audio.di

import com.lyricdaw.core.audio.AudioEngine
import com.lyricdaw.core.audio.OboeAudioEngine
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AudioModule {

    @Binds
    @Singleton
    abstract fun bindAudioEngine(impl: OboeAudioEngine): AudioEngine
}
