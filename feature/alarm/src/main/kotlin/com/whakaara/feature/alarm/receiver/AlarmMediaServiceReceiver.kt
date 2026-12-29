package com.whakaara.feature.alarm.receiver

import android.content.Context
import android.content.Intent
import com.whakaara.core.HiltBroadcastReceiver
import com.whakaara.data.alarm.AlarmRepository
import com.whakaara.feature.alarm.service.AlarmMediaService
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class AlarmMediaServiceReceiver : HiltBroadcastReceiver() {

    @Inject
    lateinit var repository: AlarmRepository

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        context.stopService(Intent(context, AlarmMediaService::class.java))
    }
}
