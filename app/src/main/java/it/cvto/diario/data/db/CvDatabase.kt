package it.cvto.diario.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ShiftEntity::class,
        ShiftStationEntity::class,
        InterventionEntity::class,
        CustomEquipmentEntity::class,
        WalletCardEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class CvDatabase : RoomDatabase() {
    abstract fun dao(): CvDao

    companion object {
        @Volatile
        private var INSTANCE: CvDatabase? = null

        fun getInstance(context: Context): CvDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CvDatabase::class.java,
                    "diario_cv_torino.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
