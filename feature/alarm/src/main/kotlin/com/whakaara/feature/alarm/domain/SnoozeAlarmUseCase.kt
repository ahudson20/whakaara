package com.whakaara.feature.alarm.domain

import com.whakaara.core.WidgetUpdater
import com.whakaara.core.di.IoDispatcher
import com.whakaara.data.preferences.PreferencesRepository
import com.whakaara.model.alarm.Alarm
import jakarta.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

class SnoozeAlarmUseCase @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
    private val scheduler: AlarmScheduler,
    private val widgetUpdater: WidgetUpdater,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    suspend operator fun invoke(alarm: Alarm): Boolean = withContext(ioDispatcher) {
        val scheduled = scheduler.snooze(alarm, preferencesRepository.getPreferences())
        widgetUpdater.updateWidget()
        scheduled
    }
}
