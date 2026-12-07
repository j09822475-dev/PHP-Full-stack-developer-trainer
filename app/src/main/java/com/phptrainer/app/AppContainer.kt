package com.phptrainer.app

import android.content.Context
import com.phptrainer.app.data.ProgressRepository
import com.phptrainer.app.data.content.ContentRepository
import com.phptrainer.app.data.db.AppDatabase
import com.phptrainer.app.data.settings.SettingsRepository

/** Manual dependency container: the app is small enough not to need a DI framework. */
class AppContainer(context: Context) {
    private val database = AppDatabase.create(context)
    val content = ContentRepository(context.assets)
    val progress = ProgressRepository(database)
    val settings = SettingsRepository(context)
}
