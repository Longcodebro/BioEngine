package com.bioengine.app.adapters

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.bioengine.app.BioEngineApplication
import com.bioengine.app.MainActivity
import com.bioengine.core.model.FixedNotificationSlotType
import com.bioengine.core.model.ScheduledNotification
import com.bioengine.core.ports.NotificationScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class AndroidNotificationScheduler(
    private val context: Context,
    private val zoneId: ZoneId = ZoneId.systemDefault()
) : NotificationScheduler {

    init {
        ensureChannels()
    }

    override fun hasNotificationPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    override fun scheduleFixedSlots(dateIso: String, slots: List<ScheduledNotification>) {
        if (!hasNotificationPermission()) return
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val baseDate = runCatching { LocalDate.parse(dateIso) }.getOrDefault(LocalDate.now(zoneId))
        val nowMs = System.currentTimeMillis()

        slots.forEach { slot ->
            val hour = (slot.triggerMinuteOfDay / 60).coerceIn(0, 23)
            val minute = (slot.triggerMinuteOfDay % 60).coerceIn(0, 59)
            var triggerZdt = ZonedDateTime.of(baseDate, LocalTime.of(hour, minute), zoneId)
            if (triggerZdt.toInstant().toEpochMilli() <= nowMs) {
                triggerZdt = triggerZdt.plusDays(1)
            }
            val intent = Intent(context, BioEngineNotificationReceiver::class.java).apply {
                putExtra(EXTRA_CHANNEL_ID, CHANNEL_FIXED)
                putExtra(EXTRA_NOTIF_ID, slotRequestCode(slot.slotType))
                putExtra(EXTRA_TITLE, slot.title)
                putExtra(EXTRA_BODY, slot.body)
            }
            val pi = PendingIntent.getBroadcast(
                context,
                slotRequestCode(slot.slotType),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            runCatching {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerZdt.toInstant().toEpochMilli(),
                    pi
                )
            }
        }
    }

    override fun dispatchImmediateJitai(title: String, body: String) {
        if (!hasNotificationPermission()) return
        showNotification(
            context = context,
            channelId = CHANNEL_JITAI,
            notificationId = JITAI_NOTIF_ID_BASE + (System.currentTimeMillis() % 1000).toInt(),
            title = title,
            body = body
        )
    }

    override fun cancelAllFixedSlots() {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        FixedNotificationSlotType.entries.forEach { slot ->
            val intent = Intent(context, BioEngineNotificationReceiver::class.java)
            val pi = PendingIntent.getBroadcast(
                context,
                slotRequestCode(slot),
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pi != null) {
                alarmManager.cancel(pi)
            }
        }
    }

    private fun ensureChannels() {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val fixed = NotificationChannel(
            CHANNEL_FIXED,
            "Lịch nhịp sinh học cố định",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "3 thông báo cố định Sáng / Đầu chiều / Tối theo nhịp sinh học."
        }
        val jitai = NotificationChannel(
            CHANNEL_JITAI,
            "Nhắc nhở thông minh JITAI",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Tối đa 2 nhắc nhở thời gian thực mỗi ngày khi xâm lấn giấc ngủ hoặc ngồi tĩnh tại."
        }
        nm.createNotificationChannel(fixed)
        nm.createNotificationChannel(jitai)
    }

    private fun slotRequestCode(type: FixedNotificationSlotType): Int = when (type) {
        FixedNotificationSlotType.MORNING_SUMMARY -> 1001
        FixedNotificationSlotType.AFTERNOON_WALK_NAP -> 1002
        FixedNotificationSlotType.EVENING_WIND_DOWN -> 1003
    }

    companion object {
        const val CHANNEL_FIXED = "bioengine_fixed_slots"
        const val CHANNEL_JITAI = "bioengine_jitai"
        const val EXTRA_CHANNEL_ID = "extra_channel_id"
        const val EXTRA_NOTIF_ID = "extra_notif_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_BODY = "extra_body"
        private const val JITAI_NOTIF_ID_BASE = 2000

        fun showNotification(
            context: Context,
            channelId: String,
            notificationId: Int,
            title: String,
            body: String
        ) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val contentIntent = PendingIntent.getActivity(
                context,
                notificationId,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notif = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setContentIntent(contentIntent)
                .setAutoCancel(true)
                .build()
            runCatching { nm.notify(notificationId, notif) }
        }
    }
}

class BioEngineNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val channelId = intent.getStringExtra(AndroidNotificationScheduler.EXTRA_CHANNEL_ID)
            ?: AndroidNotificationScheduler.CHANNEL_FIXED
        val notifId = intent.getIntExtra(AndroidNotificationScheduler.EXTRA_NOTIF_ID, 1001)
        val title = intent.getStringExtra(AndroidNotificationScheduler.EXTRA_TITLE) ?: "BioEngine"
        val body = intent.getStringExtra(AndroidNotificationScheduler.EXTRA_BODY) ?: return
        AndroidNotificationScheduler.showNotification(context, channelId, notifId, title, body)
    }
}

/**
 * Restores AlarmManager Fixed Slots and periodic JobScheduler worker after reboot or app upgrade.
 */
class BioEngineBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as? BioEngineApplication
                app?.container?.coordinator?.rescheduleFixedSlotsForLatestDay()
                BioEngineBackgroundJobService.schedulePeriodic(context.applicationContext)
            } catch (_: Throwable) {
                // Never crash boot broadcast receiver
            } finally {
                pending.finish()
            }
        }
    }
}
