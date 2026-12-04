package com.aliasgame.app.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlin.time.TimeSource

@Module
@InstallIn(SingletonComponent::class)
object TimeModule {

    /**
     * The clock for the turn countdown. A monotonic clock only moves forward: unlike the wall
     * clock, it does not jump when the user or the network changes the device time. Tests
     * inject the virtual time of the coroutine test scheduler instead.
     */
    @Provides
    fun provideTimeSource(): TimeSource = TimeSource.Monotonic
}
