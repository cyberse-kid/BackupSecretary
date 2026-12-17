package com.clickwise.backupsecretary

import android.app.Application
import com.clickwise.backupsecretary.network.RetrofitClient

class BackupSecretaryApp : Application() {
    override fun onCreate() {
        super.onCreate()
        RetrofitClient.init(this)
    }
}
