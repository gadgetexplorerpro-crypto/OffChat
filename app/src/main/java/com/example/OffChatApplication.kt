package com.example

import android.app.Application
import com.example.billing.BillingManager
import com.example.data.local.OffChatDatabase
import com.example.data.local.UserPreferencesRepository
import com.example.data.repository.OffChatRepository
import com.example.security.CryptoManager

class OffChatApplication : Application() {

    lateinit var repository: OffChatRepository
        private set

    override fun onCreate() {
        super.onCreate()
        val database = OffChatDatabase.getInstance(this)
        val cryptoManager = CryptoManager(this)
        val prefs = UserPreferencesRepository(this)
        val billingManager = BillingManager(this)
        repository = OffChatRepository(
            context = this,
            database = database,
            cryptoManager = cryptoManager,
            preferencesRepository = prefs,
            billingManager = billingManager
        )
    }

    override fun onTerminate() {
        super.onTerminate()
        repository.connectionManager.shutdown()
        repository.billingManager.destroy()
    }
}
