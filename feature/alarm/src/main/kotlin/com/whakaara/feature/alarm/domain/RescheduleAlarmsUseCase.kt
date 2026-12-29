package com.whakaara.feature.alarm.domain

import com.whakaara.core.WidgetUpdater
import com.whakaara.core.di.IoDispatcher
import com.whakaara.data.alarm.AlarmRepository
import com.whakaara.data.preferences.PreferencesRepository
import com.whakaara.model.preferences.Preferences
import jakarta.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

class RescheduleAlarmsUseCase @Inject constructor(
    private val repository: AlarmRepository,
    private val preferencesRepository: PreferencesRepository,
    private val scheduler: AlarmScheduler,
    private val widgetUpdater: WidgetUpdater,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    suspend operator fun invoke(preferences: Preferences? = null) = withContext(ioDispatcher) {
        val current = preferences ?: preferencesRepository.getPreferences()
        repository.getAllAlarms()
            .filter { it.isEnabled }
            .forEach { scheduler.schedule(it, current) }
        widgetUpdater.updateWidget()
    }
}
