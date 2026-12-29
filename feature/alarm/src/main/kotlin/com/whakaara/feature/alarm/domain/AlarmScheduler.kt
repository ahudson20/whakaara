package com.whakaara.feature.alarm.domain

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.whakaara.core.PendingIntentUtils
import com.whakaara.core.constants.GeneralConstants.MAIN_ACTIVITY
import com.whakaara.core.constants.NotificationUtilsConstants
import com.whakaara.feature.alarm.receiver.UpcomingAlarmReceiver
import com.whakaara.feature.alarm.service.AlarmMediaService
import com.whakaara.model.alarm.Alarm
import com.whakaara.model.preferences.Preferences
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Calendar
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.inject.Inject

class AlarmScheduler @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val alarmManager: AlarmManager
) {
    private fun canScheduleExactAlarms() = alarmManager.canScheduleExactAlarms()

    private fun redirectUserToSpecialAppAccessScreen() {
        Intent().apply {
            action = Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }.also {
            context.startActivity(it)
        }
    }

    private fun ensurePermission(): Boolean {
        if (canScheduleExactAlarms()) return true
        redirectUserToSpecialAppAccessScreen()
        return false
    }

    fun schedule(alarm: Alarm, preferences: Preferences): Boolean {
        val id = alarm.alarmId.toString()
        val trigger = nextOccurrence(alarm)

        if (!preferences.upcomingAlarmNotification) {
            listOf(id, snoozeAction(id)).forEach { action ->
                alarmManager.cancel(upcomingPendingIntent(action, trigger.timeInMillis))
                dismissUpcomingNotification(action, trigger.timeInMillis)
            }
        }

        if (!ensurePermission()) return false
        setAlarmClock(trigger, servicePendingIntent(id, id, preferences))

        val notifyAt = trigger.timeInMillis - TimeUnit.MINUTES.toMillis(preferences.upcomingAlarmNotificationTime.value.toLong())
        val upcoming = upcomingPendingIntent(id, trigger.timeInMillis)

        if (preferences.upcomingAlarmNotification && notifyAt > System.currentTimeMillis()) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, notifyAt, upcoming)
        } else {
            alarmManager.cancel(upcoming)
        }
        return true
    }

    /** A separate one-off, so the normal schedule is left alone. */
    fun snooze(alarm: Alarm, preferences: Preferences): Boolean {
        if (!ensurePermission()) return false

        val id = alarm.alarmId.toString()
        val trigger = Calendar.getInstance().apply {
            add(Calendar.MINUTE, preferences.snoozeTime.value)
        }
        setAlarmClock(trigger, servicePendingIntent(snoozeAction(id), id, preferences))

        // Dismiss any heads-up still showing for the alarm being snoozed
        dismissUpcomingNotification(id, trigger.timeInMillis)

        // Heads-up for the snoozed ring, kept separate from the normal schedule
        val notifyAt = trigger.timeInMillis - TimeUnit.MINUTES.toMillis(preferences.upcomingAlarmNotificationTime.value.toLong())
        val upcoming = upcomingPendingIntent(snoozeAction(id), trigger.timeInMillis)

        if (preferences.upcomingAlarmNotification && notifyAt > System.currentTimeMillis()) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, notifyAt, upcoming)
        } else {
            alarmManager.cancel(upcoming)
        }
        return true
    }

    fun cancelSnooze(id: UUID) {
        val intent = Intent(context, AlarmMediaService::class.java)
            .setAction(snoozeAction(id.toString()))
        alarmManager.cancel(servicePendingIntent(intent))
    }

    fun cancel(alarm: Alarm) {
        val id = alarm.alarmId.toString()
        listOf(id, snoozeAction(id)).forEach { action ->
            val intent = Intent(context, AlarmMediaService::class.java).setAction(action)
            alarmManager.cancel(servicePendingIntent(intent))
        }

        val triggerTime = nextOccurrence(alarm).timeInMillis
        listOf(id, snoozeAction(id)).forEach { action ->
            alarmManager.cancel(upcomingPendingIntent(action, triggerTime))
            dismissUpcomingNotification(action, triggerTime)
        }
    }

    private fun dismissUpcomingNotification(action: String, triggerTime: Long) {
        context.sendBroadcast(
            upcomingIntent(action, triggerTime).putExtra(
                NotificationUtilsConstants.UPCOMING_ALARM_INTENT_ACTION,
                NotificationUtilsConstants.UPCOMING_ALARM_RECEIVER_ACTION_STOP
            )
        )
    }

    private fun snoozeAction(id: String) = "$id:snooze"

    private fun nextOccurrence(alarm: Alarm): Calendar {
        val now = Calendar.getInstance()
        return (0..7).map { offset ->
            (now.clone() as Calendar).apply {
                add(Calendar.DATE, offset)
                set(Calendar.HOUR_OF_DAY, alarm.date.get(Calendar.HOUR_OF_DAY))
                set(Calendar.MINUTE, alarm.date.get(Calendar.MINUTE))
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
        }.first {
            val day = (it.get(Calendar.DAY_OF_WEEK) + 5) % 7
            it.after(now) && (alarm.repeatDaily || alarm.daysOfWeek.isEmpty() || day in alarm.daysOfWeek)
        }
    }

    private fun setAlarmClock(trigger: Calendar, operation: PendingIntent) {
        val deepLink = Intent(Intent.ACTION_VIEW).apply {
            setClassName(context.packageName, MAIN_ACTIVITY)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val info = PendingIntentUtils.getActivity(
            context,
            NotificationUtilsConstants.INTENT_REQUEST_CODE,
            deepLink,
            PendingIntent.FLAG_UPDATE_CURRENT
        )
        alarmManager.setAlarmClock(
            AlarmManager.AlarmClockInfo(trigger.timeInMillis, info),
            operation
        )
    }

    private fun servicePendingIntent(action: String, alarmId: String, preferences: Preferences) =
        servicePendingIntent(
            Intent(context, AlarmMediaService::class.java).apply {
                this.action = action
                putExtra(NotificationUtilsConstants.INTENT_AUTO_SILENCE, preferences.autoSilenceTime.value)
                putExtra(NotificationUtilsConstants.SERVICE_ACTION, NotificationUtilsConstants.PLAY)
                putExtra(NotificationUtilsConstants.NOTIFICATION_TYPE, NotificationUtilsConstants.NOTIFICATION_TYPE_ALARM)
                putExtra(NotificationUtilsConstants.INTENT_ALARM_ID, alarmId)
            }
        )

    private fun servicePendingIntent(intent: Intent) = PendingIntentUtils.getService(
        context,
        NotificationUtilsConstants.INTENT_REQUEST_CODE,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT
    )

    private fun upcomingIntent(id: String, triggerTime: Long) =
        Intent(context, UpcomingAlarmReceiver::class.java).apply {
            action = id
            putExtra(NotificationUtilsConstants.UPCOMING_ALARM_INTENT_TRIGGER_TIME, triggerTime)
        }

    private fun upcomingPendingIntent(id: String, triggerTime: Long) = PendingIntentUtils.getBroadcast(
        context = context,
        id = NotificationUtilsConstants.INTENT_REQUEST_CODE,
        intent = upcomingIntent(id, triggerTime).putExtra(
            NotificationUtilsConstants.UPCOMING_ALARM_INTENT_ACTION,
            NotificationUtilsConstants.UPCOMING_ALARM_RECEIVER_ACTION_START
        ),
        flag = PendingIntent.FLAG_UPDATE_CURRENT
    )
}
