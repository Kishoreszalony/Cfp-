package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface CfpDao {
    @Query("SELECT * FROM cfp_calls")
    fun observeAllCalls(): Flow<List<CfpCallEntity>>

    @Query("SELECT * FROM cfp_calls")
    suspend fun getAllCallsSnapshot(): List<CfpCallEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(calls: List<CfpCallEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(call: CfpCallEntity)

    @Query("UPDATE cfp_calls SET isStarred = NOT isStarred WHERE id = :id")
    suspend fun toggleStar(id: String)

    @Query("UPDATE cfp_calls SET isSubmitted = NOT isSubmitted WHERE id = :id")
    suspend fun toggleSubmitted(id: String)

    @Query("UPDATE cfp_calls SET isHidden = NOT isHidden WHERE id = :id")
    suspend fun toggleHidden(id: String)

    @Query("DELETE FROM cfp_calls WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM cfp_calls WHERE source != 'local'")
    suspend fun deleteRemoteCalls()
}

@Database(entities = [CfpCallEntity::class], version = 1, exportSchema = false)
abstract class CfpDatabase : RoomDatabase() {
    abstract fun cfpDao(): CfpDao

    companion object {
        @Volatile
        private var instance: CfpDatabase? = null

        fun getInstance(context: Context): CfpDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    CfpDatabase::class.java,
                    "cfp_desk.db"
                ).build().also { instance = it }
            }
    }
}
