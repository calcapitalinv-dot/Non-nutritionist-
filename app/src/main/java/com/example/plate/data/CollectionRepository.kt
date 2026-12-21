package com.example.plate.data

import androidx.room.withTransaction
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

@OptIn(ExperimentalCoroutinesApi::class)
class CollectionRepository(private val db: AppDatabase) {
    private val signs = db.signsDao()
    private val collection = db.collectionDao()

    /** Search sign text and deficiency names; an empty query lists every sign. */
    fun search(raw: String): Flow<List<SignWithArea>> {
        val words = raw.lowercase()
            .split(Regex("\\s+"))
            .map { word -> word.filter(Char::isLetterOrDigit) }
            .filter(String::isNotEmpty)
        if (words.isEmpty()) return signs.observeAll()
        val ftsQuery = words.joinToString(" ") { "$it*" }
        return combine(
            signs.searchBySign(ftsQuery),
            signs.searchByDeficiency(raw.trim()),
        ) { bySign, byDeficiency ->
            (bySign + byDeficiency).distinctBy { it.sign.id }
        }
    }

    /** Selecting a sign opens a collection session if needed. */
    suspend fun pick(signId: String) = db.withTransaction {
        val session = collection.openSession()
            ?: CollectionSession(startedAt = System.currentTimeMillis()).let { newSession ->
                newSession.copy(id = collection.insertSession(newSession))
            }
        collection.insertEntry(CollectionEntry(session.id, signId, System.currentTimeMillis()))
    }

    /** Removes the empty session after its last sign is unselected. */
    suspend fun unpick(signId: String) = db.withTransaction {
        val session = collection.openSession() ?: return@withTransaction
        collection.deleteEntry(session.id, signId)
        if (collection.countEntries(session.id) == 0) collection.deleteSession(session.id)
    }

    suspend fun submit() = db.withTransaction {
        collection.openSession()?.let { collection.submitSession(it.id) }
    }

    val openSession: Flow<CollectionSession?> = collection.observeOpenSession()

    val pickedIds: Flow<Set<String>> = openSession.flatMapLatest { session ->
        if (session == null) flowOf(emptySet())
        else collection.observePickedIds(session.id).map { it.toSet() }
    }

    val pickedSigns: Flow<List<SignWithArea>> = openSession.flatMapLatest { session ->
        if (session == null) flowOf(emptyList())
        else collection.observePicked(session.id)
    }

    val likelyDeficiencies: Flow<List<LikelyDeficiency>> = openSession.flatMapLatest { session ->
        if (session == null) flowOf(emptyList())
        else collection.observeLikelyDeficiencies(session.id)
    }

    val history: Flow<List<CollectionSession>> = collection.observeHistory()
}
