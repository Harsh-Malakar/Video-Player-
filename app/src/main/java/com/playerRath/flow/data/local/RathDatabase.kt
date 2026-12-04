package com.playerRath.flow.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.playerRath.flow.data.model.LikeState
import com.playerRath.flow.data.model.MediaType

class RathTypeConverters {
    @TypeConverter
    fun fromMediaType(value: MediaType): String = value.name

    @TypeConverter
    fun toMediaType(raw: String): MediaType = runCatching { MediaType.valueOf(raw) }.getOrDefault(MediaType.VIDEO)

    @TypeConverter
    fun fromLikeState(value: LikeState): String = value.name

    @TypeConverter
    fun toLikeState(raw: String): LikeState = runCatching { LikeState.valueOf(raw) }.getOrDefault(LikeState.NONE)
}

@Database(
    entities = [
        MediaItemEntity::class,
        MediaFeedbackEntity::class,
        VideoNoteEntity::class,
        VideoBookmarkEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(RathTypeConverters::class)
abstract class RathDatabase : RoomDatabase() {
    abstract fun mediaDao(): MediaDao
    abstract fun feedbackDao(): FeedbackDao
    abstract fun noteDao(): NoteDao
    abstract fun bookmarkDao(): BookmarkDao

    companion object {
        @Volatile
        private var INSTANCE: RathDatabase? = null

        fun getInstance(context: Context): RathDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    RathDatabase::class.java,
                    "rath_local_media.db",
                ).build().also { INSTANCE = it }
            }
    }
}
