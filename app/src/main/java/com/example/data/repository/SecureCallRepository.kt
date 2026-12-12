package com.example.data.repository

import com.example.data.local.CallHistoryDao
import com.example.data.local.CallHistoryEntity
import com.example.data.local.ContactNicknameDao
import com.example.data.local.ContactNicknameEntity
import com.example.model.CallDirection
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SecureCallRepository(
    private val callHistoryDao: CallHistoryDao,
    private val nicknameDao: ContactNicknameDao
) {
    val callHistory: Flow<List<CallHistoryEntity>> = callHistoryDao.observeCallHistory()

    val nicknamesMap: Flow<Map<String, String>> = nicknameDao.observeNicknames().map { list ->
        list.associate { it.peerKey to it.customNickname }
    }

    suspend fun recordCall(
        peerDisplayName: String,
        peerNickname: String,
        direction: CallDirection,
        durationSeconds: Long,
        wasEncrypted: Boolean
    ) {
        callHistoryDao.insertCall(
            CallHistoryEntity(
                peerDisplayName = peerDisplayName,
                peerNickname = peerNickname,
                direction = direction.name,
                durationSeconds = durationSeconds,
                wasEncrypted = wasEncrypted
            )
        )
    }

    suspend fun deleteCall(id: Long) {
        callHistoryDao.deleteCallById(id)
    }

    suspend fun clearCallHistory() {
        callHistoryDao.clearAll()
    }

    suspend fun saveNickname(peerDisplayName: String, nickname: String) {
        val key = normalizePeerKey(peerDisplayName)
        if (key.isBlank()) return
        val cleanNick = nickname.trim()
        if (cleanNick.isEmpty()) {
            nicknameDao.deleteNickname(key)
        } else {
            nicknameDao.upsertNickname(
                ContactNicknameEntity(
                    peerKey = key,
                    customNickname = cleanNick
                )
            )
        }
    }

    companion object {
        fun normalizePeerKey(displayName: String): String =
            displayName.trim().lowercase()
    }
}
