package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
  entities = [EmergencyAlertEntity::class, NeighborContactEntity::class],
  version = 1,
  exportSchema = false,
)
abstract class VecinoSosDatabase : RoomDatabase() {
  abstract fun vecinoSosDao(): VecinoSosDao

  companion object {
    @Volatile private var instance: VecinoSosDatabase? = null

    fun getInstance(context: Context): VecinoSosDatabase =
      instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
                context.applicationContext,
                VecinoSosDatabase::class.java,
                "vecino_sos_db",
              )
              .build()
              .also { instance = it }
        }
  }
}
