package com.example

import android.app.Application
import com.example.admin.DeviceOwnerManager
import com.example.data.apps.InstalledAppsProvider
import com.example.data.local.ZenLockDatabase
import com.example.data.preferences.ZenPreferences
import com.example.data.repository.ZenLockRepository

class AppContainer(application: Application) {
    val database: ZenLockDatabase = ZenLockDatabase.getInstance(application)
    val preferences: ZenPreferences = ZenPreferences(application)
    val deviceOwnerManager: DeviceOwnerManager = DeviceOwnerManager(application)
    val installedAppsProvider: InstalledAppsProvider = InstalledAppsProvider(application)
    val repository: ZenLockRepository = ZenLockRepository(
        context = application,
        dao = database.zenLockDao(),
        preferences = preferences,
        deviceOwnerManager = deviceOwnerManager,
        appsProvider = installedAppsProvider
    )
}

class ZenLockApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
