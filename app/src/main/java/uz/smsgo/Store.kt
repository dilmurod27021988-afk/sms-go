package uz.smsgo

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.telephony.SmsManager
import android.telephony.SubscriptionManager
import android.util.Xml
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.*
import java.util.zip.ZipInputStream

// status: 0 navbatda, 1 yuborildi, 2 xato, 3 noto'g'ri qator
class Row(val name: String, val phone: String, val text: String, var status: Int)

object Store {
    @Volatile var rows: List<Row> = emptyList()
    @Volatile var fileName: String = ""
    private var loaded = false

    private fun p(c: Context) = c.applicationContext.getSharedPreferences("store", Context.MODE_PRIVATE)

    @Synchronized fun ensureLoaded(c: Context) {
        if (loaded) return
        loaded = true
        fileName = p(c).getString("file", "") ?: ""
        val s = p(c).getString("rows", "") ?: ""
        if (s.isNotEmpty()) {
            try {
                val a = JSONArray(s)
                rows = (0 until a.length()).map {
                    val o = a.getJSONObject(it)
                    Row(o.getString("n"), o.getString("p"), o.getString("t"), o.getInt("s"))
                }
            } catch (e: Exception) { rows = emptyList() }
        }
    }

    @Synchronized fun save(c: Context) {
        val a = JSONArray()
        for (r in rows) a.put(JSONObject().put("n", r.name).put("p", r.phone).put("t", r.text).put("s", r.status))
        p(c).edit().putString("rows", a.toString()).putString("file", fileName).apply()
    }

    fun setRows(c: Context, list: List<Row>, name: String) {
        rows = list; fileName = name; loaded = true; save(c)
    }

    fun delaySec(c: Context): Int = p(c).getInt("delay", 3)
    fun setDelay(c: Context, v: Int) { p(c).edit().putInt("delay", v).apply() }
    fun simSub(c: Context): Int = p(c).getInt("simSub", -1)
    fun simSlot(c: Context): Int = p(c).getInt("simSlot", 0)
    fun setSim(c: Context, sub: Int, slot: Int) { p(c).edit().putInt("simSub", sub).putInt("simSlot", slot).apply() }
    fun askedPhone(c: Context): Boolean = p(c).getBoolean("askedPhone", false)
    fun setAskedPhone(c: Context) { p(c).edit().putBoolean("askedPhone", true).apply() }
    fun dayStart(ms: Long): Long {
        val cal = Calendar.getInstance(); cal.timeInMillis = ms
        cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }
    fun schedAt(c: Context): Long = p(c).getLong("sched", 0L)
    fun setSched(c: Context, t: Long) { p(c).edit().putLong("sched", t).apply() }

    @Synchronized fun addHistory(c: Context, total: Int, sent: Int, fail: Int, sched: Boolean, note: String = "", sim: Int = 0) {
        val old = try { JSONArray(p(c).getString("hist", "[]")) } catch (e: Exception) { JSONArray() }
        val n = JSONArray()
        n.put(JSONObject().put("t", System.currentTimeMillis()).put("a", total).put("s", sent).put("f", fail).put("r", sched).put("m", note).put("k", sim))
        for (i in 0 until minOf(old.length(), 199)) n.put(old.getJSONObject(i))
        p(c).edit().putString("hist", n.toString()).apply()
    }

    fun history(c: Context): List<JSONObject> = try {
        val a = JSONArray(p(c).getString("hist", "[]"))
        (0 until a.length()).map { a.getJSONObject(it) }
    } catch (e: Exception) { emptyList() }

    fun fmt(ms: Long): String = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(ms))
}

object Scheduler {
    fun canExact(c: Context): Boolean =
        if (Build.VERSION.SDK_INT >= 31) c.getSystemService(AlarmManager::class.java).canScheduleExactAlarms() else true

    fun settingsIntent(c: Context): Intent =
        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + c.packageName))

    private fun pi(c: Context): PendingIntent = PendingIntent.getBroadcast(
        c, 77, Intent(c, AlarmReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    fun set(c: Context, t: Long) {
        c.getSystemService(AlarmManager::class.java).setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi(c))
        Store.setSched(c, t)
    }

    fun cancel(c: Context) {
        c.getSystemService(AlarmManager::class.java).cancel(pi(c))
        Store.setSched(c, 0)
    }
}

object Xlsx {
    fun phone(raw: String): String {
        var s = raw.trim()
        if (s.contains('E') || s.contains('e')) s = try { BigDecimal(s).toPlainString() } catch (e: Exception) { s }
        s = s.removeSuffix(".0")
        var d = s.filter { it.isDigit() }
        if (d.length == 9) d = "998$d"
        return if (d.length == 12 && d.startsWith("998")) "+$d" else ""
    }

