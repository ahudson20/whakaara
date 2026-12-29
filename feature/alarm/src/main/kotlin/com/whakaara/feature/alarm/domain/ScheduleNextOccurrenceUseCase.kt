package com.whakaara.feature.alarm.domain

import com.whakaara.core.di.IoDispatcher
import com.whakaara.data.alarm.AlarmRepository
import com.whakaara.data.preferences.PreferencesRepository
import jakarta.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.util.UUID

class ScheduleNextOccurrenceUseCase @Inject constructor(
    private val repository: AlarmRepository,
    private val preferencesRepository: PreferencesRepository,
    private val scheduler: AlarmScheduler,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    suspend operator fun invoke(id: UUID) = withContext(ioDispatcher) {
        val alarm = repository.getAlarmById(id)
        if (alarm.isEnabled && (alarm.repeatDaily || alarm.daysOfWeek.isNotEmpty())) {
            scheduler.schedule(alarm, preferencesRepository.getPreferences())
        }
    }
}
