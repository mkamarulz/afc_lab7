package com.example

import android.app.Application
import com.example.data.GateSettingsStore
import com.example.data.PyGateDatabase
import com.example.data.PyGateRepository
import com.example.nfc.NfcReaderController

class AppContainer(application: Application) {
    val database: PyGateDatabase = PyGateDatabase.getInstance(application)
    val settingsStore: GateSettingsStore = GateSettingsStore(application)
    val repository: PyGateRepository = PyGateRepository(application, database, settingsStore)
    val nfcReaderController: NfcReaderController = NfcReaderController(application)
}

class PyGateApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
