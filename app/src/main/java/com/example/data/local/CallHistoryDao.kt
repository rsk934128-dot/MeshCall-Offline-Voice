package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CallHistoryDao {
    @Query("SELECT * FROM call_logs ORDER BY timestamp DESC")
    fun getAllCallLogs(): Flow<List<CallLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCallLog(log: CallLogEntity)

    @Query("DELETE FROM call_logs WHERE id = :id")
    suspend fun deleteCallLogById(id: Long)

    @Query("DELETE FROM call_logs")
    suspend fun clearAllCallLogs()

    @Query("SELECT * FROM saved_peers ORDER BY lastConnectedAt DESC")
    fun getSavedPeers(): Flow<List<SavedPeerEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSavedPeer(peer: SavedPeerEntity)

    @Query("DELETE FROM saved_peers WHERE address = :address")
    suspend fun deleteSavedPeer(address: String)
}
