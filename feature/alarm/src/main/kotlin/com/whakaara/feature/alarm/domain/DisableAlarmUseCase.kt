package com.whakaara.feature.alarm.domain

import com.whakaara.core.WidgetUpdater
import com.whakaara.core.di.IoDispatcher
import com.whakaara.data.alarm.AlarmRepository
import com.whakaara.model.alarm.Alarm
import jakarta.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

class DisableAlarmUseCase @Inject constructor(
    private val repository: AlarmRepository,
    private val scheduler: AlarmScheduler,
    private val widgetUpdater: WidgetUpdater,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    suspend operator fun invoke(alarm: Alarm) = withContext(ioDispatcher) {
        scheduler.cancel(alarm)
        repository.update(alarm.copy(isEnabled = false))
        widgetUpdater.updateWidget()
    }
}
