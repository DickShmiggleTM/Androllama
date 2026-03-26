package com.dickshmiggletm.androllama.di

import android.content.Context
import androidx.room.Room
import com.dickshmiggletm.androllama.data.db.AndrollamaDatabase
import com.dickshmiggletm.androllama.data.db.dao.ConversationDao
import com.dickshmiggletm.androllama.data.db.dao.LogDao
import com.dickshmiggletm.androllama.data.db.dao.RagDao
import com.dickshmiggletm.androllama.data.db.dao.ToolDao
import com.dickshmiggletm.androllama.data.db.dao.WebSearchCacheDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AndrollamaDatabase =
        Room.databaseBuilder(
            context,
            AndrollamaDatabase::class.java,
            AndrollamaDatabase.DATABASE_NAME
        )
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    fun provideConversationDao(db: AndrollamaDatabase): ConversationDao = db.conversationDao()

    @Provides
    fun provideToolDao(db: AndrollamaDatabase): ToolDao = db.toolDao()

    @Provides
    fun provideRagDao(db: AndrollamaDatabase): RagDao = db.ragDao()

    @Provides
    fun provideLogDao(db: AndrollamaDatabase): LogDao = db.logDao()

    @Provides
    fun provideWebSearchCacheDao(db: AndrollamaDatabase): WebSearchCacheDao = db.webSearchCacheDao()
}
