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

@Entity(tableName = "call_history")
data class CallHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val peerDisplayName: String,
    val peerNickname: String = "",
    val direction: String, // OUTGOING, INCOMING, MISSED
    val durationSeconds: Long,
    val timestampMillis: Long = System.currentTimeMillis(),
    val wasEncrypted: Boolean = true
)

@Entity(tableName = "contact_nicknames")
data class ContactNicknameEntity(
    @PrimaryKey val peerKey: String, // normalized peer display name
    val customNickname: String,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Dao
interface CallHistoryDao {
    @Query("SELECT * FROM call_history ORDER BY timestampMillis DESC LIMIT 100")
    fun observeCallHistory(): Flow<List<CallHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCall(entry: CallHistoryEntity)

    @Query("DELETE FROM call_history WHERE id = :id")
    suspend fun deleteCallById(id: Long)

    @Query("DELETE FROM call_history")
    suspend fun clearAll()
}

@Dao
interface ContactNicknameDao {
    @Query("SELECT * FROM contact_nicknames ORDER BY updatedAtMillis DESC")
    fun observeNicknames(): Flow<List<ContactNicknameEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNickname(entity: ContactNicknameEntity)

    @Query("DELETE FROM contact_nicknames WHERE peerKey = :peerKey")
    suspend fun deleteNickname(peerKey: String)
}

@Database(
    entities = [CallHistoryEntity::class, ContactNicknameEntity::class],
    version = 1,
    exportSchema = false
)
abstract class SecureCallDatabase : RoomDatabase() {
    abstract fun callHistoryDao(): CallHistoryDao
    abstract fun contactNicknameDao(): ContactNicknameDao

    companion object {
        @Volatile
        private var INSTANCE: SecureCallDatabase? = null

        fun getInstance(context: Context): SecureCallDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SecureCallDatabase::class.java,
                    "securecall_local.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
