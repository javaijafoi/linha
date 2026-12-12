package dev.javaijafoi.linha

import android.app.Application
import dev.javaijafoi.linha.data.AppsRepo
import dev.javaijafoi.linha.data.SettingsStore

class LinhaApp : Application() {
    lateinit var settingsStore: SettingsStore
        private set
    lateinit var appsRepo: AppsRepo
        private set
    lateinit var iconPacks: dev.javaijafoi.linha.data.IconPackRepo
        private set

    override fun onCreate() {
        super.onCreate()
        settingsStore = SettingsStore(this)
        appsRepo = AppsRepo(this)
        iconPacks = dev.javaijafoi.linha.data.IconPackRepo(this)
        dev.javaijafoi.linha.data.NotifStore.init(this)
    }

    override fun onTerminate() {
        appsRepo.dispose()
        super.onTerminate()
    }
}
