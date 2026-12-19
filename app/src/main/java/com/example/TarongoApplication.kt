package com.example

import android.app.Application
import com.example.data.CallRepository
import com.example.data.local.AppDatabase

class TarongoApplication : Application() {
    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val callRepository: CallRepository by lazy { CallRepository(database.callHistoryDao()) }
}
