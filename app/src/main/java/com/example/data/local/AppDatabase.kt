package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [ConsumerEntity::class], version = 4, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
  abstract fun consumerDao(): ConsumerDao

  companion object {
    @Volatile
    private var INSTANCE: AppDatabase? = null

    private fun getExistingColumns(db: SupportSQLiteDatabase, tableName: String): Set<String> {
      val cols = mutableSetOf<String>()
      db.query("PRAGMA table_info($tableName)").use { cursor ->
        val nameIdx = cursor.getColumnIndex("name")
        while (cursor.moveToNext()) {
          if (nameIdx >= 0) {
            cols.add(cursor.getString(nameIdx))
          }
        }
      }
      return cols
    }

    private fun addColumnIfMissing(
      db: SupportSQLiteDatabase,
      tableName: String,
      existingColumns: MutableSet<String>,
      columnName: String,
      columnDefinition: String
    ) {
      if (columnName !in existingColumns) {
        db.execSQL("ALTER TABLE $tableName ADD COLUMN $columnName $columnDefinition")
        existingColumns.add(columnName)
      }
    }

    private val MIGRATION_1_2 = object : Migration(1, 2) {
      override fun migrate(db: SupportSQLiteDatabase) {
        val cols = getExistingColumns(db, "consumers").toMutableSet()
        addColumnIfMissing(db, "consumers", cols, "latitude", "TEXT NOT NULL DEFAULT ''")
        addColumnIfMissing(db, "consumers", cols, "longitude", "TEXT NOT NULL DEFAULT ''")
        addColumnIfMissing(db, "consumers", cols, "locationAccuracyMeters", "TEXT NOT NULL DEFAULT ''")
        addColumnIfMissing(db, "consumers", cols, "locationCapturedAt", "INTEGER NOT NULL DEFAULT 0")
      }
    }

    private val MIGRATION_2_3 = object : Migration(2, 3) {
      override fun migrate(db: SupportSQLiteDatabase) {
        val cols = getExistingColumns(db, "consumers").toMutableSet()
        addColumnIfMissing(db, "consumers", cols, "masterCategory", "TEXT NOT NULL DEFAULT ''")
        addColumnIfMissing(db, "consumers", cols, "masterLoad", "TEXT NOT NULL DEFAULT ''")
        addColumnIfMissing(db, "consumers", cols, "masterConnectionStatus", "TEXT NOT NULL DEFAULT ''")
      }
    }

    private val MIGRATION_3_4 = object : Migration(3, 4) {
      override fun migrate(db: SupportSQLiteDatabase) {
        val cols = getExistingColumns(db, "consumers").toMutableSet()
        addColumnIfMissing(db, "consumers", cols, "assignedMrLoginId", "TEXT NOT NULL DEFAULT ''")
      }
    }

    fun getInstance(context: Context): AppDatabase {
      return INSTANCE ?: synchronized(this) {
        INSTANCE ?: Room.databaseBuilder(
          context.applicationContext,
          AppDatabase::class.java,
          "gridpulse_field.db"
        )
          .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
          .build()
          .also { INSTANCE = it }
      }
    }
  }
}
