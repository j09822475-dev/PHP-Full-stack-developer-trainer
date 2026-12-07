package com.phptrainer.app

import android.content.Context
import com.phptrainer.app.data.ProgressRepository
import com.phptrainer.app.data.content.ContentRepository
import com.phptrainer.app.data.db.AppDatabase
import com.phptrainer.app.data.settings.SettingsRepository
import com.phptrainer.app.data.star.StoryRepository
import com.phptrainer.app.speech.Dictation
import com.phptrainer.app.speech.Recorder
import com.phptrainer.app.speech.Tts

/** Manual dependency container: the app is small enough not to need a DI framework. */
class AppContainer(context: Context) {
    private val app = context.applicationContext
    val database = AppDatabase.create(app)
    val content = ContentRepository(app.assets)
    val progress = ProgressRepository(database)
    val settings = SettingsRepository(app)
    val stories = StoryRepository(database.stories())
    val backup = com.phptrainer.app.data.BackupRepository(database)
    val tts = Tts(app)
    val dictation = Dictation(app)
    val recorder = Recorder(app)
}
