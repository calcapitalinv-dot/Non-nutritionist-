package com.example.plate.data

import androidx.room.Dao
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SignsDao {
    @Query(
        """
        SELECT s.*, a.name AS area_name FROM signs s
        JOIN body_areas a ON a.id = s.area_id
        ORDER BY a.sort_order, s.id
        """
    )
    fun observeAll(): Flow<List<SignWithArea>>

    @Query(
        """
        SELECT s.*, a.name AS area_name FROM signs_fts
        JOIN signs s ON s.id = signs_fts.sign_id
        JOIN body_areas a ON a.id = s.area_id
        WHERE signs_fts MATCH :ftsQuery
        ORDER BY a.sort_order, s.id
        """
    )
    fun searchBySign(ftsQuery: String): Flow<List<SignWithArea>>

    @Query(
        """
        SELECT DISTINCT s.*, a.name AS area_name FROM signs s
        JOIN body_areas a ON a.id = s.area_id
        JOIN sign_deficiencies sd ON sd.sign_id = s.id
        JOIN deficiencies d ON d.id = sd.deficiency_id
        WHERE d.name LIKE '%' || :text || '%'
        ORDER BY a.sort_order, s.id
        """
    )
    fun searchByDeficiency(text: String): Flow<List<SignWithArea>>

    @Query(
        """
        SELECT d.* FROM deficiencies d
        JOIN sign_deficiencies sd ON sd.deficiency_id = d.id
        WHERE sd.sign_id = :signId ORDER BY d.name
        """
    )
    suspend fun deficienciesForSign(signId: String): List<DeficiencyEntity>
}
