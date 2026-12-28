package com.example.data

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

@Entity(tableName = "extraction_records")
data class ExtractionRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val archiveName: String,
    val outputFolderName: String,
    val outputPath: String,
    val isSafOutput: Boolean,
    val outputRootUri: String?,
    val detectedEngine: String,
    val filesExtracted: Int,
    val skippedFiles: Int,
    val bytesWritten: Long,
    val durationMs: Long,
    val categorySummaryJson: String,
    val colorsCsv: String,
    val timestampMs: Long = System.currentTimeMillis()
)

@Dao
interface ExtractionRecordDao {
    @Query("SELECT * FROM extraction_records ORDER BY timestampMs DESC")
    fun observeAll(): Flow<List<ExtractionRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: ExtractionRecord): Long

    @Query("DELETE FROM extraction_records WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM extraction_records")
    suspend fun deleteAll()
}

@Database(entities = [ExtractionRecord::class], version = 1, exportSchema = false)
abstract class ApkForgeDatabase : RoomDatabase() {
    abstract fun extractionRecordDao(): ExtractionRecordDao

    companion object {
        @Volatile
        private var instance: ApkForgeDatabase? = null

        fun getInstance(context: Context): ApkForgeDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ApkForgeDatabase::class.java,
                    "apk_forge_vault.db"
                ).build().also { instance = it }
            }
        }
    }
}

class ExtractionHistoryRepository(private val dao: ExtractionRecordDao) {
    val records: Flow<List<ExtractionRecord>> = dao.observeAll()

    suspend fun save(record: ExtractionRecord): Long = dao.insert(record)

    suspend fun delete(id: Long) = dao.deleteById(id)

    suspend fun clearAll() = dao.deleteAll()
}
