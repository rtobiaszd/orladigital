package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.AmbulanteEntity
import com.example.data.model.LogFiscalizacaoEntity
import com.example.data.model.PingDemandaEntity

@Database(
    entities = [
        AmbulanteEntity::class,
        PingDemandaEntity::class,
        LogFiscalizacaoEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class OrlaDatabase : RoomDatabase() {
    abstract fun orlaDao(): OrlaDao

    companion object {
        @Volatile
        private var INSTANCE: OrlaDatabase? = null

        fun getInstance(context: Context): OrlaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    OrlaDatabase::class.java,
                    "orla_digital.db"
                ).fallbackToDestructiveMigration(dropAllTables = true).build().also { INSTANCE = it }
            }
        }
    }
}
