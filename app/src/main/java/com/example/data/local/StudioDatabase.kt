package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "local_projects")
data class LocalProjectEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val aspectRatio: String,
    val durationMs: Long,
    val clipCount: Int,
    val audioTrackCount: Int,
    val textLayerCount: Int,
    val resolution: String,
    val fps: Int,
    val draftStatus: String,
    val filterPreset: String,
    val templateId: String?,
    val thumbnailUri: String?,
    val timelineJson: String,
    val exportedFilePath: String?,
    val updatedAtMillis: Long,
    val syncedToCloud: Boolean
)

@Dao
interface LocalProjectDao {
    @Query("SELECT * FROM local_projects WHERE userId = :userId ORDER BY updatedAtMillis DESC")
    fun observeProjects(userId: String): Flow<List<LocalProjectEntity>>

    @Query("SELECT * FROM local_projects WHERE id = :projectId LIMIT 1")
    suspend fun getProject(projectId: String): LocalProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProject(project: LocalProjectEntity)

    @Query("UPDATE local_projects SET title = :title, updatedAtMillis = :updatedAt WHERE id = :projectId")
    suspend fun renameProject(projectId: String, title: String, updatedAt: Long)

    @Query("DELETE FROM local_projects WHERE id = :projectId")
    suspend fun deleteProject(projectId: String)

    @Query("SELECT * FROM local_projects WHERE userId = :userId")
    suspend fun getAllForUser(userId: String): List<LocalProjectEntity>
}

@Database(entities = [LocalProjectEntity::class], version = 1, exportSchema = false)
abstract class StudioDatabase : RoomDatabase() {
    abstract fun projectDao(): LocalProjectDao

    companion object {
        @Volatile
        private var INSTANCE: StudioDatabase? = null

        fun getInstance(context: Context): StudioDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    StudioDatabase::class.java,
                    "maya_studio_local.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
