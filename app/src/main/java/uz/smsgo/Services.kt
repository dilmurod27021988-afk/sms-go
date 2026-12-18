package uz.smsgo

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.telephony.SmsManager

class SendService : Service() {
    companion object {
        const val CH = "send"
        const val ACTION_SENT = "uz.smsgo.SENT"
        const val ACTION_UPDATE = "uz.smsgo.UPDATE"
        @Volatile var running = false
        @Volatile var stopFlag = false
    }

    private var wl: PowerManager.WakeLock? = null

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            val idx = i.getIntExtra("i", -1)
            val rows = Store.rows
            if (idx in rows.indices) {
                rows[idx].status = if (resultCode == Activity.RESULT_OK) 1 else 2
                Store.save(c)
                c.sendBroadcast(Intent(ACTION_UPDATE).setPackage(c.packageName))
            }
        }
    }

    override fun onBind(i: Intent?): IBinder? = null

    private fun notif(text: String): Notification = Notification.Builder(this, CH)
        .setSmallIcon(R.drawable.ic_launcher)
        .setContentTitle("SMS GO")
        .setContentText(text)
        .setOngoing(true)
        .setContentIntent(PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
        .build()

    private fun ping() = sendBroadcast(Intent(ACTION_UPDATE).setPackage(packageName))

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        if (running) return START_NOT_STICKY
        running = true
        stopFlag = false
        val scheduled = i?.getBooleanExtra("sched", false) ?: false
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH, "SMS yuborish", NotificationManager.IMPORTANCE_LOW))
        val n = notif("Tayyorlanmoqda...")
        if (Build.VERSION.SDK_INT >= 29) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        else startForeground(1, n)
        val filter = IntentFilter(ACTION_SENT)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        else registerReceiver(receiver, filter)
        wl = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "smsgo:send")
        wl?.acquire(3 * 60 * 60 * 1000L)

        Thread {
            Store.ensureLoaded(this)
            val rows = Store.rows
            val gap = Store.delaySec(this).coerceAtLeast(1) * 1000L
            val todo = rows.indices.filter { rows[it].status == 0 }
            val sm = Sims.smsFor(this, Store.simSub(this))
            var done = 0
            for (i2 in todo) {
                if (stopFlag) break
                val r = rows[i2]
                try {
                    val parts = sm.divideMessage(r.text)
                    val pi = PendingIntent.getBroadcast(
                        this, i2, Intent(ACTION_SENT).setPackage(packageName).putExtra("i", i2),
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                    )
                    val sents = ArrayList<PendingIntent?>()
                    for (k in parts.indices) sents.add(if (k == parts.size - 1) pi else null)
                    sm.sendMultipartTextMessage(r.phone, null, parts, sents, null)
                } catch (e: Exception) { r.status = 2 }
                done++
                nm.notify(1, notif("Yuborilmoqda: $done / ${todo.size}"))
                ping()
                Thread.sleep(gap)
            }
            Thread.sleep(4000)
            val sent = todo.count { rows[it].status == 1 }
            val fail = todo.count { rows[it].status == 2 }
            Store.save(this)
            Store.addHistory(this, todo.size, sent, fail, scheduled, if (stopFlag) "to'xtatildi" else "", Store.simSlot(this))
            running = false
            try { wl?.release() } catch (e: Exception) {}
            stopForeground(STOP_FOREGROUND_REMOVE)
            ping()
            stopSelf()
        }.start()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        try { unregisterReceiver(receiver) } catch (e: Exception) {}
        running = false
        super.onDestroy()
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        Store.ensureLoaded(c)
        Store.setSched(c, 0)
        if (Store.rows.none { it.status == 0 }) return
        try {
            c.startForegroundService(Intent(c, SendService::class.java).putExtra("sched", true))
        } catch (e: Exception) {
            Store.addHistory(c, Store.rows.count { it.status == 0 }, 0, 0, true, "ishga tushmadi")
        }
        c.sendBroadcast(Intent(SendService.ACTION_UPDATE).setPackage(c.packageName))
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val t = Store.schedAt(c)
        if (t == 0L) return
        if (t > System.currentTimeMillis()) {
            try { Scheduler.set(c, t) } catch (e: Exception) { Store.setSched(c, 0) }
        } else {
            Store.setSched(c, 0)
            Store.addHistory(c, 0, 0, 0, true, "telefon o'chiq edi, o'tkazib yuborildi")
        }
    }
}
