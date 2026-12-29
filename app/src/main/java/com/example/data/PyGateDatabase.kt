package com.example.data

import android.content.Context
import android.content.SharedPreferences
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.model.GateMode
import com.example.model.JourneyLogEntity
import com.example.model.MockCardEntity

@Database(
    entities = [MockCardEntity::class, JourneyLogEntity::class],
    version = 1,
    exportSchema = false
)
abstract class PyGateDatabase : RoomDatabase() {
    abstract fun mockCardDao(): MockCardDao
    abstract fun journeyLogDao(): JourneyLogDao

    companion object {
        @Volatile
        private var INSTANCE: PyGateDatabase? = null

        fun getInstance(context: Context): PyGateDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PyGateDatabase::class.java,
                    "py_gate_demo.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

class GateSettingsStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var gateMode: GateMode
        get() = GateMode.fromStorage(prefs.getString(KEY_GATE_MODE, GateMode.ENTRY.storageValue))
        set(value) {
            prefs.edit().putString(KEY_GATE_MODE, value.storageValue).apply()
        }

    var stationCode: String
        get() = prefs.getString(KEY_STATION_CODE, DEFAULT_STATION_CODE) ?: DEFAULT_STATION_CODE
        set(value) {
            prefs.edit().putString(KEY_STATION_CODE, value).apply()
        }

    var hasSeededDemoCards: Boolean
        get() = prefs.getBoolean(KEY_SEEDED_CARDS, false)
        set(value) {
            prefs.edit().putBoolean(KEY_SEEDED_CARDS, value).apply()
        }

    companion object {
        private const val PREFS_NAME = "py_gate_settings"
        private const val KEY_GATE_MODE = "gate_mode"
        private const val KEY_STATION_CODE = "station_code"
        private const val KEY_SEEDED_CARDS = "seeded_demo_cards"
        const val DEFAULT_STATION_CODE = "PY23"
    }
}
