package com.example.plate.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CollectionDao {
    @Query("SELECT * FROM collection_sessions WHERE status = 'OPEN' ORDER BY id DESC LIMIT 1")
    suspend fun openSession(): CollectionSession?

    @Insert
    suspend fun insertSession(session: CollectionSession): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEntry(entry: CollectionEntry)

    @Query("DELETE FROM collection_entries WHERE session_id = :sid AND sign_id = :signId")
    suspend fun deleteEntry(sid: Long, signId: String)

    @Query("SELECT COUNT(*) FROM collection_entries WHERE session_id = :sid")
    suspend fun countEntries(sid: Long): Int

    @Query("DELETE FROM collection_sessions WHERE id = :sid")
    suspend fun deleteSession(sid: Long)

    @Query("UPDATE collection_sessions SET status = 'SUBMITTED' WHERE id = :sid")
    suspend fun submitSession(sid: Long)

    @Query("SELECT * FROM collection_sessions WHERE status = 'OPEN' ORDER BY id DESC LIMIT 1")
    fun observeOpenSession(): Flow<CollectionSession?>

    @Query("SELECT sign_id FROM collection_entries WHERE session_id = :sid")
    fun observePickedIds(sid: Long): Flow<List<String>>

    @Query(
        """
        SELECT s.*, a.name AS area_name FROM collection_entries e
        JOIN signs s ON s.id = e.sign_id
        JOIN body_areas a ON a.id = s.area_id
        WHERE e.session_id = :sid ORDER BY a.sort_order, s.id
        """
    )
    fun observePicked(sid: Long): Flow<List<SignWithArea>>

    /** Ranks associated deficiencies by number of selected signs. */
    @Query(
        """
        SELECT d.*, COUNT(*) AS matches FROM collection_entries e
        JOIN sign_deficiencies sd ON sd.sign_id = e.sign_id
        JOIN deficiencies d ON d.id = sd.deficiency_id
        WHERE e.session_id = :sid
        GROUP BY d.id ORDER BY matches DESC, d.name
        """
    )
    fun observeLikelyDeficiencies(sid: Long): Flow<List<LikelyDeficiency>>

    @Query("SELECT * FROM collection_sessions WHERE status = 'SUBMITTED' ORDER BY id DESC")
    fun observeHistory(): Flow<List<CollectionSession>>
}
