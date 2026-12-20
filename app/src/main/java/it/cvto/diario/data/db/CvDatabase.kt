package it.cvto.diario.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ShiftEntity::class,
        ShiftStationEntity::class,
        InterventionEntity::class,
        CustomEquipmentEntity::class,
        WalletCardEntity::class
    ],
    version = 7,
    exportSchema = false
)
abstract class CvDatabase : RoomDatabase() {
    abstract fun dao(): CvDao

    companion object {
        @Volatile
        private var INSTANCE: CvDatabase? = null

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE shifts ADD COLUMN tppEvaluationJson TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE shifts ADD COLUMN tppSheetPhotoPath TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): CvDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CvDatabase::class.java,
                    "diario_cv_torino.db"
                )
                    .addMigrations(MIGRATION_6_7)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