    private fun colIdx(ref: String): Int {
        var c = 0
        for (ch in ref) { if (ch.isLetter()) c = c * 26 + (ch.uppercaseChar() - 'A' + 1) else break }
        return c - 1
    }

    fun read(ctx: Context, uri: Uri): List<Row> {
        var sharedBytes: ByteArray? = null
        var sheetBytes: ByteArray? = null
        ZipInputStream(ctx.contentResolver.openInputStream(uri)).use { z ->
            var e = z.nextEntry
            while (e != null) {
                if (e.name == "xl/sharedStrings.xml") sharedBytes = z.readBytes()
                else if (e.name == "xl/worksheets/sheet1.xml") sheetBytes = z.readBytes()
                e = z.nextEntry
            }
        }
        val sb0 = sheetBytes ?: return emptyList()
        val shared = ArrayList<String>()
        sharedBytes?.let { bytes ->
            val p = Xml.newPullParser(); p.setInput(bytes.inputStream(), "UTF-8")
            var inT = false; val sb = StringBuilder(); var ev = p.eventType
            while (ev != XmlPullParser.END_DOCUMENT) {
                when (ev) {
                    XmlPullParser.START_TAG -> { if (p.name == "si") sb.setLength(0); if (p.name == "t") inT = true }
                    XmlPullParser.TEXT -> if (inT) sb.append(p.text)
                    XmlPullParser.END_TAG -> { if (p.name == "t") inT = false; if (p.name == "si") shared.add(sb.toString()) }
                }
                ev = p.next()
            }
        }
        val cells = TreeMap<Int, TreeMap<Int, String>>()
        val p = Xml.newPullParser(); p.setInput(sb0.inputStream(), "UTF-8")
        var rowN = 0; var col = 0; var type = ""; var inV = false; val sb = StringBuilder(); var ev = p.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            when (ev) {
                XmlPullParser.START_TAG -> when (p.name) {
                    "row" -> rowN = p.getAttributeValue(null, "r")?.toIntOrNull() ?: (rowN + 1)
                    "c" -> { col = colIdx(p.getAttributeValue(null, "r") ?: "A1"); type = p.getAttributeValue(null, "t") ?: ""; sb.setLength(0) }
                    "v", "t" -> inV = true
                }
                XmlPullParser.TEXT -> if (inV) sb.append(p.text)
                XmlPullParser.END_TAG -> when (p.name) {
                    "v", "t" -> inV = false
                    "c" -> {
                        val v = if (type == "s") shared.getOrElse(sb.toString().trim().toIntOrNull() ?: -1) { "" } else sb.toString()
                        cells.getOrPut(rowN) { TreeMap() }[col] = v
                    }
                }
            }
            ev = p.next()
        }
        val out = ArrayList<Row>()
        for ((rn, m) in cells) {
            if (rn == 1) continue
            val name = (m[0] ?: "").trim(); val ph = phone(m[1] ?: ""); val text = (m[2] ?: "").trim()
            if (name.isEmpty() && text.isEmpty() && (m[1] ?: "").isBlank()) continue
            out.add(Row(name, ph, text, if (ph.isNotEmpty() && text.isNotEmpty()) 0 else 3))
        }
        return out
    }
}

object Sims {
    class Sim(val subId: Int, val slot: Int, val carrier: String, val number: String)

    fun list(c: Context): List<Sim> {
        if (c.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) return emptyList()
        return try {
            val sm = c.getSystemService(SubscriptionManager::class.java)
            val l = sm.activeSubscriptionInfoList ?: emptyList()
            l.sortedBy { it.simSlotIndex }.map {
                Sim(it.subscriptionId, it.simSlotIndex + 1, it.carrierName?.toString() ?: "", it.number ?: "")
            }
        } catch (e: Exception) { emptyList() }
    }

    fun mask(n: String): String {
        val d = n.filter { it.isDigit() }
        return if (d.length >= 4) "…" + d.takeLast(4) else ""
    }

    @Suppress("DEPRECATION")
    fun smsFor(c: Context, subId: Int): SmsManager {
        return if (Build.VERSION.SDK_INT >= 31) {
            val base = c.getSystemService(SmsManager::class.java)
            if (subId >= 0) base.createForSubscriptionId(subId) else base
        } else {
            if (subId >= 0) SmsManager.getSmsManagerForSubscriptionId(subId) else SmsManager.getDefault()
        }
    }
}
