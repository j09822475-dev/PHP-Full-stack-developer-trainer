package com.phptrainer.app.data.settings

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.phptrainer.app.data.content.ContentLang
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class Settings(
    val contentLang: ContentLang = ContentLang.EN,
    val newPerDay: Int = 10,
    val sessionSize: Int = 20,
    /** Text-to-speech rate, 1.0 = normal. */
    val speechRate: Float = 1.0f,
    /** Hour of the daily reminder, or null when off. */
    val reminderHour: Int? = null,
    /** Open questions as "select the true statements" instead of a free answer. */
    val choiceMode: Boolean = true,
)

private val Context.dataStore by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {
    private object Keys {
        val contentLang = stringPreferencesKey("content_lang")
        val newPerDay = intPreferencesKey("new_per_day")
        val sessionSize = intPreferencesKey("session_size")
        val speechRate = floatPreferencesKey("speech_rate")
        val reminderHour = intPreferencesKey("reminder_hour")
        val vacancyText = stringPreferencesKey("vacancy_text")
        val choiceMode = booleanPreferencesKey("choice_mode")
    }

    val settings: Flow<Settings> = context.dataStore.data.map { it.toSettings() }

    private fun Preferences.toSettings() = Settings(
        contentLang = this[Keys.contentLang]?.let { runCatching { ContentLang.valueOf(it) }.getOrNull() }
            ?: ContentLang.EN,
        newPerDay = this[Keys.newPerDay] ?: 10,
        sessionSize = this[Keys.sessionSize] ?: 20,
        speechRate = this[Keys.speechRate] ?: 1.0f,
        reminderHour = this[Keys.reminderHour]?.takeIf { it >= 0 },
        choiceMode = this[Keys.choiceMode] ?: true,
    )

    suspend fun setContentLang(lang: ContentLang) {
        context.dataStore.edit { it[Keys.contentLang] = lang.name }
    }

    suspend fun setNewPerDay(value: Int) {
        context.dataStore.edit { it[Keys.newPerDay] = value }
    }

    suspend fun setSessionSize(value: Int) {
        context.dataStore.edit { it[Keys.sessionSize] = value }
    }

    /** Last job posting pasted into the analyzer. */
    val vacancyText: Flow<String> = context.dataStore.data.map { it[Keys.vacancyText].orEmpty() }

    suspend fun setVacancyText(text: String) {
        context.dataStore.edit { it[Keys.vacancyText] = text }
    }

    suspend fun setReminderHour(hour: Int?) {
        context.dataStore.edit { it[Keys.reminderHour] = hour ?: -1 }
    }

    suspend fun setChoiceMode(value: Boolean) {
        context.dataStore.edit { it[Keys.choiceMode] = value }
    }

    suspend fun setSpeechRate(value: Float) {
        context.dataStore.edit { it[Keys.speechRate] = value }
    }
}
