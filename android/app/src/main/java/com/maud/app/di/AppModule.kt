package com.maud.app.di

import android.content.Context
import androidx.room.Room
import com.maud.app.data.MaudDao
import com.maud.app.data.MaudDatabase
import com.maud.app.transcription.defaultOkHttp
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides
    @Singleton
    fun provideDb(@ApplicationContext context: Context): MaudDatabase =
        Room.databaseBuilder(context, MaudDatabase::class.java, "maud.db")
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    fun provideDao(db: MaudDatabase): MaudDao = db.dao()

    @Provides
    @Singleton
    fun provideOkHttp(): OkHttpClient = defaultOkHttp()

    @Provides
    @Singleton
    fun provideMoshi(): Moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()
}
