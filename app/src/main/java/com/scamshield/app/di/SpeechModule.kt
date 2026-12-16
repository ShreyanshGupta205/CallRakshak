package com.scamshield.app.di

import com.scamshield.app.speech.OfflineSpeechBackend
import com.scamshield.app.speech.SherpaOnnxSpeechBackend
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
    abstract fun bindOfflineSpeechBackend(
        impl: SherpaOnnxSpeechBackend
    ): OfflineSpeechBackend
}
