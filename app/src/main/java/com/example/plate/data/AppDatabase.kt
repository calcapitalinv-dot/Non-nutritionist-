package com.example.plate.data

import android.content.ContentValues
import android.content.Context
import androidx.room.Database
import androidx.room.OnConflictStrategy
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.withTransaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Database(
    entities = [
        BodyAreaEntity::class,
        DeficiencyEntity::class,
        SignEntity::class,
        SignDeficiencyCrossRef::class,
        SignFts::class,
        CollectionSession::class,
        CollectionEntry::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun signsDao(): SignsDao
    abstract fun collectionDao(): CollectionDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "health_app.db",
            )
                .addMigrations(object : Migration(1, 2) {
                    override fun migrate(db: SupportSQLiteDatabase) {
                        seedReferenceData(db, context.applicationContext)
                    }
                })
                .addCallback(SeedCallback(context.applicationContext))
                .build()
                .also { instance = it }
        }
    }
}

@Serializable
private data class SeedDeficiency(val id: String, val name: String, val type: String)

@Serializable
private data class SeedSign(
    val id: String,
    val sign: String,
    @SerialName("deficiency_ids") val deficiencyIds: List<String>,
)

@Serializable
private data class SeedArea(
    val id: String,
    val order: Int,
    val name: String,
    val signs: List<SeedSign>,
)

@Serializable
private data class SeedData(
    val version: Int,
    val deficiencies: List<SeedDeficiency>,
    @SerialName("body_areas") val bodyAreas: List<SeedArea>,
)

/** Seeds reference tables from assets/malnutrition_clinical_signs.json on first database creation. */
private class SeedCallback(private val context: Context) : RoomDatabase.Callback() {
    override fun onCreate(db: SupportSQLiteDatabase) {
        super.onCreate(db)
        seedReferenceData(db, context)
    }
}

private fun seedReferenceData(db: SupportSQLiteDatabase, context: Context) {
    val text = context.assets.open("malnutrition_clinical_signs.json")
        .bufferedReader()
        .use { it.readText() }
    val data = Json { ignoreUnknownKeys = true }.decodeFromString<SeedData>(text)

    fun insert(table: String, vararg pairs: Pair<String, Any>) {
        val values = ContentValues()
        pairs.forEach { (key, value) ->
            if (value is Int) values.put(key, value) else values.put(key, value.toString())
        }
        db.insert(table, OnConflictStrategy.IGNORE, values)
    }

    data.deficiencies.forEach { deficiency ->
        insert(
            "deficiencies",
            "id" to deficiency.id,
            "name" to deficiency.name,
            "type" to deficiency.type,
        )
    }
    data.bodyAreas.forEach { area ->
        insert(
            "body_areas",
            "id" to area.id,
            "name" to area.name,
            "sort_order" to area.order,
        )
        area.signs.forEach { sign ->
            insert("signs", "id" to sign.id, "area_id" to area.id, "sign" to sign.sign)
            val hasFtsEntry = db.query(
                "SELECT 1 FROM signs_fts WHERE sign_id = ? LIMIT 1",
                arrayOf(sign.id),
            ).use { it.moveToFirst() }
            if (!hasFtsEntry) insert("signs_fts", "sign" to sign.sign, "sign_id" to sign.id)
            sign.deficiencyIds.forEach { deficiencyId ->
                insert(
                    "sign_deficiencies",
                    "sign_id" to sign.id,
                    "deficiency_id" to deficiencyId,
                )
            }
        }
    }
}
