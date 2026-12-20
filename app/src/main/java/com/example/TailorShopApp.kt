package com.example

import android.app.Application
import com.example.data.local.PreferencesManager
import com.example.data.local.TailorDatabase
import com.example.data.repository.TailorRepository

class TailorShopApp : Application() {
    lateinit var repository: TailorRepository
        private set

    override fun onCreate() {
        super.onCreate()
        val prefs = PreferencesManager(this)
        val db = TailorDatabase.getInstance(this)
        repository = TailorRepository(
            context = this,
            prefs = prefs,
            dao = db.tailorDao(),
        )
    }
}
