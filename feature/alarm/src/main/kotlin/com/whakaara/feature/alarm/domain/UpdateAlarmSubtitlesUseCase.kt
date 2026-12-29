package com.whakaara.feature.alarm.domain

import com.whakaara.core.WidgetUpdater
import com.whakaara.core.di.IoDispatcher
import com.whakaara.data.alarm.AlarmRepository
import com.whakaara.feature.alarm.utils.DateUtils.Companion.getAlarmTimeFormatted
import com.whakaara.model.preferences.TimeFormat
import jakarta.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

class UpdateAlarmSubtitlesUseCase @Inject constructor(
    private val repository: AlarmRepository,
    private val widgetUpdater: WidgetUpdater,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    suspend operator fun invoke(format: TimeFormat) = withContext(ioDispatcher) {
        repository.getAllAlarms().forEach {
            repository.update(it.copy(subTitle = getAlarmTimeFormatted(it.date, format)))
        }
        widgetUpdater.updateWidget()
    }
}
