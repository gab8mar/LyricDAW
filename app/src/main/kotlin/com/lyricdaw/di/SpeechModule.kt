package com.lyricdaw.di

import com.lyricdaw.speech.AndroidSpeechToTextProvider
import com.lyricdaw.speech.SpeechToTextProvider
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class SpeechModule {

    @Binds
    @Singleton
    abstract fun bindSpeechToTextProvider(
        impl: AndroidSpeechToTextProvider
    ): SpeechToTextProvider
}
