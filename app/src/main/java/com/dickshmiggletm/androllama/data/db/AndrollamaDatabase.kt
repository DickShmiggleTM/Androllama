package com.dickshmiggletm.androllama.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import com.dickshmiggletm.androllama.data.db.dao.ConversationDao
import com.dickshmiggletm.androllama.data.db.dao.LogDao
import com.dickshmiggletm.androllama.data.db.dao.RagDao
import com.dickshmiggletm.androllama.data.db.dao.ToolDao
import com.dickshmiggletm.androllama.data.db.dao.WebSearchCacheDao
import com.dickshmiggletm.androllama.data.db.entities.AppLogEntity
import com.dickshmiggletm.androllama.data.db.entities.ConversationEntity
import com.dickshmiggletm.androllama.data.db.entities.MessageEntity
import com.dickshmiggletm.androllama.data.db.entities.RagChunkEntity
import com.dickshmiggletm.androllama.data.db.entities.RagDocumentEntity
import com.dickshmiggletm.androllama.data.db.entities.ToolEntity
import com.dickshmiggletm.androllama.data.db.entities.WebSearchCacheEntity

@Database(
    entities = [
        ConversationEntity::class,
        MessageEntity::class,
        ToolEntity::class,
        RagDocumentEntity::class,
        RagChunkEntity::class,
        AppLogEntity::class,
        WebSearchCacheEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class AndrollamaDatabase : RoomDatabase() {
    abstract fun conversationDao(): ConversationDao
    abstract fun toolDao(): ToolDao
    abstract fun ragDao(): RagDao
    abstract fun logDao(): LogDao
    abstract fun webSearchCacheDao(): WebSearchCacheDao

    companion object {
        const val DATABASE_NAME = "androllama.db"
    }
}
