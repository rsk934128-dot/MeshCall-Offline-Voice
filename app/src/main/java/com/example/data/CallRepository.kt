package com.example.data

import com.example.data.local.CallHistoryDao
import com.example.data.local.CallLogEntity
import com.example.data.local.SavedPeerEntity
import com.example.data.model.CallChannel
import com.example.data.model.CallDirection
import kotlinx.coroutines.flow.Flow

class CallRepository(private val dao: CallHistoryDao) {
    val callLogs: Flow<List<CallLogEntity>> = dao.getAllCallLogs()
    val savedPeers: Flow<List<SavedPeerEntity>> = dao.getSavedPeers()

    suspend fun recordCall(
        peerName: String,
        peerAddress: String,
        channel: CallChannel,
        direction: CallDirection,
        durationSeconds: Long
    ) {
        dao.insertCallLog(
            CallLogEntity(
                peerName = peerName.ifBlank { peerAddress },
                peerAddress = peerAddress,
                channel = channel.name,
                direction = direction.name,
                durationSeconds = durationSeconds,
                timestamp = System.currentTimeMillis()
            )
        )
    }

    suspend fun savePeer(
        name: String,
        address: String,
        channel: CallChannel,
        port: Int = 49152
    ) {
        if (channel == CallChannel.SIM || address.isBlank()) return
        dao.upsertSavedPeer(
            SavedPeerEntity(
                address = address,
                name = name.ifBlank { address },
                channel = channel.name,
                port = port,
                lastConnectedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteCallLog(id: Long) = dao.deleteCallLogById(id)

    suspend fun clearAllCallLogs() = dao.clearAllCallLogs()

    suspend fun removeSavedPeer(address: String) = dao.deleteSavedPeer(address)
}
