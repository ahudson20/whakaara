package com.whakaara.feature.alarm.receiver

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.net.toUri
import com.whakaara.core.HiltBroadcastReceiver
import com.whakaara.core.PendingIntentUtils
import com.whakaara.core.constants.NotificationUtilsConstants
import com.whakaara.core.goAsync
import com.whakaara.data.alarm.AlarmRepository
import com.whakaara.feature.alarm.R
import com.whakaara.feature.alarm.domain.AlarmScheduler
import com.whakaara.feature.alarm.domain.DisableAlarmUseCase
import dagger.hilt.android.AndroidEntryPoint
import java.util.UUID
import javax.inject.Inject
import javax.inject.Named

@AndroidEntryPoint
class UpcomingAlarmReceiver : HiltBroadcastReceiver() {
    @Inject
    lateinit var notificationManager: NotificationManager

    @Inject
    @Named("upcoming")
    lateinit var upcomingAlarmNotificationBuilder: NotificationCompat.Builder

    @Inject
    lateinit var alarmRepository: AlarmRepository

    @Inject
    lateinit var disableAlarm: DisableAlarmUseCase

    @Inject
    lateinit var scheduler: AlarmScheduler

    override fun onReceive(
        context: Context,
        intent: Intent
    ) {
        super.onReceive(context, intent)
        val actionsList =
            listOf(
                NotificationUtilsConstants.UPCOMING_ALARM_RECEIVER_ACTION_START,
                NotificationUtilsConstants.UPCOMING_ALARM_RECEIVER_ACTION_STOP,
                NotificationUtilsConstants.UPCOMING_ALARM_RECEIVER_ACTION_CANCEL
            )
        val intentAction = intent.getStringExtra(NotificationUtilsConstants.UPCOMING_ALARM_INTENT_ACTION)
        if (!actionsList.contains(intentAction)) return
        val action = intent.action ?: return
        val notificationId = action.hashCode()
        val millis =
            intent.getLongExtra(
                NotificationUtilsConstants.UPCOMING_ALARM_INTENT_TRIGGER_TIME,
                0L
            )

        goAsync {
            when (intentAction) {
                NotificationUtilsConstants.UPCOMING_ALARM_RECEIVER_ACTION_START ->
                    startNotification(alarmId = action, millis = millis, context = context)

                NotificationUtilsConstants.UPCOMING_ALARM_RECEIVER_ACTION_STOP ->
                    notificationManager.cancel(notificationId)

                NotificationUtilsConstants.UPCOMING_ALARM_RECEIVER_ACTION_CANCEL -> {
                    val id = UUID.fromString(action.removeSuffix(":snooze"))
                    if (action.endsWith(":snooze")) {
                        scheduler.cancelSnooze(id)
                    } else {
                        disableAlarm(alarmRepository.getAlarmById(id))
                    }
                    notificationManager.cancel(notificationId)
                }
            }
        }
    }

    private fun startNotification(alarmId: String, millis: Long, context: Context) {
        val intent = Intent(context, UpcomingAlarmReceiver::class.java).apply {
            action = alarmId
            data = "alarm://cancel".toUri() // keeps it separate from the scheduled heads-up
            putExtra(NotificationUtilsConstants.UPCOMING_ALARM_INTENT_ACTION, NotificationUtilsConstants.UPCOMING_ALARM_RECEIVER_ACTION_CANCEL)
            putExtra(NotificationUtilsConstants.UPCOMING_ALARM_INTENT_TRIGGER_TIME, millis)
        }
        val pendingIntent = PendingIntentUtils.getBroadcast(
            context = context,
            id = NotificationUtilsConstants.INTENT_REQUEST_CODE,
            intent = intent,
            flag = PendingIntent.FLAG_UPDATE_CURRENT
        )

        notificationManager.notify(
            alarmId.hashCode(),
            upcomingAlarmNotificationBuilder.apply {
                setTimeoutAfter(millis - System.currentTimeMillis())
                setWhen(millis)
                addAction(0, context.getString(R.string.notification_upcoming_alarm_cancel), pendingIntent)
            }.build()
        )
    }
}
