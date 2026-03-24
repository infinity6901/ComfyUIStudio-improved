package com.comfyui.studio.data.db

import androidx.room.*
import com.comfyui.studio.data.model.GalleryItem
import kotlinx.coroutines.flow.Flow

@Dao
interface GalleryDao {
    @Query("SELECT * FROM gallery ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<GalleryItem>>

    @Query("SELECT * FROM gallery ORDER BY timestamp DESC")
    suspend fun getAll(): List<GalleryItem>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: GalleryItem)

    @Delete
    suspend fun delete(item: GalleryItem)

    @Query("DELETE FROM gallery WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("DELETE FROM gallery")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM gallery")
    suspend fun count(): Int
}

@Database(entities = [GalleryItem::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun galleryDao(): GalleryDao

    companion object {
        @Volatile private var INSTANCE: AppDatabase? = null

        fun getInstance(context: android.content.Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "comfy_studio.db"
                ).build().also { INSTANCE = it }
            }
    }
}
