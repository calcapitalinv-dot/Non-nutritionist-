package com.example.plate.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "body_areas")
data class BodyAreaEntity(
    @PrimaryKey val id: String,
    val name: String,
    @ColumnInfo(name = "sort_order") val sortOrder: Int,
)

@Entity(tableName = "deficiencies")
data class DeficiencyEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: String,
)

@Entity(
    tableName = "signs",
    foreignKeys = [
        ForeignKey(
            entity = BodyAreaEntity::class,
            parentColumns = ["id"],
            childColumns = ["area_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("area_id")],
)
data class SignEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "area_id") val areaId: String,
    val sign: String,
)

@Entity(
    tableName = "sign_deficiencies",
    primaryKeys = ["sign_id", "deficiency_id"],
    foreignKeys = [
        ForeignKey(
            entity = SignEntity::class,
            parentColumns = ["id"],
            childColumns = ["sign_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = DeficiencyEntity::class,
            parentColumns = ["id"],
            childColumns = ["deficiency_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("deficiency_id")],
)
data class SignDeficiencyCrossRef(
    @ColumnInfo(name = "sign_id") val signId: String,
    @ColumnInfo(name = "deficiency_id") val deficiencyId: String,
)

@Fts4(notIndexed = ["sign_id"])
@Entity(tableName = "signs_fts")
data class SignFts(
    @PrimaryKey @ColumnInfo(name = "rowid") val rowId: Int,
    val sign: String,
    @ColumnInfo(name = "sign_id") val signId: String,
)

/** One local collection session represents one assessment in progress. */
@Entity(tableName = "collection_sessions")
data class CollectionSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "started_at") val startedAt: Long,
    val status: String = "OPEN",
)

@Entity(
    tableName = "collection_entries",
    primaryKeys = ["session_id", "sign_id"],
    foreignKeys = [
        ForeignKey(
            entity = CollectionSession::class,
            parentColumns = ["id"],
            childColumns = ["session_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = SignEntity::class,
            parentColumns = ["id"],
            childColumns = ["sign_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("sign_id")],
)
data class CollectionEntry(
    @ColumnInfo(name = "session_id") val sessionId: Long,
    @ColumnInfo(name = "sign_id") val signId: String,
    @ColumnInfo(name = "picked_at") val pickedAt: Long,
)

data class SignWithArea(
    @androidx.room.Embedded val sign: SignEntity,
    @ColumnInfo(name = "area_name") val areaName: String,
)

data class LikelyDeficiency(
    @androidx.room.Embedded val deficiency: DeficiencyEntity,
    val matches: Int,
)
