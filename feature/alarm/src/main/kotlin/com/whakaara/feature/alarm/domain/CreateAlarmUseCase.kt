package com.whakaara.feature.alarm.domain

import com.whakaara.core.WidgetUpdater
import com.whakaara.core.di.IoDispatcher
import com.whakaara.data.alarm.AlarmRepository
import com.whakaara.data.preferences.PreferencesRepository
import com.whakaara.feature.alarm.utils.DateUtils.Companion.getAlarmTimeFormatted
import com.whakaara.model.alarm.Alarm
import jakarta.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.time.LocalTime
import java.util.Calendar

class CreateAlarmUseCase @Inject constructor(
    private val repository: AlarmRepository,
    private val preferencesRepository: PreferencesRepository,
    private val scheduler: AlarmScheduler,
    private val widgetUpdater: WidgetUpdater,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    /** Returns false if the alarm was saved disabled because permission is missing. */
    suspend operator fun invoke(localTime: LocalTime): Boolean = withContext(ioDispatcher) {
        val preferences = preferencesRepository.getPreferences()
        val date = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, localTime.hour)
            set(Calendar.MINUTE, localTime.minute)
            set(Calendar.SECOND, 0)
        }
        val alarm = Alarm(
            date = date,
            subTitle = getAlarmTimeFormatted(date = date, timeFormat = preferences.timeFormat),
            vibration = preferences.isVibrateEnabled,
            isSnoozeEnabled = preferences.isSnoozeEnabled,
            deleteAfterGoesOff = preferences.deleteAfterGoesOff
        )
        val scheduled = scheduler.schedule(alarm, preferences)
        repository.insert(alarm.copy(isEnabled = scheduled))
        widgetUpdater.updateWidget()
        scheduled
    }
}
