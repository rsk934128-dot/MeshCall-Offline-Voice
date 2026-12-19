package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "call_logs")
data class CallLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val peerName: String,
    val peerAddress: String,
    val channel: String,
    val direction: String,
    val durationSeconds: Long,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "saved_peers")
data class SavedPeerEntity(
    @PrimaryKey val address: String,
    val name: String,
    val channel: String,
    val port: Int = 49152,
    val lastConnectedAt: Long = System.currentTimeMillis()
)
