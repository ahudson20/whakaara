package com.whakaara.feature.alarm.domain

import com.whakaara.core.WidgetUpdater
import com.whakaara.core.di.IoDispatcher
import com.whakaara.data.alarm.AlarmRepository
import com.whakaara.data.preferences.PreferencesRepository
import com.whakaara.model.alarm.Alarm
import jakarta.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

class UpdateAlarmUseCase @Inject constructor(
    private val repository: AlarmRepository,
    private val preferencesRepository: PreferencesRepository,
    private val scheduler: AlarmScheduler,
    private val widgetUpdater: WidgetUpdater,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    suspend operator fun invoke(alarm: Alarm) = withContext(ioDispatcher) {
        scheduler.cancel(alarm)
        val scheduled = alarm.isEnabled && scheduler.schedule(alarm, preferencesRepository.getPreferences())
        repository.update(alarm.copy(isEnabled = scheduled))
        widgetUpdater.updateWidget()
    }
}
